package com.example.data.transport

import com.example.data.model.AppNotification
import com.example.data.model.AutomationLog
import com.example.data.model.AutomationRule
import com.example.data.model.BatteryHistoryPoint
import com.example.data.model.BatteryState
import com.example.data.model.BatteryStatus
import com.example.data.model.ConnectionState
import com.example.data.model.DeviceIconKey
import com.example.data.model.DeviceType
import com.example.data.model.HardwareHealth
import com.example.data.model.HardwareModule
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationSeverity
import com.example.data.model.PowerEvent
import com.example.data.model.PowerState
import com.example.data.model.PowerStatus
import com.example.data.model.RelayDevice
import com.example.data.model.Room
import com.example.data.model.SceneAction
import com.example.data.model.SecurityEvent
import com.example.data.model.SecuritySensor
import com.example.data.model.SecurityState
import com.example.data.model.SecurityZone
import com.example.data.model.SensorType
import com.example.data.model.ServerConfig
import com.example.data.model.SmartScene
import com.example.data.model.SystemSnapshot
import com.example.data.model.UserRole
import com.example.data.protocol.WebSocketProtocol
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Isolated Mock WebSocket Provider for development and preview without a live Raspberry Pi.
 * Keeps all backend IDs & protocol values in English while providing natural Persian display labels.
 */
class MockSmartHomeTransport : SmartHomeTransport {

    private val _connectionState = MutableStateFlow(ConnectionState.OFFLINE)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _events = MutableSharedFlow<ServerPushEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<ServerPushEvent> = _events.asSharedFlow()

    override val isMock: Boolean = true

    private val relayStates = ConcurrentHashMap<Int, Boolean>().apply {
        put(1, true)
        put(2, true)
        put(3, false)
        put(4, false)
        put(5, false)
        put(6, true)
        put(7, false)
        put(8, false)
        put(9, true)
        put(10, false)
        put(11, true)
        put(12, false)
        put(13, true)
        put(14, false)
        put(15, false)
        put(16, false)
    }

    private var securityState = SecurityState.SECURE
    private var mainsAvailable = true
    private var batteryPct = 92
    private var batteryVoltage = 12.64
    private var batteryCharging = true

    override suspend fun connect(config: ServerConfig, password: String): AuthResult {
        _connectionState.value = ConnectionState.CONNECTING
        delay(320)
        val user = config.username.trim().ifEmpty { "admin" }
        val isAdmin = user.equals("admin", ignoreCase = true)
        _connectionState.value = ConnectionState.ONLINE
        return AuthResult(
            success = true,
            username = user,
            displayName = if (isAdmin) "مدیر منزل" else "کاربر ($user)",
            role = if (isAdmin) UserRole.ADMIN else UserRole.STANDARD,
            message = "متصل به ارائه‌دهنده شبیه‌سازی وب‌سوکت (آزمایشی)",
            expiresUtc = "2026-12-08T20:00:00Z"
        )
    }

    override suspend fun disconnect() {
        _connectionState.value = ConnectionState.OFFLINE
    }

    override suspend fun requestFullStatus(): SystemSnapshot {
        val now = WebSocketSmartHomeTransport.nowUtcIso()
        return buildInitialSnapshot(now)
    }

    override suspend fun setRelayChannel(channel: Int, turnOn: Boolean): CommandResult {
        val cmdId = WebSocketProtocol.nextCommandId()
        if (_connectionState.value != ConnectionState.ONLINE) {
            return CommandResult(cmdId, false, "سرور آزمایشی آفلاین است — فرمان مسدود شد", channel = channel)
        }
        val start = System.currentTimeMillis()
        delay(210)
        if (channel !in 1..16) {
            return CommandResult(cmdId, false, "شماره کانال نامعتبر است ($channel)", channel = channel)
        }
        relayStates[channel] = turnOn
        val now = WebSocketSmartHomeTransport.nowUtcIso()
        val watts = simulatedWatts(channel, turnOn)
        _events.tryEmit(ServerPushEvent.RelayStateChanged(channel, turnOn, now, watts))
        val stateFa = if (turnOn) "روشن" else "خاموش"
        return CommandResult(
            commandId = cmdId,
            success = true,
            message = "تأیید سرور ($cmdId): کانال $channel $stateFa شد",
            confirmedStateOn = turnOn,
            channel = channel,
            latencyMs = System.currentTimeMillis() - start
        )
    }

