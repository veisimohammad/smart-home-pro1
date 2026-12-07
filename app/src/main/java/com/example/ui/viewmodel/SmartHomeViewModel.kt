package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SettingsStore
import com.example.data.model.AppNotification
import com.example.data.model.AutomationLog
import com.example.data.model.AutomationRule
import com.example.data.model.BatteryHistoryPoint
import com.example.data.model.BatteryState
import com.example.data.model.BatteryStatus
import com.example.data.model.ConnectionMode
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
import com.example.data.model.ServerConfig
import com.example.data.model.SmartScene
import com.example.data.model.SystemSnapshot
import com.example.data.model.UserRole
import com.example.data.model.UserSession
import com.example.data.transport.ConnectionTestResult
import com.example.data.transport.MockSmartHomeTransport
import com.example.data.transport.ServerPushEvent
import com.example.data.transport.SmartHomeTransport
import com.example.data.transport.WebSocketSmartHomeTransport
import com.example.ui.util.PersianFormat
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class SmartHomeUiState(
    val isLoading: Boolean = true,
    val config: ServerConfig = ServerConfig(),
    val connectionState: ConnectionState = ConnectionState.OFFLINE,
    val userSession: UserSession = UserSession("guest", "خارج‌شده", UserRole.STANDARD, false),
    val serverVersion: String = "—",
    val controllerModel: String = "رزبری‌پای ۳ مدل B+",
    val uptimeText: String = PersianFormat.NOT_AVAILABLE,
    val cpuTempC: Double? = null,
    val lastSyncUtc: String? = null,
    val isShowingCachedData: Boolean = false,
    val isMockData: Boolean = true,
    val rooms: List<Room> = emptyList(),
    val devices: List<RelayDevice> = emptyList(),
    val securityState: SecurityState = SecurityState.DISARMED,
    val activeIntrusionZone: String? = null,
    val securityZones: List<SecurityZone> = emptyList(),
    val securitySensors: List<SecuritySensor> = emptyList(),
    val securityEvents: List<SecurityEvent> = emptyList(),
    val powerStatus: PowerStatus = PowerStatus(
        state = PowerState.POWER_SENSOR_OFFLINE,
        isMainsAvailable = false,
        totalFailuresCount = 0,
        lastFailureUtc = null,
        lastRestorationUtc = null,
        lastUpdatedUtc = ""
    ),
    val powerEvents: List<PowerEvent> = emptyList(),
    val batteryStatus: BatteryStatus = BatteryStatus(
        state = BatteryState.BATTERY_SENSOR_OFFLINE,
        percentage = null,
        voltage = null,
        currentAmps = null,
        healthPercent = null,
        estimatedMinutes = null,
        isCharging = null,
        lastUpdatedUtc = ""
    ),
    val batteryHistory: List<BatteryHistoryPoint> = emptyList(),
    val hardwareModules: List<HardwareModule> = emptyList(),
    val scenes: List<SmartScene> = emptyList(),
    val automationRules: List<AutomationRule> = emptyList(),
    val automationLogs: List<AutomationLog> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val snackbarMessage: String? = null,
    val isBulkCommandPending: Boolean = false,
    val isTestingConnection: Boolean = false,
    val lastConnectionTest: ConnectionTestResult? = null,
    val authError: String? = null,
    val failedLoginAttempts: Int = 0
) {
    val lights: List<RelayDevice> get() = devices.filter { it.type == DeviceType.LIGHT }
    val smartPlugs: List<RelayDevice> get() = devices.filter { it.type == DeviceType.SMART_PLUG }
    val activeLightsCount: Int get() = lights.count { it.isOn }
    val activePlugsCount: Int get() = smartPlugs.count { it.isOn }
    val offlineDevicesCount: Int get() = devices.count { !it.isOnline } + securitySensors.count { !it.isOnline }
    val unreadNotificationsCount: Int get() = notifications.count { !it.isRead }
    val canControlHardware: Boolean get() = connectionState == ConnectionState.ONLINE && userSession.isAuthenticated
    val isAdmin: Boolean get() = userSession.isAuthenticated && userSession.role == UserRole.ADMIN
}

class SmartHomeViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(application.applicationContext)
    private val wsTransport = WebSocketSmartHomeTransport()
    private val mockTransport = MockSmartHomeTransport()

    private var activeTransport: SmartHomeTransport = mockTransport
    private var stateCollectorJob: Job? = null
    private var eventCollectorJob: Job? = null

    private val _uiState = MutableStateFlow(SmartHomeUiState())
    val uiState: StateFlow<SmartHomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val savedConfig = settingsStore.serverConfig.first()
            val savedSync = settingsStore.lastSyncUtc.first()
            _uiState.update { it.copy(config = savedConfig, lastSyncUtc = savedSync) }

            if (savedConfig.connectionMode == ConnectionMode.MOCK_PROTOTYPE) {
                attachAndConnect(savedConfig, password = "")
            } else {
                bindTransport(wsTransport)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isMockData = false,
                        isShowingCachedData = savedSync != null,
                        scenes = MockSmartHomeTransport.defaultScenes()
                    )
                }
            }
        }
    }

    private fun bindTransport(transport: SmartHomeTransport) {
        activeTransport = transport
        stateCollectorJob?.cancel()
        eventCollectorJob?.cancel()

        stateCollectorJob = viewModelScope.launch {
            transport.connectionState.collect { conn ->
                _uiState.update { prev ->
                    val becameOffline = prev.connectionState == ConnectionState.ONLINE && conn == ConnectionState.OFFLINE
                    val updatedNotifs = if (becameOffline) {
                        listOf(
                            AppNotification(
                                id = UUID.randomUUID().toString(),
                                title = "قطع ارتباط با سرور",
                                description = "اتصال پایدار وب‌سوکت با ${prev.config.buildWebSocketUrl()} قطع شد. کنترل‌ها غیرفعال و آخرین وضعیت ذخیره‌شده نمایش داده می‌شود.",
                                timestampUtc = WebSocketSmartHomeTransport.nowUtcIso(),
                                severity = NotificationSeverity.CRITICAL,
                                category = NotificationCategory.CONNECTION,
                                isRead = false,
                                relatedTarget = "سرور رزبری‌پای"
                            )
                        ) + prev.notifications
                    } else prev.notifications

                    prev.copy(
                        connectionState = conn,
                        isShowingCachedData = conn != ConnectionState.ONLINE && prev.devices.isNotEmpty(),
                        notifications = updatedNotifs
                    )
                }
            }
        }

        eventCollectorJob = viewModelScope.launch {
            transport.events.collect { event ->
                handlePushEvent(event)
            }
        }
    }

    fun attachAndConnect(config: ServerConfig, password: String) {
        viewModelScope.launch {
            settingsStore.saveConfig(config)
            wsTransport.disconnect()
            mockTransport.disconnect()

            val target = if (config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) mockTransport else wsTransport
            bindTransport(target)

            _uiState.update {
                it.copy(
                    config = config,
                    isLoading = true,
                    authError = null,
                    isMockData = target.isMock
                )
            }

            val auth = target.connect(config, password)
            if (auth.success) {
                val snapshot = target.requestFullStatus()
                if (snapshot != null) {
                    applySnapshot(snapshot)
                    settingsStore.saveLastSync(snapshot.lastSyncUtc)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        failedLoginAttempts = 0,
                        authError = null,
                        userSession = UserSession(
                            username = auth.username,
                            displayName = auth.displayName,
                            role = auth.role,
                            isAuthenticated = true,
                            sessionExpiresUtc = auth.expiresUtc
                        ),
                        snackbarMessage = auth.message
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        failedLoginAttempts = it.failedLoginAttempts + 1,
                        authError = auth.message,
                        userSession = UserSession(config.username, "خارج‌شده", UserRole.STANDARD, false),
                        snackbarMessage = auth.message
                    )
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            activeTransport.disconnect()
            _uiState.update {
                it.copy(
                    userSession = UserSession("guest", "خارج‌شده", UserRole.STANDARD, false),
                    connectionState = ConnectionState.OFFLINE,
                    isShowingCachedData = it.devices.isNotEmpty(),
                    snackbarMessage = "از حساب کاربری خارج شدید — کنترل سخت‌افزار قفل شد"
                )
            }
        }
    }

    fun switchConnectionMode(mode: ConnectionMode) {
        val current = _uiState.value.config
        if (current.connectionMode == mode) return
        val updated = current.copy(connectionMode = mode)
        viewModelScope.launch {
            settingsStore.setConnectionMode(mode)
            if (mode == ConnectionMode.MOCK_PROTOTYPE) {
                attachAndConnect(updated, "")
            } else {
                mockTransport.disconnect()
                bindTransport(wsTransport)
                _uiState.update {
                    it.copy(
                        config = updated,
                        isMockData = false,
                        connectionState = ConnectionState.OFFLINE,
                        userSession = UserSession(updated.username, "متصل نیست", UserRole.STANDARD, false),
                        isShowingCachedData = it.devices.isNotEmpty(),
                        snackbarMessage = "حالت وب‌سوکت واقعی فعال شد. از بخش پیکربندی سرور متصل شوید."
                    )
                }
            }
        }
    }

    fun toggleDarkTheme(isDark: Boolean) {
        viewModelScope.launch {
            settingsStore.setDarkTheme(isDark)
            _uiState.update { it.copy(config = it.config.copy(isDarkTheme = isDark)) }
        }
    }

    fun saveServerConfig(config: ServerConfig) {
        viewModelScope.launch {
            settingsStore.saveConfig(config)
            _uiState.update { it.copy(config = config, snackbarMessage = "تنظیمات سرور ذخیره شد") }
        }
    }

    fun testServerConnection(config: ServerConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, lastConnectionTest = null) }
            val probeTransport: SmartHomeTransport =
                if (config.connectionMode == ConnectionMode.REAL_WEBSOCKET) wsTransport else mockTransport
            val result = probeTransport.testConnection(config)
            _uiState.update { it.copy(isTestingConnection = false, lastConnectionTest = result) }
        }
    }

    /**
     * Never optimistically updates relay state on tap!
     * Waits for explicit WebSocket server acknowledgment before updating ON/OFF state.
     */
    fun toggleRelayDevice(channel: Int, targetOn: Boolean) {
        val state = _uiState.value
        if (!state.canControlHardware) {
            postMessage("سرور متصل نیست یا احراز هویت انجام نشده است")
            return
        }
        viewModelScope.launch {
            _uiState.update { s ->
                s.copy(devices = s.devices.map { d ->
                    if (d.channel == channel) d.copy(isPendingAck = true, lastError = null) else d
                })
            }

            val result = activeTransport.setRelayChannel(channel, targetOn)
            val now = WebSocketSmartHomeTransport.nowUtcIso()

            _uiState.update { s ->
                s.copy(
                    devices = s.devices.map { d ->
                        if (d.channel == channel) {
                            if (result.success && result.confirmedStateOn != null) {
                                d.copy(
                                    isOn = result.confirmedStateOn,
                                    isPendingAck = false,
                                    lastUpdatedUtc = now,
                                    lastError = null
                                )
                            } else {
                                d.copy(isPendingAck = false, lastError = result.message)
                            }
                        } else d
                    },
                    lastSyncUtc = if (result.success) now else s.lastSyncUtc,
                    snackbarMessage = result.message
                )
            }
        }
    }

    fun setAllLights(turnOn: Boolean) {
        val lightChannels = _uiState.value.lights.filter { it.isOnline }.map { it.channel }
        if (lightChannels.isEmpty()) return
        setBulkChannels(lightChannels, turnOn, if (turnOn) "همه چراغ‌ها روشن شدند" else "همه چراغ‌ها خاموش شدند")
    }

    fun setRoomDevices(roomId: String, turnOn: Boolean) {
        val channels = _uiState.value.devices.filter { it.roomId == roomId && it.isOnline }.map { it.channel }
        if (channels.isEmpty()) {
            postMessage("دستگاه آنلاینی به این اتاق اختصاص داده نشده است")
            return
        }
        setBulkChannels(channels, turnOn, if (turnOn) "همه دستگاه‌های اتاق روشن شدند" else "همه دستگاه‌های اتاق خاموش شدند")
    }

    private fun setBulkChannels(channels: List<Int>, turnOn: Boolean, label: String) {
        if (!_uiState.value.canControlHardware) {
            postMessage("سرور آفلاین است — فرمان گروهی غیرفعال است")
            return
        }
        viewModelScope.launch {
            _uiState.update { s ->
                s.copy(
                    isBulkCommandPending = true,
                    devices = s.devices.map { if (it.channel in channels) it.copy(isPendingAck = true) else it }
                )
            }
            val result = activeTransport.setBulkRelays(channels, turnOn)
            val now = WebSocketSmartHomeTransport.nowUtcIso()
            _uiState.update { s ->
                s.copy(
                    isBulkCommandPending = false,
                    devices = s.devices.map { d ->
                        if (d.channel in channels) {
                            d.copy(
                                isPendingAck = false,
                                isOn = if (result.success && result.confirmedStateOn != null) result.confirmedStateOn else d.isOn,
                                lastUpdatedUtc = if (result.success) now else d.lastUpdatedUtc,
                                lastError = if (result.success) null else result.message
                            )
                        } else d
                    },
                    snackbarMessage = if (result.success) "$label (${PersianFormat.digits(result.latencyMs.toString())} میلی‌ثانیه)" else result.message
                )
            }
        }
    }

    fun setSecurityArmed(arm: Boolean) {
        if (!_uiState.value.canControlHardware) {
            postMessage("سرور آفلاین است — تغییر وضعیت امنیتی ممکن نیست")
            return
        }
        if (!arm && !_uiState.value.isAdmin) {
            postMessage("برای غیرفعال‌سازی دزدگیر دسترسی مدیر (Admin) الزامی است")
            return
        }
        viewModelScope.launch {
            val result = activeTransport.setSecurityArmed(arm)
            postMessage(result.message)
        }
    }

    fun acknowledgeIntrusionAlarm() {
        val session = _uiState.value.userSession
        if (!_uiState.value.canControlHardware) {
            postMessage("برای تأیید هشدار نفوذ ابتدا به سرور متصل شوید")
            return
        }
        if (session.role != UserRole.ADMIN) {
            postMessage("فقط کاربران مدیر مجاز به تأیید و خاموش‌سازی هشدار نفوذ هستند")
            return
        }
        viewModelScope.launch {
            val res = activeTransport.acknowledgeAlarm(session.username)
            if (res.success) {
                val now = WebSocketSmartHomeTransport.nowUtcIso()
                _uiState.update { s ->
                    s.copy(
                        activeIntrusionZone = null,
                        securityState = SecurityState.SECURE,
                        securitySensors = s.securitySensors.map {
                            it.copy(
                                isTriggered = false,
                                valueText = if (it.type.name.contains("PIR")) "عادی" else "بسته"
                            )
                        },
                        securityEvents = listOf(
                            SecurityEvent(
                                id = UUID.randomUUID().toString(),
                                eventType = "ALARM_ACKNOWLEDGED",
                                zoneName = s.activeIntrusionZone?.let { PersianFormat.zoneLabel(it) } ?: "همه زون‌ها",
                                description = "هشدار نفوذ توسط ${session.username} تأیید و خاموش شد",
                                timestampUtc = now,
                                severity = NotificationSeverity.NORMAL,
                                acknowledged = true,
                                acknowledgedBy = session.username
                            )
                        ) + s.securityEvents,
                        snackbarMessage = res.message
                    )
                }
            } else {
                postMessage(res.message)
            }
        }
    }

    fun executeScene(scene: SmartScene) {
        if (!_uiState.value.canControlHardware) {
            postMessage("سرور آفلاین است — اجرای سناریو غیرفعال است")
            return
        }
        if (scene.requiresAuth && scene.securityTarget == "DISARM" && !_uiState.value.isAdmin) {
            postMessage("اجرای سناریوی غیرفعال‌کننده دزدگیر نیازمند دسترسی مدیر است")
            return
        }
        viewModelScope.launch {
            val pairs = scene.actions.map { it.channel to it.targetOn }
            val result = activeTransport.executeScene(scene.id, pairs, scene.securityTarget)
            val now = WebSocketSmartHomeTransport.nowUtcIso()
            _uiState.update { s ->
                s.copy(
                    automationLogs = listOf(
                        AutomationLog(
                            id = UUID.randomUUID().toString(),
                            ruleOrSceneName = "سناریوی ${scene.name}",
                            source = "کاربر (${s.userSession.username})",
                            outcome = if (result.success) "تأیید شد (${PersianFormat.intFa(scene.actions.size)} فرمان)" else "خطا: ${result.message}",
                            timestampUtc = now
                        )
                    ) + s.automationLogs,
                    snackbarMessage = result.message
                )
            }
        }
    }

    fun createRoom(name: String, iconKey: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val newRoom = Room(
            id = "room_${System.currentTimeMillis()}",
            name = clean,
            iconKey = iconKey,
            accentHex = 0xFF2563EB
        )
        _uiState.update { it.copy(rooms = it.rooms + newRoom, snackbarMessage = "اتاق «$clean» ایجاد شد") }
    }

    fun renameRoom(roomId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        _uiState.update { s ->
            s.copy(
                rooms = s.rooms.map { if (it.id == roomId) it.copy(name = clean) else it },
                snackbarMessage = "نام اتاق به «$clean» تغییر یافت"
            )
        }
    }

    fun updateDeviceMeta(channel: Int, newName: String, newRoomId: String, newIcon: DeviceIconKey) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        _uiState.update { s ->
            s.copy(
                devices = s.devices.map {
                    if (it.channel == channel) it.copy(name = clean, roomId = newRoomId, iconKey = newIcon) else it
                },
                snackbarMessage = "${PersianFormat.channelFa(channel)} («$clean») به‌روزرسانی شد"
            )
        }
    }

    fun assignDeviceToRoom(channel: Int, roomId: String) {
        _uiState.update { s ->
            s.copy(
                devices = s.devices.map { if (it.channel == channel) it.copy(roomId = roomId) else it },
                snackbarMessage = "اختصاص دستگاه به اتاق به‌روزرسانی شد"
            )
        }
    }

    fun createCustomScene(name: String, subtitle: String, actions: List<SceneAction>) {
        val clean = name.trim()
        if (clean.isEmpty() || actions.isEmpty()) return
        val scene = SmartScene(
            id = "scene_${System.currentTimeMillis()}",
            name = clean,
            subtitle = subtitle.ifBlank { "${PersianFormat.intFa(actions.size)} فرمان رله" },
            iconKey = "custom",
            isDefault = false,
            actions = actions
        )
        _uiState.update { it.copy(scenes = it.scenes + scene, snackbarMessage = "سناریوی «$clean» ذخیره شد") }
    }

    fun toggleAutomationRule(ruleId: String, enabled: Boolean) {
        _uiState.update { s ->
            s.copy(
                automationRules = s.automationRules.map {
                    if (it.id == ruleId) it.copy(isEnabled = enabled) else it
                },
                snackbarMessage = if (enabled) "قانون اتوماسیون فعال شد" else "قانون اتوماسیون متوقف شد"
            )
        }
    }

    fun markNotificationRead(id: String) {
        _uiState.update { s ->
            s.copy(notifications = s.notifications.map { if (it.id == id) it.copy(isRead = true) else it })
        }
    }

    fun markAllNotificationsRead() {
        _uiState.update { s ->
            s.copy(notifications = s.notifications.map { it.copy(isRead = true) })
        }
    }

    fun refreshStatus() {
        viewModelScope.launch {
            val snap = activeTransport.requestFullStatus()
            if (snap != null) {
                applySnapshot(snap)
                settingsStore.saveLastSync(snap.lastSyncUtc)
                postMessage("وضعیت دستگاه‌ها با سرور همگام‌سازی شد")
            } else {
                postMessage("امکان همگام‌سازی نیست — سرور متصل نیست")
            }
        }
    }

    // Mock Prototype Event Simulators (strictly guarded to MOCK_PROTOTYPE)
    fun simulateMockIntrusion() {
        if (_uiState.value.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) mockTransport.simulateIntrusion()
    }

    fun simulateMockMotion() {
        if (_uiState.value.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) mockTransport.simulateMotionEvent()
    }

    fun simulateMockClimate() {
        if (_uiState.value.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) mockTransport.simulateClimateUpdate()
    }

    fun simulateMockPowerFailure() {
        if (_uiState.value.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) mockTransport.simulatePowerFailure()
    }

    fun simulateMockPowerRestored() {
        if (_uiState.value.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) mockTransport.simulatePowerRestored()
    }

    fun simulateMockLowBattery(critical: Boolean) {
        if (_uiState.value.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) mockTransport.simulateLowBattery(critical)
    }

    fun simulateMockSensorOffline() {
        if (_uiState.value.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) mockTransport.simulateSensorOffline()
    }

    fun simulateMockHardwareWarning() {
        if (_uiState.value.config.connectionMode == ConnectionMode.MOCK_PROTOTYPE) mockTransport.simulateHardwareError()
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun postMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    private fun applySnapshot(snap: SystemSnapshot) {
        _uiState.update {
            it.copy(
                serverVersion = snap.serverVersion,
                controllerModel = snap.controllerModel,
                uptimeText = snap.uptimeText,
                cpuTempC = snap.cpuTempC,
                lastSyncUtc = snap.lastSyncUtc,
                isMockData = snap.isMockData,
                isShowingCachedData = false,
                rooms = snap.rooms,
                devices = snap.devices,
                securityState = snap.securityState,
                activeIntrusionZone = snap.activeIntrusionZone,
                securityZones = snap.securityZones,
                securitySensors = snap.securitySensors,
                securityEvents = snap.securityEvents.ifEmpty { it.securityEvents },
                powerStatus = snap.powerStatus,
                powerEvents = snap.powerEvents.ifEmpty { it.powerEvents },
                batteryStatus = snap.batteryStatus,
                batteryHistory = snap.batteryHistory.ifEmpty { it.batteryHistory },
                hardwareModules = snap.hardwareModules,
                scenes = snap.scenes.ifEmpty { it.scenes },
                automationRules = snap.automationRules.ifEmpty { it.automationRules },
                automationLogs = snap.automationLogs.ifEmpty { it.automationLogs },
                notifications = snap.notifications.ifEmpty { it.notifications }
            )
        }
    }

    private fun handlePushEvent(event: ServerPushEvent) {
        when (event) {
            is ServerPushEvent.Reconnected -> {
                // Automatic synchronization of device states after WebSocket reconnection
                viewModelScope.launch {
                    val snap = activeTransport.requestFullStatus()
                    if (snap != null) {
                        applySnapshot(snap)
                        settingsStore.saveLastSync(snap.lastSyncUtc)
                        postMessage("اتصال مجدد برقرار و وضعیت دستگاه‌ها همگام‌سازی شد")
                    }
                }
            }
            is ServerPushEvent.RelayStateChanged -> {
                _uiState.update { s ->
                    s.copy(
                        lastSyncUtc = event.timestampUtc,
                        devices = s.devices.map { d ->
                            if (d.channel == event.channel) {
                                d.copy(
                                    isOn = event.isOn,
                                    isPendingAck = false,
                                    lastUpdatedUtc = event.timestampUtc,
                                    powerWatts = event.powerWatts ?: d.powerWatts
                                )
                            } else d
                        }
                    )
                }
            }
            is ServerPushEvent.SensorStateChanged -> {
                val zoneFa = PersianFormat.zoneLabel(event.zoneId)
                val statusFa = when (event.sensorCategory) {
                    "MOTION" -> if (event.triggered) "حرکت تشخیص داده شد" else "عادی"
                    else -> if (event.triggered) "باز" else "بسته"
                }
                val evCode = when (event.sensorCategory) {
                    "MOTION" -> "MOTION_DETECTED"
                    "WINDOW" -> "WINDOW_OPENED"
                    else -> "DOOR_OPENED"
                }
                _uiState.update { s ->
                    s.copy(
                        lastSyncUtc = event.timestampUtc,
                        securitySensors = s.securitySensors.map { sens ->
                            if (sens.id == event.sensorId || sens.name == event.sensorName) {
                                sens.copy(isTriggered = event.triggered, valueText = statusFa, lastUpdatedUtc = event.timestampUtc)
                            } else sens
                        },
                        securityEvents = if (event.triggered) {
                            listOf(
                                SecurityEvent(
                                    id = UUID.randomUUID().toString(),
                                    eventType = evCode,
                                    zoneName = zoneFa,
                                    description = "${event.sensorName}: $statusFa",
                                    timestampUtc = event.timestampUtc,
                                    severity = NotificationSeverity.INFO,
                                    acknowledged = true
                                )
                            ) + s.securityEvents
                        } else s.securityEvents,
                        snackbarMessage = "${event.sensorName}: $statusFa"
                    )
                }
            }
            is ServerPushEvent.ClimateUpdated -> {
                _uiState.update { s ->
                    s.copy(
                        lastSyncUtc = event.timestampUtc,
                        rooms = s.rooms.map { r ->
                            if (r.id == event.roomId) {
                                r.copy(
                                    temperatureC = event.temperatureC ?: r.temperatureC,
                                    humidityPercent = event.humidityPercent ?: r.humidityPercent
                                )
                            } else r
                        },
                        snackbarMessage = "به‌روزرسانی دما و رطوبت دریافت شد"
                    )
                }
            }
            is ServerPushEvent.IntrusionDetected -> {
                val id = UUID.randomUUID().toString()
                val zoneFa = PersianFormat.zoneLabel(event.zone)
                _uiState.update { s ->
                    s.copy(
                        securityState = SecurityState.INTRUSION_DETECTED,
                        activeIntrusionZone = event.zone,
                        lastSyncUtc = event.timestampUtc,
                        securitySensors = s.securitySensors.map { sens ->
                            if (sens.zoneId == event.zone && sens.name == event.sensorName) {
                                sens.copy(isTriggered = true, valueText = "تحریک‌شده / باز", lastUpdatedUtc = event.timestampUtc)
                            } else sens
                        },
                        securityEvents = listOf(
                            SecurityEvent(
                                id = id,
                                eventType = "INTRUSION_DETECTED",
                                zoneName = zoneFa,
                                description = "${event.sensorName} در حالت مسلح تحریک شد",
                                timestampUtc = event.timestampUtc,
                                severity = NotificationSeverity.CRITICAL,
                                acknowledged = false
                            )
                        ) + s.securityEvents,
                        notifications = listOf(
                            AppNotification(
                                id = "n_$id",
                                title = "هشدار نفوذ تشخیص داده شد!",
                                description = "${event.sensorName} در زون $zoneFa تحریک شد",
                                timestampUtc = event.timestampUtc,
                                severity = NotificationSeverity.CRITICAL,
                                category = NotificationCategory.INTRUSION,
                                isRead = false,
                                relatedTarget = zoneFa
                            )
                        ) + s.notifications,
                        snackbarMessage = "هشدار فوری: نفوذ در زون $zoneFa"
                    )
                }
            }
            is ServerPushEvent.SecurityStateChanged -> {
                val desc = event.description.ifBlank {
                    "وضعیت امنیتی به ${PersianFormat.eventTypeLabel(event.state.name)} تغییر یافت"
                }
                _uiState.update { s ->
                    s.copy(
                        securityState = event.state,
                        activeIntrusionZone = if (event.state != SecurityState.INTRUSION_DETECTED) null else s.activeIntrusionZone,
                        lastSyncUtc = event.timestampUtc,
                        securityEvents = listOf(
                            SecurityEvent(
                                id = UUID.randomUUID().toString(),
                                eventType = event.state.name,
                                zoneName = "همه زون‌ها",
                                description = desc,
                                timestampUtc = event.timestampUtc,
                                severity = NotificationSeverity.INFO,
                                acknowledged = true
                            )
                        ) + s.securityEvents
                    )
                }
            }
            is ServerPushEvent.PowerEventPushed -> {
                val isFailure = event.state == PowerState.POWER_FAILURE_DETECTED
                val id = UUID.randomUUID().toString()
                _uiState.update { s ->
                    s.copy(
                        lastSyncUtc = event.timestampUtc,
                        powerStatus = s.powerStatus.copy(
                            state = event.state,
                            isMainsAvailable = !isFailure,
                            activeOutageSeconds = if (isFailure) 1L else null,
                            totalFailuresCount = if (isFailure) s.powerStatus.totalFailuresCount + 1 else s.powerStatus.totalFailuresCount,
                            lastFailureUtc = if (isFailure) event.timestampUtc else s.powerStatus.lastFailureUtc,
                            lastRestorationUtc = if (!isFailure) event.timestampUtc else s.powerStatus.lastRestorationUtc,
                            lastUpdatedUtc = event.timestampUtc
                        ),
                        powerEvents = listOf(
                            PowerEvent(
                                id = id,
                                eventType = if (isFailure) "POWER_FAILURE" else "POWER_RESTORED",
                                durationText = if (isFailure) "قطعی فعال" else "وصل شد",
                                description = if (isFailure) "برق اصلی قطع شد — سیستم روی باتری پشتیبان UPS است" else "برق اصلی شهر مجدداً وصل شد",
                                timestampUtc = event.timestampUtc,
                                severity = if (isFailure) NotificationSeverity.CRITICAL else NotificationSeverity.NORMAL
                            )
                        ) + s.powerEvents,
                        notifications = listOf(
                            AppNotification(
                                id = "np_$id",
                                title = if (isFailure) "قطعی برق اصلی" else "وصل مجدد برق اصلی",
                                description = if (isFailure) "سنسور ایزوله برق، قطع برق شهر را گزارش کرد." else "برق اصلی در دسترس قرار گرفت.",
                                timestampUtc = event.timestampUtc,
                                severity = if (isFailure) NotificationSeverity.CRITICAL else NotificationSeverity.NORMAL,
                                category = NotificationCategory.POWER,
                                isRead = false,
                                relatedTarget = "برق اصلی"
                            )
                        ) + s.notifications,
                        snackbarMessage = if (isFailure) "هشدار: قطعی برق اصلی تشخیص داده شد" else "برق اصلی مجدداً وصل شد"
                    )
                }
            }
            is ServerPushEvent.BatteryStatusChanged -> {
                val isCritical = event.state == BatteryState.CRITICAL_BATTERY
                val isLow = event.state == BatteryState.LOW_BATTERY
                _uiState.update { s ->
                    val newPoint = if (event.percentage != null && event.voltage != null) {
                        val label = PersianFormat.formatUtcToLocalTime(event.timestampUtc)
                        (s.batteryHistory + BatteryHistoryPoint(event.timestampUtc, label, event.percentage, event.voltage)).takeLast(10)
                    } else s.batteryHistory

                    val addedNotifs = if (isLow || isCritical) {
                        val pctFa = event.percentage?.let { "${PersianFormat.intFa(it)}٪" } ?: "—"
                        val voltFa = event.voltage?.let { "${PersianFormat.doubleFa(it, 2)} ولت" } ?: "—"
                        listOf(
                            AppNotification(
                                id = UUID.randomUUID().toString(),
                                title = if (isCritical) "شارژ بحرانی باتری ($pctFa)" else "شارژ کم باتری ($pctFa)",
                                description = "باتری پشتیبان UPS با ولتاژ $voltFa در حال دشارژ است.",
                                timestampUtc = event.timestampUtc,
                                severity = if (isCritical) NotificationSeverity.CRITICAL else NotificationSeverity.WARNING,
                                category = NotificationCategory.BATTERY,
                                isRead = false,
                                relatedTarget = "باتری پشتیبان"
                            )
                        ) + s.notifications
                    } else s.notifications

                    s.copy(
                        lastSyncUtc = event.timestampUtc,
                        batteryStatus = s.batteryStatus.copy(
                            state = event.state,
                            percentage = event.percentage,
                            voltage = event.voltage,
                            currentAmps = event.currentAmps,
                            isCharging = event.charging,
                            lastUpdatedUtc = event.timestampUtc
                        ),
                        batteryHistory = newPoint,
                        notifications = addedNotifs
                    )
                }
            }
            is ServerPushEvent.SensorOffline -> {
                val zoneFa = PersianFormat.zoneLabel(event.zoneName)
                _uiState.update { s ->
                    s.copy(
                        securityState = SecurityState.SENSOR_OFFLINE,
                        securitySensors = s.securitySensors.map { sens ->
                            if (sens.id == event.sensorId) sens.copy(isOnline = false, valueText = "آفلاین", lastUpdatedUtc = event.timestampUtc) else sens
                        },
                        notifications = listOf(
                            AppNotification(
                                id = UUID.randomUUID().toString(),
                                title = "قطع ارتباط سنسور: ${event.sensorName}",
                                description = "پاسخ سنسور در زون $zoneFa دریافت نشد.",
                                timestampUtc = event.timestampUtc,
                                severity = NotificationSeverity.WARNING,
                                category = NotificationCategory.HARDWARE,
                                isRead = false,
                                relatedTarget = zoneFa
                            )
                        ) + s.notifications,
                        snackbarMessage = "هشدار: ارتباط با ${event.sensorName} قطع شد"
                    )
                }
            }
            is ServerPushEvent.HardwareStatusChanged -> {
                val sev = when (event.health) {
                    HardwareHealth.HEALTHY -> NotificationSeverity.NORMAL
                    HardwareHealth.WARNING -> NotificationSeverity.WARNING
                    else -> NotificationSeverity.CRITICAL
                }
                _uiState.update { s ->
                    s.copy(
                        hardwareModules = s.hardwareModules.map { m ->
                            if (m.id == event.moduleId) m.copy(health = event.health, details = event.detail, lastCheckUtc = event.timestampUtc) else m
                        },
                        notifications = listOf(
                            AppNotification(
                                id = UUID.randomUUID().toString(),
                                title = "وضعیت سخت‌افزار: ${event.moduleName}",
                                description = event.detail,
                                timestampUtc = event.timestampUtc,
                                severity = sev,
                                category = NotificationCategory.HARDWARE,
                                isRead = false,
                                relatedTarget = event.moduleName
                            )
                        ) + s.notifications,
                        snackbarMessage = "${event.moduleName}: ${event.detail}"
                    )
                }
            }
            is ServerPushEvent.ServerStatusChanged -> {
                _uiState.update { s ->
                    s.copy(
                        uptimeText = event.uptimeText ?: s.uptimeText,
                        cpuTempC = event.cpuTempC ?: s.cpuTempC,
                        lastSyncUtc = event.timestampUtc,
                        snackbarMessage = event.message ?: s.snackbarMessage
                    )
                }
            }
            is ServerPushEvent.FullSnapshot -> applySnapshot(event.snapshot)
            is ServerPushEvent.ServerError -> postMessage("خطای سرور (${event.code}): ${event.message}")
        }
    }

    override fun onCleared() {
        super.onCleared()
        viewModelScope.launch {
            wsTransport.disconnect()
            mockTransport.disconnect()
        }
    }
}
