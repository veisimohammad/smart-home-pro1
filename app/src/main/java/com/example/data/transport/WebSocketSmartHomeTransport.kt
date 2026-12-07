package com.example.data.transport

import com.example.data.model.BatteryState
import com.example.data.model.BatteryStatus
import com.example.data.model.ConnectionState
import com.example.data.model.DeviceIconKey
import com.example.data.model.DeviceType
import com.example.data.model.HardwareHealth
import com.example.data.model.HardwareModule
import com.example.data.model.PowerState
import com.example.data.model.PowerStatus
import com.example.data.model.RelayDevice
import com.example.data.model.Room
import com.example.data.model.SecuritySensor
import com.example.data.model.SecurityState
import com.example.data.model.SecurityZone
import com.example.data.model.SensorType
import com.example.data.model.ServerConfig
import com.example.data.model.SystemSnapshot
import com.example.data.model.UserRole
import com.example.data.protocol.WebSocketProtocol
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Persistent bidirectional WebSocket (WS / WSS) communication service powered by OkHttp.
 * Features:
 * - RFC 6455 ping/pong + application-level JSON heartbeat
 * - Connection timeout handling
 * - Unique command IDs & CompletableDeferred server ACK correlation
 * - Strict incoming message validation
 * - Automatic exponential-backoff reconnection + automatic full state synchronization
 * - Zero raw TCP sockets
 */
class WebSocketSmartHomeTransport : SmartHomeTransport {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pendingResponses = ConcurrentHashMap<String, CompletableDeferred<JSONObject>>()

    private val _connectionState = MutableStateFlow(ConnectionState.OFFLINE)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<ServerPushEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<ServerPushEvent> = _events.asSharedFlow()

    override val isMock: Boolean = false

    @Volatile
    private var activeClient: OkHttpClient? = null
    @Volatile
    private var activeSocket: WebSocket? = null
    @Volatile
    private var manualDisconnect: Boolean = false
    @Volatile
    private var isReconnectingAttempt: Boolean = false

    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null

    private var activeConfig: ServerConfig? = null
    private var activePassword: String = ""

    override suspend fun connect(config: ServerConfig, password: String): AuthResult =
        connectInternal(config, password, isReconnect = false)