    override suspend fun setBulkRelays(channels: List<Int>, turnOn: Boolean): CommandResult {
        val cmdId = WebSocketProtocol.nextCommandId()
        if (_connectionState.value != ConnectionState.ONLINE) {
            return CommandResult(cmdId, false, "سرور آزمایشی آفلاین است")
        }
        val start = System.currentTimeMillis()
        delay(260)
        val now = WebSocketSmartHomeTransport.nowUtcIso()
        channels.filter { it in 1..16 }.forEach { ch ->
            relayStates[ch] = turnOn
            _events.tryEmit(ServerPushEvent.RelayStateChanged(ch, turnOn, now, simulatedWatts(ch, turnOn)))
        }
        val stateFa = if (turnOn) "روشن" else "خاموش"
        return CommandResult(
            commandId = cmdId,
            success = true,
            message = "تأیید سرور ($cmdId): ${channels.size} کانال $stateFa شد",
            confirmedStateOn = turnOn,
            latencyMs = System.currentTimeMillis() - start
        )
    }

    override suspend fun setSecurityArmed(arm: Boolean): CommandResult {
        val cmdId = WebSocketProtocol.nextCommandId()
        if (_connectionState.value != ConnectionState.ONLINE) {
            return CommandResult(cmdId, false, "سرور آزمایشی آفلاین است")
        }
        delay(230)
        securityState = if (arm) SecurityState.ARMED else SecurityState.DISARMED
        val now = WebSocketSmartHomeTransport.nowUtcIso()
        _events.tryEmit(
            ServerPushEvent.SecurityStateChanged(
                state = securityState,
                description = if (arm) "تمامی زون‌های محیطی و حرکتی مسلح شدند (شبیه‌سازی)" else "سیستم امنیتی غیرفعال شد (شبیه‌سازی)",
                timestampUtc = now
            )
        )
        return CommandResult(
            commandId = cmdId,
            success = true,
            message = if (arm) "تأیید سرور: دزدگیر فعال شد" else "تأیید سرور: دزدگیر غیرفعال شد"
        )
    }

    override suspend fun acknowledgeAlarm(actorUsername: String): CommandResult {
        val cmdId = WebSocketProtocol.nextCommandId()
        delay(190)
        securityState = SecurityState.SECURE
        _events.tryEmit(
            ServerPushEvent.SecurityStateChanged(
                state = SecurityState.SECURE,
                description = "هشدار نفوذ توسط $actorUsername تأیید و خاموش شد",
                timestampUtc = WebSocketSmartHomeTransport.nowUtcIso()
            )
        )
        return CommandResult(cmdId, true, "هشدار نفوذ توسط $actorUsername تأیید شد")
    }

    override suspend fun executeScene(
        sceneId: String,
        actions: List<Pair<Int, Boolean>>,
        securityTarget: String?
    ): CommandResult {
        val cmdId = WebSocketProtocol.nextCommandId()
        if (_connectionState.value != ConnectionState.ONLINE) {
            return CommandResult(cmdId, false, "سرور آزمایشی آفلاین است")
        }
        delay(290)
        val now = WebSocketSmartHomeTransport.nowUtcIso()
        actions.forEach { (ch, target) ->
            relayStates[ch] = target
            _events.tryEmit(ServerPushEvent.RelayStateChanged(ch, target, now, simulatedWatts(ch, target)))
        }
        if (securityTarget == "ARM") {
            securityState = SecurityState.ARMED
            _events.tryEmit(ServerPushEvent.SecurityStateChanged(SecurityState.ARMED, "فعال‌سازی امنیت از طریق سناریو", now))
        } else if (securityTarget == "DISARM") {
            securityState = SecurityState.DISARMED
            _events.tryEmit(ServerPushEvent.SecurityStateChanged(SecurityState.DISARMED, "غیرفعال‌سازی امنیت از طریق سناریو", now))
        }
        return CommandResult(cmdId, true, "سناریو با موفقیت اجرا و تأیید شد (${actions.size} فرمان)")
    }

