package com.example.data.model

enum class ConnectionMode {
    MOCK_PROTOTYPE,
    REAL_WEBSOCKET
}

enum class ConnectionState {
    ONLINE,
    CONNECTING,
    RECONNECTING,
    OFFLINE,
    AUTH_FAILED
}

enum class UserRole {
    ADMIN,
    STANDARD
}

data class UserSession(
    val username: String,
    val displayName: String,
    val role: UserRole,
    val isAuthenticated: Boolean,
    val sessionExpiresUtc: String? = null
)

data class ServerConfig(
    val host: String = "192.168.1.100",
    val port: Int = 8765,
    val wsPath: String = "/ws",
    val timeoutSeconds: Int = 8,
    val autoReconnect: Boolean = true,
    val useWss: Boolean = false,
    val username: String = "admin",
    val homeName: String = "منزل اصلی",
    val isDarkTheme: Boolean = true,
    val connectionMode: ConnectionMode = ConnectionMode.MOCK_PROTOTYPE
) {
    fun buildWebSocketUrl(): String {
        val scheme = if (useWss) "wss" else "ws"
        val cleanHost = host.trim().removePrefix("ws://").removePrefix("wss://").trimEnd('/')
        val cleanPath = if (wsPath.startsWith("/")) wsPath.trim() else "/${wsPath.trim()}"
        return "$scheme://$cleanHost:$port$cleanPath"
    }
}

enum class DeviceType {
    LIGHT,
    SMART_PLUG
}

enum class DeviceIconKey {
    CEILING_LIGHT,
    LAMP,
    SPOTLIGHT,
    LED_STRIP,
    OUTDOOR_LIGHT,
    SMART_PLUG,
    APPLIANCE,
    HEATER,
    TV_MEDIA,
    CHARGER
}

data class RelayDevice(
    val id: String,
    val channel: Int, // 1..16 on the 16-channel relay controller
    val name: String,
    val type: DeviceType,
    val roomId: String,
    val iconKey: DeviceIconKey,
    val isOn: Boolean,
    val isOnline: Boolean = true,
    val isPendingAck: Boolean = false,
    val lastUpdatedUtc: String,
    val powerWatts: Double? = null,      // null -> در دسترس نیست
    val energyKwhToday: Double? = null,  // null -> در دسترس نیست
    val lastError: String? = null
)

data class Room(
    val id: String,
    val name: String,
    val iconKey: String,
    val accentHex: Long,
    val temperatureC: Double? = null,    // null -> در دسترس نیست
    val humidityPercent: Int? = null
)

enum class SecurityState {
    SECURE,
    ARMED,
    DISARMED,
    INTRUSION_DETECTED,
    SENSOR_OFFLINE
}

enum class SensorType {
    MAGNETIC_DOOR,
    MAGNETIC_WINDOW,
    PIR_MOTION,
    TEMPERATURE
}

data class SecuritySensor(
    val id: String,
    val name: String,
    val type: SensorType,
    val zoneId: String,
    val zoneName: String,
    val gpioPin: String,
    val isTriggered: Boolean,
    val isOnline: Boolean,
    val lastUpdatedUtc: String,
    val valueText: String? = null
)

data class SecurityZone(
    val id: String,
    val name: String,
    val isEnabled: Boolean,
    val sensorCount: Int,
    val triggeredCount: Int,
    val offlineCount: Int,
    val requireAuthToBypass: Boolean = true
)

data class SecurityEvent(
    val id: String,
    val eventType: String,
    val zoneName: String,
    val description: String,
    val timestampUtc: String,
    val severity: NotificationSeverity,
    val acknowledged: Boolean = false,
    val acknowledgedBy: String? = null
)

enum class PowerState {
    MAIN_POWER_AVAILABLE,
    POWER_FAILURE_DETECTED,
    POWER_RESTORED,
    POWER_SENSOR_OFFLINE
}

