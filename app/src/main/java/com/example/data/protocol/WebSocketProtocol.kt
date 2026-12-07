package com.example.data.protocol

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Shared JSON WebSocket protocol codec.
 * All protocol keys, message types, device identifiers, and backend values remain strictly in English.
 */
object WebSocketProtocol {
    const val PROTOCOL_VERSION = "2.0"

    const val TYPE_AUTHENTICATION = "authentication"
    const val TYPE_COMMAND = "command"
    const val TYPE_RESPONSE = "response"
    const val TYPE_EVENT = "event"
    const val TYPE_STATUS_REQUEST = "status_request"
    const val TYPE_STATUS_UPDATE = "status_update"
    const val TYPE_HEARTBEAT = "heartbeat"
    const val TYPE_ERROR = "error"

    private val commandCounter = AtomicInteger(0)

    fun nextCommandId(): String {
        val id = commandCounter.incrementAndGet()
        return String.format(Locale.US, "CMD_%04d", id)
    }

    fun buildAuthMessage(
        commandId: String,
        username: String,
        password: String,
        clientId: String = "android-ws-client"
    ): String {
        return JSONObject().apply {
            put("type", TYPE_AUTHENTICATION)
            put("id", commandId)
            put("username", username)
            put("password", password)
            put("client", clientId)
            put("protocol_version", PROTOCOL_VERSION)
        }.toString()
    }

    fun buildRelayCommand(commandId: String, channel: Int, action: String): String {
        return JSONObject().apply {
            put("type", TYPE_COMMAND)
            put("id", commandId)
            put("device", "relay")
            put("channel", channel)
            put("action", action.uppercase(Locale.US))
        }.toString()
    }

    fun buildBulkRelayCommand(commandId: String, channels: List<Int>, action: String): String {
        return JSONObject().apply {
            put("type", TYPE_COMMAND)
            put("id", commandId)
            put("device", "relay_bulk")
            put("channels", JSONArray(channels))
            put("action", action.uppercase(Locale.US))
        }.toString()
    }

    fun buildSecurityCommand(commandId: String, action: String, zone: String? = null): String {
        return JSONObject().apply {
            put("type", TYPE_COMMAND)
            put("id", commandId)
            put("device", "security")
            put("action", action.uppercase(Locale.US))
            if (zone != null) put("zone", zone)
        }.toString()
    }

    fun buildSceneCommand(commandId: String, sceneId: String): String {
        return JSONObject().apply {
            put("type", TYPE_COMMAND)
            put("id", commandId)
            put("device", "scene")
            put("scene_id", sceneId)
            put("action", "EXECUTE")
        }.toString()
    }

    fun buildStatusRequest(commandId: String): String {
        return JSONObject().apply {
            put("type", TYPE_STATUS_REQUEST)
            put("id", commandId)
        }.toString()
    }

    fun buildHeartbeat(timestampUtc: String): String {
        return JSONObject().apply {
            put("type", TYPE_HEARTBEAT)
            put("timestamp", timestampUtc)
        }.toString()
    }

    fun parseMessage(rawText: String): JSONObject? {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty() || trimmed.length > 262_144) return null
        return try {
            val obj = JSONObject(trimmed)
            val type = obj.optString("type", "")
            if (type.isBlank()) null else obj
        } catch (_: Exception) {
            null
        }
    }
}