    override suspend fun testConnection(config: ServerConfig): ConnectionTestResult {
        delay(160)
        return ConnectionTestResult(
            reachable = true,
            latencyMs = 12,
            message = "حالت شبیه‌سازی فعال است — برای تست سرور واقعی ${config.buildWebSocketUrl()} حالت وب‌سوکت واقعی را فعال کنید",
            wssUsed = config.useWss
        )
    }

    fun simulateIntrusion(zone: String = "MAIN_ENTRANCE", sensor: String = "سنسور مغناطیسی درب ورودی") {
        securityState = SecurityState.INTRUSION_DETECTED
        _events.tryEmit(ServerPushEvent.IntrusionDetected(zone, sensor, WebSocketSmartHomeTransport.nowUtcIso()))
    }

    fun simulateMotionEvent() {
        _events.tryEmit(
            ServerPushEvent.SensorStateChanged(
                sensorId = "sens_pir_living",
                sensorName = "سنسور حرکتی اتاق نشیمن",
                sensorCategory = "MOTION",
                zoneId = "LIVING_INTERIOR",
                triggered = true,
                timestampUtc = WebSocketSmartHomeTransport.nowUtcIso()
            )
        )
    }

    fun simulateClimateUpdate() {
        _events.tryEmit(
            ServerPushEvent.ClimateUpdated(
                roomId = "living",
                temperatureC = 23.1,
                humidityPercent = 43,
                timestampUtc = WebSocketSmartHomeTransport.nowUtcIso()
            )
        )
    }

    fun simulatePowerFailure() {
        mainsAvailable = false
        batteryCharging = false
        batteryPct = (batteryPct - 8).coerceAtLeast(18)
        batteryVoltage = 12.12
        val now = WebSocketSmartHomeTransport.nowUtcIso()
        _events.tryEmit(ServerPushEvent.PowerEventPushed(PowerState.POWER_FAILURE_DETECTED, "DETECTED", now))
        _events.tryEmit(
            ServerPushEvent.BatteryStatusChanged(
                state = BatteryState.DISCHARGING,
                percentage = batteryPct,
                voltage = batteryVoltage,
                currentAmps = -1.85,
                charging = false,
                timestampUtc = now
            )
        )
    }

    fun simulatePowerRestored() {
        mainsAvailable = true
        batteryCharging = true
        batteryVoltage = 13.42
        val now = WebSocketSmartHomeTransport.nowUtcIso()
        _events.tryEmit(ServerPushEvent.PowerEventPushed(PowerState.POWER_RESTORED, "RESTORED", now))
        _events.tryEmit(
            ServerPushEvent.BatteryStatusChanged(
                state = BatteryState.CHARGING,
                percentage = batteryPct,
                voltage = batteryVoltage,
                currentAmps = 1.24,
                charging = true,
                timestampUtc = now
            )
        )
    }

    fun simulateLowBattery(critical: Boolean = false) {
        batteryCharging = false
        batteryPct = if (critical) 9 else 17
        batteryVoltage = if (critical) 11.18 else 11.62
        _events.tryEmit(
            ServerPushEvent.BatteryStatusChanged(
                state = if (critical) BatteryState.CRITICAL_BATTERY else BatteryState.LOW_BATTERY,
                percentage = batteryPct,
                voltage = batteryVoltage,
                currentAmps = -2.10,
                charging = false,
                timestampUtc = WebSocketSmartHomeTransport.nowUtcIso()
            )
        )
    }

    fun simulateSensorOffline() {
        securityState = SecurityState.SENSOR_OFFLINE
        _events.tryEmit(
            ServerPushEvent.SensorOffline(
                sensorId = "sens_win_kit",
                sensorName = "سنسور پنجره آشپزخانه",
                zoneName = "محیط غربی",
                timestampUtc = WebSocketSmartHomeTransport.nowUtcIso()
            )
        )
    }

    fun simulateHardwareError() {
        _events.tryEmit(
            ServerPushEvent.HardwareStatusChanged(
                moduleId = "hw_mcp",
                moduleName = "توسعه‌دهنده MCP23017",
                health = HardwareHealth.WARNING,
                detail = "تأخیر در پاسخ گذرگاه I2C (0x20) — در حال بررسی مجدد",
                timestampUtc = WebSocketSmartHomeTransport.nowUtcIso()
            )
        )
    }