data class PowerStatus(
    val state: PowerState,
    val isMainsAvailable: Boolean,
    val activeOutageSeconds: Long? = null,
    val totalFailuresCount: Int,
    val lastFailureUtc: String?,
    val lastRestorationUtc: String?,
    val signalModule: String = "ماژول اپتوکوپلر ایزوله تشخیص برق شهر (GPIO 3.3V)",
    val lastUpdatedUtc: String
)

data class PowerEvent(
    val id: String,
    val eventType: String,
    val durationText: String?,
    val description: String,
    val timestampUtc: String,
    val severity: NotificationSeverity
)

enum class BatteryState {
    CHARGING,
    DISCHARGING,
    FULL,
    LOW_BATTERY,
    CRITICAL_BATTERY,
    BATTERY_SENSOR_OFFLINE
}

data class BatteryStatus(
    val state: BatteryState,
    val percentage: Int?,
    val voltage: Double?,
    val currentAmps: Double?,
    val healthPercent: Int?,
    val estimatedMinutes: Int?,
    val isCharging: Boolean?,
    val lastUpdatedUtc: String,
    val sensorModule: String = "سنسور I2C مدل INA219 (0x40) / ماژول UPS"
)

data class BatteryHistoryPoint(
    val timestampUtc: String,
    val label: String,
    val percentage: Int,
    val voltage: Double
)

enum class HardwareHealth {
    HEALTHY,
    WARNING,
    ERROR,
    OFFLINE
}

data class HardwareModule(
    val id: String,
    val name: String,
    val model: String,
    val busInterface: String,
    val health: HardwareHealth,
    val pinMapping: String,
    val details: String,
    val safetyNote: String,
    val lastCheckUtc: String
)

data class SceneAction(
    val channel: Int,
    val deviceName: String,
    val targetOn: Boolean
)

data class SmartScene(
    val id: String,
    val name: String,
    val subtitle: String,
    val iconKey: String,
    val isDefault: Boolean,
    val actions: List<SceneAction>,
    val securityTarget: String? = null,
    val requiresAuth: Boolean = false
)

data class AutomationRule(
    val id: String,
    val name: String,
    val triggerSummary: String,
    val actionSummary: String,
    val scheduleText: String,
    val isEnabled: Boolean,
    val isSecurityRelated: Boolean,
    val requiresExplicitAuth: Boolean,
    val lastRunUtc: String?
)

data class AutomationLog(
    val id: String,
    val ruleOrSceneName: String,
    val source: String,
    val outcome: String,
    val timestampUtc: String
)

enum class NotificationSeverity {
    NORMAL,
    INFO,
    WARNING,
    CRITICAL
}

enum class NotificationCategory {
    SECURITY,
    INTRUSION,
    POWER,
    BATTERY,
    HARDWARE,
    CONNECTION,
    DEVICE
}

data class AppNotification(
    val id: String,
    val title: String,
    val description: String,
    val timestampUtc: String,
    val severity: NotificationSeverity,
    val category: NotificationCategory,
    val isRead: Boolean,
    val relatedTarget: String
)

data class SystemSnapshot(
    val serverVersion: String,
    val controllerModel: String,
    val uptimeText: String,
    val cpuTempC: Double?,
    val lastSyncUtc: String,
    val isMockData: Boolean,
    val rooms: List<Room>,
    val devices: List<RelayDevice>,
    val securityState: SecurityState,
    val activeIntrusionZone: String?,
    val securityZones: List<SecurityZone>,
    val securitySensors: List<SecuritySensor>,
    val securityEvents: List<SecurityEvent>,
    val powerStatus: PowerStatus,
    val powerEvents: List<PowerEvent>,
    val batteryStatus: BatteryStatus,
    val batteryHistory: List<BatteryHistoryPoint>,
    val hardwareModules: List<HardwareModule>,
    val scenes: List<SmartScene>,
    val automationRules: List<AutomationRule>,
    val automationLogs: List<AutomationLog>,
    val notifications: List<AppNotification>
)
