package com.example.data.transport

import com.example.data.model.BatteryState
import com.example.data.model.ConnectionState
import com.example.data.model.HardwareHealth
import com.example.data.model.PowerState
import com.example.data.model.SecurityState
import com.example.data.model.ServerConfig
import com.example.data.model.SystemSnapshot
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

data class CommandResult(
    val commandId: String,
    val success: Boolean,
    val message: String,
    val confirmedStateOn: Boolean? = null,
    val channel: Int? = null,
    val latencyMs: Long = 0L
)

data class AuthResult(
    val success: Boolean,
    val username: String = "",
    val displayName: String = "",
    val role: UserRole = UserRole.STANDARD,
    val message: String = "",
    val expiresUtc: String? = null
)

data class ConnectionTestResult(
    val reachable: Boolean,
    val latencyMs: Long,
    val message: String,
    val wssUsed: Boolean
)

sealed interface ServerPushEvent {
    data class RelayStateChanged(
        val channel: Int,
        val isOn: Boolean,
        val timestampUtc: String,
        val powerWatts: Double? = null
    ) : ServerPushEvent

    data class SensorStateChanged(
        val sensorId: String,
        val sensorName: String,
        val sensorCategory: String, // MOTION | DOOR | WINDOW
        val zoneId: String,
        val triggered: Boolean,
        val timestampUtc: String
    ) : ServerPushEvent

    data class IntrusionDetected(
        val zone: String,
        val sensorName: String,
        val timestampUtc: String
    ) : ServerPushEvent

    data class SecurityStateChanged(
        val state: SecurityState,
        val description: String,
        val timestampUtc: String
    ) : ServerPushEvent

    data class PowerEventPushed(
        val state: PowerState,
        val status: String,
        val timestampUtc: String
    ) : ServerPushEvent

    data class BatteryStatusChanged(
        val state: BatteryState,
        val percentage: Int?,
        val voltage: Double?,
        val currentAmps: Double?,
        val charging: Boolean?,
        val timestampUtc: String
    ) : ServerPushEvent

    data class ClimateUpdated(
        val roomId: String,
        val temperatureC: Double?,
        val humidityPercent: Int?,
        val timestampUtc: String
    ) : ServerPushEvent

    data class SensorOffline(
        val sensorId: String,
        val sensorName: String,
        val zoneName: String,
        val timestampUtc: String
    ) : ServerPushEvent

    data class HardwareStatusChanged(
        val moduleId: String,
        val moduleName: String,
        val health: HardwareHealth,
        val detail: String,
        val timestampUtc: String
    ) : ServerPushEvent

    data class ServerStatusChanged(
        val uptimeText: String?,
        val cpuTempC: Double?,
        val message: String?,
        val timestampUtc: String
    ) : ServerPushEvent

    data class FullSnapshot(val snapshot: SystemSnapshot) : ServerPushEvent

    data class Reconnected(val timestampUtc: String) : ServerPushEvent

    data class ServerError(val code: String, val message: String) : ServerPushEvent
}

interface SmartHomeTransport {
    val connectionState: StateFlow<ConnectionState>
    val events: SharedFlow<ServerPushEvent>
    val isMock: Boolean

    suspend fun connect(config: ServerConfig, password: String): AuthResult
    suspend fun disconnect()
    suspend fun requestFullStatus(): SystemSnapshot?
    suspend fun setRelayChannel(channel: Int, turnOn: Boolean): CommandResult
    suspend fun setBulkRelays(channels: List<Int>, turnOn: Boolean): CommandResult
    suspend fun setSecurityArmed(arm: Boolean): CommandResult
    suspend fun acknowledgeAlarm(actorUsername: String): CommandResult
    suspend fun executeScene(sceneId: String, actions: List<Pair<Int, Boolean>>, securityTarget: String?): CommandResult
    suspend fun testConnection(config: ServerConfig): ConnectionTestResult
}