    private fun simulatedWatts(channel: Int, isOn: Boolean): Double? {
        if (channel <= 10) return null
        if (!isOn) return 0.0
        return when (channel) {
            11 -> 118.4
            12 -> 840.0
            13 -> 164.2
            14 -> 42.5
            15 -> 28.0
            16 -> null
            else -> null
        }
    }

    private fun buildInitialSnapshot(now: String): SystemSnapshot {
        val rooms = listOf(
            Room("living", "اتاق نشیمن", "living", 0xFF2563EB, 22.4, 46),
            Room("master", "اتاق خواب اصلی", "bedroom", 0xFF06B6D4, 21.1, 49),
            Room("bedroom2", "اتاق خواب ۲", "bedroom", 0xFF3B82F6, 20.8, 48),
            Room("kitchen", "آشپزخانه", "kitchen", 0xFFF59E0B, 23.2, 52),
            Room("bathroom", "سرویس و حمام", "bathroom", 0xFF14B8A6, null, null),
            Room("office", "اتاق کار", "office", 0xFF10B981, 22.0, 44),
            Room("hallway", "راهرو و ورودی", "hallway", 0xFF6366F1, null, null),
            Room("other", "سایر فضاها", "other", 0xFF64748B, null, null)
        )

        val devices = listOf(
            RelayDevice("ch_1", 1, "لوستر اصلی پذیرایی", DeviceType.LIGHT, "living", DeviceIconKey.CEILING_LIGHT, relayStates[1] == true, true, false, now),
            RelayDevice("ch_2", 2, "نور مخفی سقف", DeviceType.LIGHT, "living", DeviceIconKey.LED_STRIP, relayStates[2] == true, true, false, now),
            RelayDevice("ch_3", 3, "چراغ سقفی خواب اصلی", DeviceType.LIGHT, "master", DeviceIconKey.CEILING_LIGHT, relayStates[3] == true, true, false, now),
            RelayDevice("ch_4", 4, "آباژور کنار تخت", DeviceType.LIGHT, "master", DeviceIconKey.LAMP, relayStates[4] == true, true, false, now),
            RelayDevice("ch_5", 5, "روشنایی اتاق خواب ۲", DeviceType.LIGHT, "bedroom2", DeviceIconKey.CEILING_LIGHT, relayStates[5] == true, true, false, now),
            RelayDevice("ch_6", 6, "آویز جزیره آشپزخانه", DeviceType.LIGHT, "kitchen", DeviceIconKey.SPOTLIGHT, relayStates[6] == true, true, false, now),
            RelayDevice("ch_7", 7, "نور زیر کابینت", DeviceType.LIGHT, "kitchen", DeviceIconKey.LED_STRIP, relayStates[7] == true, true, false, now),
            RelayDevice("ch_8", 8, "چراغ آینه روشویی", DeviceType.LIGHT, "bathroom", DeviceIconKey.LAMP, relayStates[8] == true, true, false, now),
            RelayDevice("ch_9", 9, "هالوژن‌های اتاق کار", DeviceType.LIGHT, "office", DeviceIconKey.SPOTLIGHT, relayStates[9] == true, true, false, now),
            RelayDevice("ch_10", 10, "چراغ راهنمای راهرو", DeviceType.LIGHT, "hallway", DeviceIconKey.OUTDOOR_LIGHT, relayStates[10] == true, true, false, now),

            RelayDevice("ch_11", 11, "تلویزیون و سینمای خانگی", DeviceType.SMART_PLUG, "living", DeviceIconKey.TV_MEDIA, relayStates[11] == true, true, false, now, simulatedWatts(11, relayStates[11] == true), 1.42),
            RelayDevice("ch_12", 12, "دستگاه اسپرسوساز", DeviceType.SMART_PLUG, "kitchen", DeviceIconKey.APPLIANCE, relayStates[12] == true, true, false, now, simulatedWatts(12, relayStates[12] == true), 0.38),
            RelayDevice("ch_13", 13, "میز کار و رایانه", DeviceType.SMART_PLUG, "office", DeviceIconKey.SMART_PLUG, relayStates[13] == true, true, false, now, simulatedWatts(13, relayStates[13] == true), 2.15),
            RelayDevice("ch_14", 14, "تصفیه‌کننده هوا", DeviceType.SMART_PLUG, "master", DeviceIconKey.APPLIANCE, relayStates[14] == true, true, false, now, simulatedWatts(14, relayStates[14] == true), 0.64),
            RelayDevice("ch_15", 15, "ایستگاه شارژ هوشمند", DeviceType.SMART_PLUG, "hallway", DeviceIconKey.CHARGER, relayStates[15] == true, true, false, now, simulatedWatts(15, relayStates[15] == true), 0.19),
            RelayDevice("ch_16", 16, "رطوبت‌گیر انباری", DeviceType.SMART_PLUG, "other", DeviceIconKey.HEATER, relayStates[16] == true, true, false, now, null, null)
        )

        val zones = listOf(
            SecurityZone("MAIN_ENTRANCE", "ورودی اصلی", true, 2, 0, 0, true),
            SecurityZone("LIVING_INTERIOR", "فضای داخلی نشیمن", true, 2, 0, 0, false),
            SecurityZone("PERIMETER_WEST", "محیط غربی", true, 2, 0, 0, true),
            SecurityZone("GARAGE_UTILITY", "پارکینگ و انباری", true, 1, 0, 0, true)
        )

        val sensors = listOf(
            SecuritySensor("sens_door_front", "سنسور مغناطیسی درب ورودی", SensorType.MAGNETIC_DOOR, "MAIN_ENTRANCE", "ورودی اصلی", "GPIO17 (Pull-Up)", false, true, now, "بسته"),
            SecuritySensor("sens_pir_foyer", "سنسور حرکتی راهروی ورودی", SensorType.PIR_MOTION, "MAIN_ENTRANCE", "ورودی اصلی", "GPIO27", false, true, now, "عادی"),
            SecuritySensor("sens_pir_living", "سنسور حرکتی اتاق نشیمن", SensorType.PIR_MOTION, "LIVING_INTERIOR", "فضای داخلی نشیمن", "GPIO22", false, true, now, "عادی"),
            SecuritySensor("sens_win_living", "درب کشویی تراس نشیمن", SensorType.MAGNETIC_WINDOW, "LIVING_INTERIOR", "فضای داخلی نشیمن", "GPIO5 (Pull-Up)", false, true, now, "بسته"),
            SecuritySensor("sens_win_kit", "سنسور پنجره آشپزخانه", SensorType.MAGNETIC_WINDOW, "PERIMETER_WEST", "محیط غربی", "GPIO6 (Pull-Up)", false, true, now, "بسته"),
            SecuritySensor("sens_win_master", "درب بالکن اتاق خواب اصلی", SensorType.MAGNETIC_WINDOW, "PERIMETER_WEST", "محیط غربی", "GPIO13 (Pull-Up)", false, true, now, "بسته"),
            SecuritySensor("sens_door_util", "درب جانبی انباری", SensorType.MAGNETIC_DOOR, "GARAGE_UTILITY", "پارکینگ و انباری", "GPIO19 (Pull-Up)", false, true, now, "بسته")
        )

        val securityEvents = listOf(
            SecurityEvent("se_1", "ARMED", "همه زون‌ها", "سیستم امنیتی در حالت محافظت محیطی فعال شد", "2026-12-07T18:10:00Z", NotificationSeverity.INFO, true, "admin"),
            SecurityEvent("se_2", "DOOR_OPENED", "ورودی اصلی", "درب ورودی باز و پس از ۴ ثانیه بسته شد", "2026-12-07T17:42:18Z", NotificationSeverity.NORMAL, true, "admin"),
            SecurityEvent("se_3", "DISARMED", "همه زون‌ها", "سیستم امنیتی هنگام ورود غیرفعال شد", "2026-12-07T17:41:55Z", NotificationSeverity.INFO, true, "admin")
        )

        val powerStatus = PowerStatus(
            state = if (mainsAvailable) PowerState.MAIN_POWER_AVAILABLE else PowerState.POWER_FAILURE_DETECTED,
            isMainsAvailable = mainsAvailable,
            activeOutageSeconds = null,
            totalFailuresCount = 3,
            lastFailureUtc = "2026-12-03T02:14:09Z",
            lastRestorationUtc = "2026-12-03T02:38:44Z",
            lastUpdatedUtc = now
        )

        val powerEvents = listOf(
            PowerEvent("pe_1", "POWER_RESTORED", "۲۴ دقیقه و ۳۵ ثانیه قطعی", "برق اصلی وصل شد و باتری UPS به حالت شارژ بازگشت", "2026-12-03T02:38:44Z", NotificationSeverity.NORMAL),
            PowerEvent("pe_2", "POWER_FAILURE", null, "قطعی برق شهر توسط ماژول اپتوکوپلر تشخیص داده شد — سوئیچ به UPS", "2026-12-03T02:14:09Z", NotificationSeverity.CRITICAL),
            PowerEvent("pe_3", "POWER_RESTORED", "۶ دقیقه و ۱۲ ثانیه قطعی", "ولتاژ برق شهر پایدار و تأیید شد", "2026-11-19T14:08:22Z", NotificationSeverity.NORMAL),
            PowerEvent("pe_4", "POWER_FAILURE", null, "افت ولتاژ کوتاه‌مدت در ورودی ایزوله ثبت شد", "2026-11-19T14:02:10Z", NotificationSeverity.WARNING)
        )

        val batteryStatus = BatteryStatus(
            state = if (batteryCharging) BatteryState.CHARGING else BatteryState.DISCHARGING,
            percentage = batteryPct,
            voltage = batteryVoltage,
            currentAmps = if (batteryCharging) 0.48 else -1.65,
            healthPercent = null,
            estimatedMinutes = 245,
            isCharging = batteryCharging,
            lastUpdatedUtc = now
        )

        val batteryHistory = listOf(
            BatteryHistoryPoint("2026-12-07T14:00:00Z", "۱۴:۰۰", 84, 12.48),
            BatteryHistoryPoint("2026-12-07T15:00:00Z", "۱۵:۰۰", 86, 12.52),
            BatteryHistoryPoint("2026-12-07T16:00:00Z", "۱۶:۰۰", 88, 12.56),
            BatteryHistoryPoint("2026-12-07T17:00:00Z", "۱۷:۰۰", 89, 12.58),
            BatteryHistoryPoint("2026-12-07T18:00:00Z", "۱۸:۰۰", 90, 12.60),
            BatteryHistoryPoint("2026-12-07T19:00:00Z", "۱۹:۰۰", 91, 12.62),
            BatteryHistoryPoint("2026-12-07T20:00:00Z", "۲۰:۰۰", 92, 12.64)
        )

        val hardwareModules = listOf(
            HardwareModule(
                id = "hw_rpi",
                name = "کنترلر مرکزی",
                model = "Raspberry Pi 3 Model B+",
                busInterface = "SYSTEM / LAN (WebSocket)",
                health = HardwareHealth.HEALTHY,
                pinMapping = "هدر ۴۰ پین ۳.۳ ولت",
                details = "سرور وب‌سوکت پایتون نسخه ۲.۰.۰ • پایگاه‌داده SQLite (WAL)",
                safetyNote = "پایه‌های GPIO دقیقاً ۳.۳ ولتی هستند. هرگز ولتاژ ۵ ولت را مستقیم متصل نکنید.",
                lastCheckUtc = now
            ),
            HardwareModule(
                id = "hw_mcp",
                name = "توسعه‌دهنده MCP23017",
                model = "MCP23017 ۱۶ بیتی I/O",
                busInterface = "I2C-1 (0x20)",
                health = HardwareHealth.HEALTHY,
                pinMapping = "SDA=GPIO2, SCL=GPIO3",
                details = "پورت A (کانال ۱ تا ۸) و پورت B (کانال ۹ تا ۱۶) در حالت خروجی",
                safetyNote = "تغذیه ۳.۳ ولت برای سازگاری مستقیم I2C با رزبری‌پای الزامی است.",
                lastCheckUtc = now
            ),
            HardwareModule(
                id = "hw_relay",
                name = "ماژول رله ۱۶ کاناله",
                model = "رله ۵ ولت اپتوایـزوله ۱۶ کاناله",
                busInterface = "MCP23017 -> CH1..16",
                health = HardwareHealth.HEALTHY,
                pinMapping = "GPA0–GPA7, GPB0–GPB7",
                details = "قطبیت تحریک از فایل پیکربندی قابل تنظیم است (پیش‌فرض ایمن خاموش)",
                safetyNote = "پیش از اتصال بار، قطبیت (Active-Low یا Active-High) را بررسی کنید.",
                lastCheckUtc = now
            ),
            HardwareModule(
                id = "hw_power",
                name = "تشخیص برق اصلی",
                model = "ماژول اپتوکوپلر ایزوله AC",
                busInterface = "GPIO (دیجیتال ۳.۳ ولت)",
                health = HardwareHealth.HEALTHY,
                pinMapping = "GPIO26 (Pull-Up)",
                details = "پایش سیگنال ایزوله و کم‌ولتاژ وضعیت برق شهر",
                safetyNote = "هرگز برق شهر (۲۲۰ ولت AC) را مستقیماً به GPIO متصل نکنید.",
                lastCheckUtc = now
            ),
            HardwareModule(
                id = "hw_batt",
                name = "پایشگر باتری UPS",
                model = "سنسور ولتاژ و جریان INA219",
                busInterface = "I2C-1 (0x40)",
                health = HardwareHealth.HEALTHY,
                pinMapping = "SDA=GPIO2, SCL=GPIO3",
                details = "اندازه‌گیری واقعی ولتاژ و جریان شنت باتری ۱۲ ولت پشتیبان",
                safetyNote = "درصد سلامت باتری در INA219 ساده پشتیبانی نمی‌شود و «در دسترس نیست» نمایش داده می‌شود.",
                lastCheckUtc = now
            ),
            HardwareModule(
                id = "hw_sec",
                name = "گذرگاه سنسورهای امنیتی",
                model = "سنسورهای مگنتی و حرکتی PIR",
                busInterface = "ماتریس ورودی GPIO",
                health = HardwareHealth.HEALTHY,
                pinMapping = "GPIO 5, 6, 13, 17, 19, 22, 27",
                details = "۷ سنسور آنلاین در ۴ زون امنیتی همراه با فیلتر ضدنویز",
                safetyNote = "خروجی سنسور PIR باید ۳.۳ ولت باشد (در صورت ۵ ولت بودن از مقسم ولتاژ استفاده شود).",
                lastCheckUtc = now
            )
        )

        val rules = listOf(
            AutomationRule("ar_1", "روشنایی عصرگاهی راهرو", "هنگام غروب (۱۷:۴۵ UTC)", "روشن کردن کانال ۱۰ راهرو و کانال ۲ نور مخفی", "روزانه • ۱۷:۴۵", true, false, false, "2026-12-07T17:45:00Z"),
            AutomationRule("ar_2", "مسلح‌سازی شبانه دزدگیر", "زمان‌بندی ۲۳:۰۰ UTC", "فعال‌سازی زون‌های محیطی و خاموش کردن چراغ‌های پذیرایی", "روزانه • ۲۳:۰۰", true, true, true, "2026-12-06T23:00:00Z"),
            AutomationRule("ar_3", "مدیریت بار هنگام قطعی برق", "رویداد: قطعی برق اصلی", "خاموش کردن پریزهای غیرضروری (کانال ۱۲ و ۱۶)", "بر اساس رویداد", true, false, false, "2026-12-03T02:14:10Z"),
            AutomationRule("ar_4", "گرم‌سازی صبحگاهی اسپرسو", "روزهای کاری ۰۷:۰۰ UTC", "روشن کردن کانال ۱۲ اسپرسوساز به مدت ۴۵ دقیقه", "شنبه تا چهارشنبه • ۰۷:۰۰", false, false, false, null)
        )

        val logs = listOf(
            AutomationLog("al_1", "روشنایی عصرگاهی راهرو", "زمان‌بندی", "تأیید روشن شدن ۲ از ۲ رله", "2026-12-07T17:45:01Z"),
            AutomationLog("al_2", "سناریوی ورود به خانه", "کاربر (admin)", "اجرای موفق ۴ فرمان سخت‌افزاری", "2026-12-07T17:42:04Z"),
            AutomationLog("al_3", "مسلح‌سازی شبانه دزدگیر", "زمان‌بندی", "فعال‌سازی مجاز زون‌های محیطی انجام شد", "2026-12-06T23:00:01Z")
        )

        val notifications = listOf(
            AppNotification("n_1", "اتصال در حالت شبیه‌سازی", "اپلیکیشن در حالت آزمایشی (Mock WebSocket) فعال است. برای اتصال به رزبری‌پای واقعی به بخش تنظیمات سرور بروید.", now, NotificationSeverity.INFO, NotificationCategory.CONNECTION, false, "کنترلر مرکزی"),
            AppNotification("n_2", "حفاظت محیطی فعال شد", "زمان‌بندی عصرگاهی سلامت و بسته بودن هر ۷ سنسور امنیتی را تأیید کرد.", "2026-12-07T18:10:00Z", NotificationSeverity.NORMAL, NotificationCategory.SECURITY, false, "همه زون‌ها"),
            AppNotification("n_3", "وصل مجدد برق اصلی", "پس از ۲۴ دقیقه و ۳۵ ثانیه کارکرد با باتری UPS، برق شهر وصل شد.", "2026-12-03T02:38:44Z", NotificationSeverity.WARNING, NotificationCategory.POWER, true, "برق اصلی")
        )

        return SystemSnapshot(
            serverVersion = "2.0.0-mock",
            controllerModel = "رزبری‌پای ۳ مدل B+ (شبیه‌سازی)",
            uptimeText = "۱۴ روز و ۶ ساعت",
            cpuTempC = 46.8,
            lastSyncUtc = now,
            isMockData = true,
            rooms = rooms,
            devices = devices,
            securityState = securityState,
            activeIntrusionZone = null,
            securityZones = zones,
            securitySensors = sensors,
            securityEvents = securityEvents,
            powerStatus = powerStatus,
            powerEvents = powerEvents,
            batteryStatus = batteryStatus,
            batteryHistory = batteryHistory,
            hardwareModules = hardwareModules,
            scenes = defaultScenes(),
            automationRules = rules,
            automationLogs = logs,
            notifications = notifications
        )
    }