    private suspend fun connectInternal(
        config: ServerConfig,
        password: String,
        isReconnect: Boolean
    ): AuthResult = withContext(Dispatchers.IO) {
        if (!isReconnect) {
            manualDisconnect = false
            reconnectJob?.cancel()
        }
        activeConfig = config
        activePassword = password
        isReconnectingAttempt = isReconnect

        closeSocketQuietly(code = 1000, reason = "Reinitializing WebSocket")
        _connectionState.value = if (isReconnect) ConnectionState.RECONNECTING else ConnectionState.CONNECTING

        val timeoutSec = config.timeoutSeconds.coerceIn(2, 30).toLong()
        val wsUrl = config.buildWebSocketUrl()
        val openDeferred = CompletableDeferred<Unit>()

        val client = OkHttpClient.Builder()
            .connectTimeout(timeoutSec, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS) // Persistent bidirectional WebSocket
            .writeTimeout(timeoutSec, TimeUnit.SECONDS)
            .pingInterval(15, TimeUnit.SECONDS)    // Native RFC 6455 ping/pong keep-alive
            .build()
        activeClient = client

        val request = try {
            Request.Builder().url(wsUrl).build()
        } catch (e: Exception) {
            _connectionState.value = ConnectionState.OFFLINE
            return@withContext AuthResult(
                success = false,
                message = "نشانی وب‌سوکت نامعتبر است: ${e.message ?: wsUrl}"
            )
        }

        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                openDeferred.complete(Unit)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val json = WebSocketProtocol.parseMessage(text) ?: return
                handleIncomingMessage(json)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, "Acknowledge close")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (activeSocket === webSocket) {
                    handleConnectionDropped("اتصال وب‌سوکت بسته شد ($code)")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!openDeferred.isCompleted) {
                    openDeferred.completeExceptionally(t)
                }
                if (activeSocket === webSocket) {
                    handleConnectionDropped(t.message ?: "قطع غیرمنتظره اتصال وب‌سوکت")
                }
            }
        }

        val socket = client.newWebSocket(request, listener)
        activeSocket = socket

        return@withContext try {
            withTimeout(timeoutSec * 1000L) { openDeferred.await() }

            // Perform mandatory WebSocket authentication handshake
            val authId = WebSocketProtocol.nextCommandId()
            val authPayload = WebSocketProtocol.buildAuthMessage(authId, config.username.trim(), password)
            val response = sendAndAwait(authId, authPayload, timeoutSec * 1000L)

            val ok = response.optBoolean("success", false)
            if (ok) {
                _connectionState.value = ConnectionState.ONLINE
                startHeartbeatLoop()
                val roleStr = response.optString("role", "standard").uppercase(Locale.US)
                if (isReconnect) {
                    _events.tryEmit(ServerPushEvent.Reconnected(nowUtcIso()))
                }
                AuthResult(
                    success = true,
                    username = response.optString("username", config.username),
                    displayName = response.optString("display_name", if (roleStr == "ADMIN") "مدیر سیستم" else config.username),
                    role = if (roleStr == "ADMIN") UserRole.ADMIN else UserRole.STANDARD,
                    message = "اتصال امن وب‌سوکت با سرور برقرار شد",
                    expiresUtc = response.optString("expires_at").takeIf { it.isNotEmpty() }
                )
            } else {
                _connectionState.value = ConnectionState.AUTH_FAILED
                closeSocketQuietly(1008, "Authentication failed")
                AuthResult(
                    success = false,
                    message = response.optString("error", "احراز هویت توسط سرور رد شد")
                )
            }
        } catch (e: Exception) {
            closeSocketQuietly(1001, "Handshake failed")
            _connectionState.value = ConnectionState.OFFLINE
            if (config.autoReconnect && !manualDisconnect && !isReconnect) {
                scheduleReconnect()
            }
            AuthResult(
                success = false,
                message = "خطا در اتصال وب‌سوکت ($wsUrl): ${e.message ?: "پاسخی دریافت نشد"}"
            )
        }
    }

    override suspend fun disconnect() = withContext(Dispatchers.IO) {
        manualDisconnect = true
        activePassword = ""
        reconnectJob?.cancel()
        heartbeatJob?.cancel()
        failAllPending("اتصال توسط کاربر قطع شد")
        closeSocketQuietly(1000, "Client sign out")
        _connectionState.value = ConnectionState.OFFLINE
    }

    override suspend fun requestFullStatus(): SystemSnapshot? = withContext(Dispatchers.IO) {
        if (_connectionState.value != ConnectionState.ONLINE) return@withContext null
        val cmdId = WebSocketProtocol.nextCommandId()
        return@withContext try {
            val resp = sendAndAwait(
                cmdId,
                WebSocketProtocol.buildStatusRequest(cmdId),
                (activeConfig?.timeoutSeconds ?: 8) * 1000L
            )
            parseSnapshot(resp)
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun setRelayChannel(channel: Int, turnOn: Boolean): CommandResult {
        val cmdId = WebSocketProtocol.nextCommandId()
        if (_connectionState.value != ConnectionState.ONLINE) {
            return CommandResult(cmdId, false, "سرور متصل نیست — ارسال فرمان مسدود شد", channel = channel)
        }
        val start = System.currentTimeMillis()
        val action = if (turnOn) "ON" else "OFF"
        return try {
            val resp = sendAndAwait(
                cmdId,
                WebSocketProtocol.buildRelayCommand(cmdId, channel, action),
                (activeConfig?.timeoutSeconds ?: 8) * 1000L
            )
            val latency = System.currentTimeMillis() - start
            val success = resp.optBoolean("success", false)
            val confirmed = when (resp.optString("state", "").uppercase(Locale.US)) {
                "ON" -> true
                "OFF" -> false
                else -> null
            }
            if (success && confirmed != null) {
                val stateFa = if (confirmed) "روشن" else "خاموش"
                CommandResult(
                    commandId = cmdId,
                    success = true,
                    message = "کانال $channel با تأیید سرور $stateFa شد",
                    confirmedStateOn = confirmed,
                    channel = channel,
                    latencyMs = latency
                )
            } else {
                CommandResult(
                    commandId = cmdId,
                    success = false,
                    message = resp.optString("error", "سخت‌افزار تغییر وضعیت رله را تأیید نکرد"),
                    channel = channel,
                    latencyMs = latency
                )
            }
        } catch (e: Exception) {
            CommandResult(
                commandId = cmdId,
                success = false,
                message = "پاسخ تأیید از سرور دریافت نشد: ${e.message ?: "اتمام زمان"}",
                channel = channel,
                latencyMs = System.currentTimeMillis() - start
            )
        }
    }

    override suspend fun setBulkRelays(channels: List<Int>, turnOn: Boolean): CommandResult {
        val cmdId = WebSocketProtocol.nextCommandId()
        if (_connectionState.value != ConnectionState.ONLINE) {
            return CommandResult(cmdId, false, "سرور متصل نیست — فرمان گروهی غیرفعال است")
        }
        val start = System.currentTimeMillis()
        return try {
            val resp = sendAndAwait(
                cmdId,
                WebSocketProtocol.buildBulkRelayCommand(cmdId, channels, if (turnOn) "ON" else "OFF"),
                (activeConfig?.timeoutSeconds ?: 8) * 1000L
            )
            val ok = resp.optBoolean("success", false)
            CommandResult(
                commandId = cmdId,
                success = ok,
                message = if (ok) "فرمان گروهی با تأیید سرور اجرا شد" else resp.optString("error", "اجرای فرمان گروهی ناموفق بود"),
                confirmedStateOn = if (ok) turnOn else null,
                latencyMs = System.currentTimeMillis() - start
            )
        } catch (e: Exception) {
            CommandResult(cmdId, false, "اتمام زمان تأیید فرمان گروهی: ${e.message ?: "بدون پاسخ"}")
        }
    }

    override suspend fun setSecurityArmed(arm: Boolean): CommandResult {
        val cmdId = WebSocketProtocol.nextCommandId()
        if (_connectionState.value != ConnectionState.ONLINE) {
            return CommandResult(cmdId, false, "سرور متصل نیست — تغییر وضعیت امنیتی ممکن نیست")
        }
        val start = System.currentTimeMillis()
        return try {
            val resp = sendAndAwait(
                cmdId,
                WebSocketProtocol.buildSecurityCommand(cmdId, if (arm) "ARM" else "DISARM"),
                (activeConfig?.timeoutSeconds ?: 8) * 1000L
            )
            val ok = resp.optBoolean("success", false)
            CommandResult(
                commandId = cmdId,
                success = ok,
                message = if (ok) {
                    if (arm) "سیستم امنیتی مسلح (فعال) شد" else "سیستم امنیتی غیرفعال شد"
                } else {
                    resp.optString("error", "درخواست تغییر وضعیت امنیتی رد شد")
                },
                latencyMs = System.currentTimeMillis() - start
            )
        } catch (e: Exception) {
            CommandResult(cmdId, false, "عدم دریافت تأیید امنیتی: ${e.message}")
        }
    }

    override suspend fun acknowledgeAlarm(actorUsername: String): CommandResult {
        val cmdId = WebSocketProtocol.nextCommandId()
        if (_connectionState.value != ConnectionState.ONLINE) {
            return CommandResult(cmdId, false, "سرور متصل نیست — تأیید هشدار امکان‌پذیر نیست")
        }
        return try {
            val resp = sendAndAwait(
                cmdId,
                WebSocketProtocol.buildSecurityCommand(cmdId, "ACK_ALARM"),
                (activeConfig?.timeoutSeconds ?: 8) * 1000L
            )
            val ok = resp.optBoolean("success", false)
            CommandResult(
                commandId = cmdId,
                success = ok,
                message = if (ok) "هشدار نفوذ توسط $actorUsername تأیید و خاموش شد" else resp.optString("error", "دسترسی مجاز نیست")
            )
        } catch (e: Exception) {
            CommandResult(cmdId, false, "خطا در تأیید هشدار: ${e.message}")
        }
    }

    override suspend fun executeScene(
        sceneId: String,
        actions: List<Pair<Int, Boolean>>,
        securityTarget: String?
    ): CommandResult {
        val cmdId = WebSocketProtocol.nextCommandId()
        if (_connectionState.value != ConnectionState.ONLINE) {
            return CommandResult(cmdId, false, "سرور متصل نیست — اجرای سناریو غیرفعال است")
        }
        return try {
            val resp = sendAndAwait(
                cmdId,
                WebSocketProtocol.buildSceneCommand(cmdId, sceneId),
                (activeConfig?.timeoutSeconds ?: 8) * 1000L
            )
            val ok = resp.optBoolean("success", false)
            CommandResult(
                commandId = cmdId,
                success = ok,
                message = if (ok) "سناریو با موفقیت روی رزبری‌پای اجرا شد" else resp.optString("error", "اجرای سناریو ناموفق بود")
            )
        } catch (e: Exception) {
            CommandResult(cmdId, false, "عدم دریافت پاسخ سناریو: ${e.message}")
        }
    }

    override suspend fun testConnection(config: ServerConfig): ConnectionTestResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val timeoutSec = config.timeoutSeconds.coerceIn(2, 15).toLong()
            val wsUrl = config.buildWebSocketUrl()
            val probeDeferred = CompletableDeferred<Boolean>()
            var errorReason = ""

            val probeClient = OkHttpClient.Builder()
                .connectTimeout(timeoutSec, TimeUnit.SECONDS)
                .readTimeout(timeoutSec, TimeUnit.SECONDS)
                .build()

            val request = try {
                Request.Builder().url(wsUrl).build()
            } catch (e: Exception) {
                return@withContext ConnectionTestResult(
                    reachable = false,
                    latencyMs = 0L,
                    message = "نشانی نامعتبر است: ${e.message}",
                    wssUsed = config.useWss
                )
            }

            val ws = probeClient.newWebSocket(
                request,
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        webSocket.close(1000, "Connection test OK")
                        probeDeferred.complete(true)
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        errorReason = t.message ?: "پاسخی از سرور دریافت نشد"
                        probeDeferred.complete(false)
                    }
                }
            )

            return@withContext try {
                val ok = withTimeout(timeoutSec * 1000L) { probeDeferred.await() }
                val latency = System.currentTimeMillis() - start
                if (ok) {
                    ConnectionTestResult(
                        reachable = true,
                        latencyMs = latency,
                        message = "اتصال ${if (config.useWss) "WSS" else "WS"} با موفقیت برقرار شد",
                        wssUsed = config.useWss
                    )
                } else {
                    ConnectionTestResult(
                        reachable = false,
                        latencyMs = latency,
                        message = "عدم دسترسی به $wsUrl — $errorReason",
                        wssUsed = config.useWss
                    )
                }
            } catch (_: Exception) {
                ws.cancel()
                ConnectionTestResult(
                    reachable = false,
                    latencyMs = System.currentTimeMillis() - start,
                    message = "اتمام زمان انتظار برای $wsUrl",
                    wssUsed = config.useWss
                )
            } finally {
                probeClient.dispatcher.executorService.shutdown()
            }
        }

    private suspend fun sendAndAwait(commandId: String, jsonText: String, timeoutMs: Long): JSONObject {
        val deferred = CompletableDeferred<JSONObject>()
        pendingResponses[commandId] = deferred
        try {
            val ws = activeSocket ?: throw IllegalStateException("وب‌سوکت متصل نیست")
            val queued = ws.send(jsonText)
            if (!queued) throw IllegalStateException("ارسال پیام در صف وب‌سوکت ناموفق بود")
            return withTimeout(timeoutMs) { deferred.await() }
        } finally {
            pendingResponses.remove(commandId)
        }
    }

    private fun handleConnectionDropped(reason: String) {
        heartbeatJob?.cancel()
        failAllPending(reason)
        if (!manualDisconnect && _connectionState.value != ConnectionState.AUTH_FAILED) {
            _connectionState.value = ConnectionState.OFFLINE
            if (activeConfig?.autoReconnect == true && (reconnectJob?.isActive != true)) {
                scheduleReconnect()
            }
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && _connectionState.value == ConnectionState.ONLINE) {
                delay(20_000L)
                val ws = activeSocket ?: break
                val sent = ws.send(WebSocketProtocol.buildHeartbeat(nowUtcIso()))
                if (!sent) break
            }
        }
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val cfg = activeConfig ?: return@launch
            var backoffMs = 3_000L
            while (isActive && !manualDisconnect && cfg.autoReconnect) {
                _connectionState.value = ConnectionState.RECONNECTING
                delay(backoffMs)
                if (manualDisconnect) break
                val res = connectInternal(cfg, activePassword, isReconnect = true)
                if (res.success || _connectionState.value == ConnectionState.AUTH_FAILED) {
                    break
                }
                backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
            }
        }
    }

    private fun handleIncomingMessage(json: JSONObject) {
        val type = json.optString("type").lowercase(Locale.US)
        val id = json.optString("id")

        if (id.isNotEmpty() && (type == WebSocketProtocol.TYPE_RESPONSE || type == WebSocketProtocol.TYPE_STATUS_UPDATE || type == WebSocketProtocol.TYPE_ERROR)) {
            pendingResponses.remove(id)?.complete(json)
            if (type == WebSocketProtocol.TYPE_RESPONSE) return
        }

        when (type) {
            WebSocketProtocol.TYPE_EVENT -> handleServerEvent(json)
            WebSocketProtocol.TYPE_STATUS_UPDATE -> {
                parseSnapshot(json)?.let { _events.tryEmit(ServerPushEvent.FullSnapshot(it)) }
            }
            WebSocketProtocol.TYPE_ERROR -> {
                _events.tryEmit(
                    ServerPushEvent.ServerError(
                        code = json.optString("code", "ERR_SERVER"),
                        message = json.optString("error", "خطای نامشخص از سمت سرور")
                    )
                )
            }
            WebSocketProtocol.TYPE_HEARTBEAT -> Unit
        }
    }

    private fun handleServerEvent(json: JSONObject) {
        val eventName = json.optString("event").uppercase(Locale.US)
        val ts = json.optString("timestamp", nowUtcIso())
        when (eventName) {
            "RELAY_STATE_CHANGED" -> {
                val ch = json.optInt("channel", -1)
                if (ch in 1..16) {
                    val isOn = json.optString("state").equals("ON", ignoreCase = true)
                    val watts = if (json.has("power_watts") && !json.isNull("power_watts")) json.optDouble("power_watts") else null
                    _events.tryEmit(ServerPushEvent.RelayStateChanged(ch, isOn, ts, watts))
                }
            }
            "MOTION_DETECTED", "MOTION_CLEARED" -> {
                _events.tryEmit(
                    ServerPushEvent.SensorStateChanged(
                        sensorId = json.optString("sensor_id", ""),
                        sensorName = json.optString("sensor", "سنسور حرکتی"),
                        sensorCategory = "MOTION",
                        zoneId = json.optString("zone", ""),
                        triggered = eventName == "MOTION_DETECTED" || json.optBoolean("triggered", false),
                        timestampUtc = ts
                    )
                )
            }
            "DOOR_SENSOR_CHANGED", "WINDOW_SENSOR_CHANGED" -> {
                _events.tryEmit(
                    ServerPushEvent.SensorStateChanged(
                        sensorId = json.optString("sensor_id", ""),
                        sensorName = json.optString("sensor", "سنسور مغناطیسی"),
                        sensorCategory = if (eventName.startsWith("DOOR")) "DOOR" else "WINDOW",
                        zoneId = json.optString("zone", ""),
                        triggered = json.optBoolean("open", json.optBoolean("triggered", false)),
                        timestampUtc = ts
                    )
                )
            }
            "INTRUSION_DETECTED" -> {
                _events.tryEmit(
                    ServerPushEvent.IntrusionDetected(
                        zone = json.optString("zone", "UNKNOWN_ZONE"),
                        sensorName = json.optString("sensor", "سنسور محیطی"),
                        timestampUtc = ts
                    )
                )
            }
            "SECURITY_STATE_CHANGED" -> {
                val st = runCatching {
                    SecurityState.valueOf(json.optString("state", "SECURE").uppercase(Locale.US))
                }.getOrDefault(SecurityState.SECURE)
                _events.tryEmit(
                    ServerPushEvent.SecurityStateChanged(
                        state = st,
                        description = json.optString("description", ""),
                        timestampUtc = ts
                    )
                )
            }
            "POWER_FAILURE" -> {
                _events.tryEmit(ServerPushEvent.PowerEventPushed(PowerState.POWER_FAILURE_DETECTED, "DETECTED", ts))
            }
            "POWER_RESTORED" -> {
                _events.tryEmit(ServerPushEvent.PowerEventPushed(PowerState.POWER_RESTORED, "RESTORED", ts))
            }
            "BATTERY_STATUS_CHANGED" -> {
                val pct = if (json.has("percentage") && !json.isNull("percentage")) json.optInt("percentage") else null
                val volt = if (json.has("voltage") && !json.isNull("voltage")) json.optDouble("voltage") else null
                val curr = if (json.has("current_amps") && !json.isNull("current_amps")) json.optDouble("current_amps") else null
                val charging = if (json.has("charging") && !json.isNull("charging")) json.optBoolean("charging") else null
                val st = when {
                    pct == null -> BatteryState.BATTERY_SENSOR_OFFLINE
                    pct <= 10 && charging != true -> BatteryState.CRITICAL_BATTERY
                    pct <= 20 && charging != true -> BatteryState.LOW_BATTERY
                    charging == true && pct >= 99 -> BatteryState.FULL
                    charging == true -> BatteryState.CHARGING
                    else -> BatteryState.DISCHARGING
                }
                _events.tryEmit(ServerPushEvent.BatteryStatusChanged(st, pct, volt, curr, charging, ts))
            }
            "CLIMATE_UPDATED", "TEMPERATURE_HUMIDITY_UPDATED" -> {
                val temp = if (json.has("temperature_c") && !json.isNull("temperature_c")) json.optDouble("temperature_c") else null
                val hum = if (json.has("humidity") && !json.isNull("humidity")) json.optInt("humidity") else null
                _events.tryEmit(ServerPushEvent.ClimateUpdated(json.optString("room_id", "living"), temp, hum, ts))
            }
            "SENSOR_OFFLINE" -> {
                _events.tryEmit(
                    ServerPushEvent.SensorOffline(
                        sensorId = json.optString("sensor_id", "unknown"),
                        sensorName = json.optString("sensor", "سنسور"),
                        zoneName = json.optString("zone", "عمومی"),
                        timestampUtc = ts
                    )
                )
            }
            "HARDWARE_FAILURE", "HARDWARE_STATUS_CHANGED" -> {
                val health = runCatching {
                    HardwareHealth.valueOf(json.optString("health", "ERROR").uppercase(Locale.US))
                }.getOrDefault(HardwareHealth.ERROR)
                _events.tryEmit(
                    ServerPushEvent.HardwareStatusChanged(
                        moduleId = json.optString("module_id", ""),
                        moduleName = json.optString("module", "ماژول سخت‌افزاری"),
                        health = health,
                        detail = json.optString("detail", "خطای ارتباط با سخت‌افزار"),
                        timestampUtc = ts
                    )
                )
            }
            "SERVER_STATUS_CHANGED" -> {
                _events.tryEmit(
                    ServerPushEvent.ServerStatusChanged(
                        uptimeText = json.optString("uptime").takeIf { it.isNotEmpty() },
                        cpuTempC = if (json.has("cpu_temp_c") && !json.isNull("cpu_temp_c")) json.optDouble("cpu_temp_c") else null,
                        message = json.optString("message").takeIf { it.isNotEmpty() },
                        timestampUtc = ts
                    )
                )
            }
        }
    }

    private fun parseSnapshot(json: JSONObject): SystemSnapshot? {
        val data = json.optJSONObject("data") ?: json
        val ts = data.optString("timestamp", nowUtcIso())
        val roomsArr = data.optJSONArray("rooms") ?: return null
        val rooms = buildList {
            for (i in 0 until roomsArr.length()) {
                val r = roomsArr.getJSONObject(i)
                add(
                    Room(
                        id = r.optString("id"),
                        name = localizeRoomNameIfDefault(r.optString("id"), r.optString("name")),
                        iconKey = r.optString("icon", "living"),
                        accentHex = 0xFF2563EB,
                        temperatureC = if (r.has("temperature_c") && !r.isNull("temperature_c")) r.optDouble("temperature_c") else null,
                        humidityPercent = if (r.has("humidity") && !r.isNull("humidity")) r.optInt("humidity") else null
                    )
                )
            }
        }
        val devArr = data.optJSONArray("devices")
        val devices = buildList {
            if (devArr != null) {
                for (i in 0 until devArr.length()) {
                    val d = devArr.getJSONObject(i)
                    val isPlug = d.optString("type").equals("SMART_PLUG", ignoreCase = true)
                    val ch = d.optInt("channel")
                    add(
                        RelayDevice(
                            id = d.optString("id", "ch_$ch"),
                            channel = ch,
                            name = d.optString("name", if (isPlug) "پریز هوشمند $ch" else "چراغ کانال $ch"),
                            type = if (isPlug) DeviceType.SMART_PLUG else DeviceType.LIGHT,
                            roomId = d.optString("room_id", "other"),
                            iconKey = if (isPlug) DeviceIconKey.SMART_PLUG else DeviceIconKey.CEILING_LIGHT,
                            isOn = d.optString("state").equals("ON", ignoreCase = true) || d.optBoolean("is_on", false),
                            isOnline = d.optBoolean("online", true),
                            lastUpdatedUtc = d.optString("last_updated", ts),
                            powerWatts = if (d.has("power_watts") && !d.isNull("power_watts")) d.optDouble("power_watts") else null,
                            energyKwhToday = if (d.has("energy_kwh_today") && !d.isNull("energy_kwh_today")) d.optDouble("energy_kwh_today") else null
                        )
                    )
                }
            }
        }
        val secObj = data.optJSONObject("security")
        val secState = runCatching {
            SecurityState.valueOf(secObj?.optString("state", "DISARMED")?.uppercase(Locale.US) ?: "DISARMED")
        }.getOrDefault(SecurityState.DISARMED)

        val zones = buildList {
            val arr = secObj?.optJSONArray("zones")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val z = arr.getJSONObject(i)
                    add(
                        SecurityZone(
                            id = z.optString("id"),
                            name = z.optString("name"),
                            isEnabled = z.optBoolean("enabled", true),
                            sensorCount = z.optInt("sensor_count", 0),
                            triggeredCount = z.optInt("triggered_count", 0),
                            offlineCount = z.optInt("offline_count", 0)
                        )
                    )
                }
            }
        }

        val sensors = buildList {
            val arr = secObj?.optJSONArray("sensors")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val s = arr.getJSONObject(i)
                    val sType = runCatching {
                        SensorType.valueOf(s.optString("type", "MAGNETIC_DOOR").uppercase(Locale.US))
                    }.getOrDefault(SensorType.MAGNETIC_DOOR)
                    add(
                        SecuritySensor(
                            id = s.optString("id"),
                            name = s.optString("name"),
                            type = sType,
                            zoneId = s.optString("zone_id"),
                            zoneName = s.optString("zone_name", s.optString("zone_id")),
                            gpioPin = s.optString("gpio", "GPIO"),
                            isTriggered = s.optBoolean("triggered", false),
                            isOnline = s.optBoolean("online", true),
                            lastUpdatedUtc = s.optString("last_updated", ts)
                        )
                    )
                }
            }
        }

        val pObj = data.optJSONObject("power")
        val pState = runCatching {
            PowerState.valueOf(pObj?.optString("state", "POWER_SENSOR_OFFLINE")?.uppercase(Locale.US) ?: "POWER_SENSOR_OFFLINE")
        }.getOrDefault(PowerState.POWER_SENSOR_OFFLINE)

        val bObj = data.optJSONObject("battery")
        val bState = runCatching {
            BatteryState.valueOf(bObj?.optString("state", "BATTERY_SENSOR_OFFLINE")?.uppercase(Locale.US) ?: "BATTERY_SENSOR_OFFLINE")
        }.getOrDefault(BatteryState.BATTERY_SENSOR_OFFLINE)

        val hwModules = buildList {
            val arr = data.optJSONArray("hardware")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val h = arr.getJSONObject(i)
                    add(
                        HardwareModule(
                            id = h.optString("id"),
                            name = h.optString("name"),
                            model = h.optString("model"),
                            busInterface = h.optString("bus", "GPIO"),
                            health = runCatching { HardwareHealth.valueOf(h.optString("health", "HEALTHY").uppercase(Locale.US)) }.getOrDefault(HardwareHealth.HEALTHY),
                            pinMapping = h.optString("pins", "نامشخص"),
                            details = h.optString("details", ""),
                            safetyNote = h.optString("safety_note", "سازگاری سطح منطقی ۳.۳ ولت را بررسی کنید."),
                            lastCheckUtc = ts
                        )
                    )
                }
            }
        }

        return SystemSnapshot(
            serverVersion = data.optString("server_version", "2.0.0"),
            controllerModel = data.optString("controller", "رزبری‌پای ۳ مدل B+"),
            uptimeText = data.optString("uptime", "در دسترس نیست"),
            cpuTempC = if (data.has("cpu_temp_c") && !data.isNull("cpu_temp_c")) data.optDouble("cpu_temp_c") else null,
            lastSyncUtc = ts,
            isMockData = false,
            rooms = rooms,
            devices = devices,
            securityState = secState,
            activeIntrusionZone = secObj?.optString("intrusion_zone")?.takeIf { it.isNotEmpty() },
            securityZones = zones,
            securitySensors = sensors,
            securityEvents = emptyList(),
            powerStatus = PowerStatus(
                state = pState,
                isMainsAvailable = pObj?.optBoolean("available", false) ?: false,
                activeOutageSeconds = if (pObj != null && pObj.has("outage_seconds") && !pObj.isNull("outage_seconds")) pObj.optLong("outage_seconds") else null,
                totalFailuresCount = pObj?.optInt("total_failures", 0) ?: 0,
                lastFailureUtc = pObj?.optString("last_failure")?.takeIf { it.isNotEmpty() },
                lastRestorationUtc = pObj?.optString("last_restoration")?.takeIf { it.isNotEmpty() },
                lastUpdatedUtc = ts
            ),
            batteryStatus = BatteryStatus(
                state = bState,
                percentage = if (bObj != null && bObj.has("percentage") && !bObj.isNull("percentage")) bObj.optInt("percentage") else null,
                voltage = if (bObj != null && bObj.has("voltage") && !bObj.isNull("voltage")) bObj.optDouble("voltage") else null,
                currentAmps = if (bObj != null && bObj.has("current_amps") && !bObj.isNull("current_amps")) bObj.optDouble("current_amps") else null,
                healthPercent = if (bObj != null && bObj.has("health_percent") && !bObj.isNull("health_percent")) bObj.optInt("health_percent") else null,
                estimatedMinutes = if (bObj != null && bObj.has("estimated_minutes") && !bObj.isNull("estimated_minutes")) bObj.optInt("estimated_minutes") else null,
                isCharging = if (bObj != null && bObj.has("charging") && !bObj.isNull("charging")) bObj.optBoolean("charging") else null,
                lastUpdatedUtc = ts
            ),
            powerEvents = emptyList(),
            batteryHistory = emptyList(),
            hardwareModules = hwModules,
            scenes = MockSmartHomeTransport.defaultScenes(),
            automationRules = emptyList(),
            automationLogs = emptyList(),
            notifications = emptyList()
        )
    }

    private fun localizeRoomNameIfDefault(id: String, serverName: String): String = when (id) {
        "living" -> if (serverName.equals("Living Room", true)) "اتاق نشیمن" else serverName
        "master" -> if (serverName.equals("Master Bedroom", true)) "اتاق خواب اصلی" else serverName
        "bedroom2" -> if (serverName.equals("Bedroom 2", true)) "اتاق خواب ۲" else serverName
        "kitchen" -> if (serverName.equals("Kitchen", true)) "آشپزخانه" else serverName
        "bathroom" -> if (serverName.equals("Bathroom", true)) "سرویس و حمام" else serverName
        "office" -> if (serverName.equals("Office", true)) "اتاق کار" else serverName
        "hallway" -> if (serverName.equals("Hallway", true)) "راهرو و ورودی" else serverName
        "other" -> if (serverName.equals("Other Rooms", true)) "سایر فضاها" else serverName
        else -> serverName
    }

    private fun failAllPending(reason: String) {
        val ex = IllegalStateException(reason)
        pendingResponses.values.forEach { it.completeExceptionally(ex) }
        pendingResponses.clear()
    }

    private fun closeSocketQuietly(code: Int, reason: String) {
        val ws = activeSocket
        activeSocket = null
        try { ws?.close(code, reason) } catch (_: Exception) {}
        try { activeClient?.dispatcher?.executorService?.shutdown() } catch (_: Exception) {}
        activeClient = null
    }

    companion object {
        fun nowUtcIso(): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            return fmt.format(Date())
        }
    }
}