    companion object {
        fun defaultScenes(): List<SmartScene> = listOf(
            SmartScene(
                id = "scene_home",
                name = "ورود به خانه",
                subtitle = "روشنایی خوش‌آمدگویی و غیرفعال‌سازی دزدگیر",
                iconKey = "home",
                isDefault = true,
                actions = listOf(
                    SceneAction(1, "لوستر اصلی پذیرایی", true),
                    SceneAction(2, "نور مخفی سقف", true),
                    SceneAction(6, "آویز جزیره آشپزخانه", true),
                    SceneAction(11, "تلویزیون و سینمای خانگی", true)
                ),
                securityTarget = "DISARM",
                requiresAuth = true
            ),
            SmartScene(
                id = "scene_away",
                name = "خروج از منزل",
                subtitle = "خاموش کردن همه چراغ‌ها و فعال‌سازی دزدگیر",
                iconKey = "away",
                isDefault = true,
                actions = (1..10).map { SceneAction(it, "چراغ کانال $it", false) },
                securityTarget = "ARM",
                requiresAuth = true
            ),
            SmartScene(
                id = "scene_night",
                name = "حالت شب",
                subtitle = "نور ملایم راهرو و حفاظت محیطی",
                iconKey = "night",
                isDefault = true,
                actions = listOf(
                    SceneAction(1, "لوستر اصلی پذیرایی", false),
                    SceneAction(2, "نور مخفی سقف", false),
                    SceneAction(6, "آویز جزیره آشپزخانه", false),
                    SceneAction(9, "هالوژن‌های اتاق کار", false),
                    SceneAction(10, "چراغ راهنمای راهرو", true)
                ),
                securityTarget = "ARM",
                requiresAuth = true
            ),
            SmartScene(
                id = "scene_relax",
                name = "استراحت",
                subtitle = "نور مخفی گرم و رسانه",
                iconKey = "relax",
                isDefault = true,
                actions = listOf(
                    SceneAction(1, "لوستر اصلی پذیرایی", false),
                    SceneAction(2, "نور مخفی سقف", true),
                    SceneAction(4, "آباژور کنار تخت", true),
                    SceneAction(11, "تلویزیون و سینمای خانگی", true)
                )
            ),
            SmartScene(
                id = "scene_all_off",
                name = "خاموشی کامل",
                subtitle = "قطع هر ۱۶ خروجی رله",
                iconKey = "power_off",
                isDefault = true,
                actions = (1..16).map { SceneAction(it, "رله کانال $it", false) }
            )
        )
    }
}
