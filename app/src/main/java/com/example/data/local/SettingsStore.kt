package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ConnectionMode
import com.example.data.model.ServerConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "smart_home_pro_settings")

/**
 * Local DataStore preferences for non-secret WebSocket endpoint configuration and theme.
 * Passwords are NEVER written to plaintext storage.
 */
class SettingsStore(private val context: Context) {

    private object Keys {
        val HOST = stringPreferencesKey("server_host")
        val PORT = intPreferencesKey("ws_port")
        val WS_PATH = stringPreferencesKey("ws_path")
        val TIMEOUT_SEC = intPreferencesKey("timeout_seconds")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val USE_WSS = booleanPreferencesKey("use_wss")
        val USERNAME = stringPreferencesKey("username")
        val HOME_NAME = stringPreferencesKey("home_name")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val CONNECTION_MODE = stringPreferencesKey("connection_mode")
        val LAST_SYNC_UTC = stringPreferencesKey("last_sync_utc")
    }

    val serverConfig: Flow<ServerConfig> = context.settingsDataStore.data.map { prefs ->
        val rawMode = prefs[Keys.CONNECTION_MODE]
        val mode = when (rawMode) {
            "REAL_TCP", ConnectionMode.REAL_WEBSOCKET.name -> ConnectionMode.REAL_WEBSOCKET
            else -> ConnectionMode.MOCK_PROTOTYPE
        }

        val savedHome = prefs[Keys.HOME_NAME]
        val homeName = if (savedHome.isNullOrBlank() || savedHome == "Main Residence") "منزل اصلی" else savedHome

        ServerConfig(
            host = prefs[Keys.HOST] ?: "192.168.1.100",
            port = prefs[Keys.PORT] ?: 8765,
            wsPath = prefs[Keys.WS_PATH] ?: "/ws",
            timeoutSeconds = prefs[Keys.TIMEOUT_SEC] ?: 8,
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            useWss = prefs[Keys.USE_WSS] ?: false,
            username = prefs[Keys.USERNAME] ?: "admin",
            homeName = homeName,
            isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
            connectionMode = mode
        )
    }

    val lastSyncUtc: Flow<String?> = context.settingsDataStore.data.map { it[Keys.LAST_SYNC_UTC] }

    suspend fun saveConfig(config: ServerConfig) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.HOST] = config.host.trim().ifEmpty { "192.168.1.100" }
            prefs[Keys.PORT] = config.port.coerceIn(1, 65535)
            prefs[Keys.WS_PATH] = config.wsPath.trim().ifEmpty { "/ws" }
            prefs[Keys.TIMEOUT_SEC] = config.timeoutSeconds.coerceIn(2, 30)
            prefs[Keys.AUTO_RECONNECT] = config.autoReconnect
            prefs[Keys.USE_WSS] = config.useWss
            prefs[Keys.USERNAME] = config.username.trim().ifEmpty { "admin" }
            prefs[Keys.HOME_NAME] = config.homeName.trim().ifEmpty { "منزل اصلی" }
            prefs[Keys.DARK_THEME] = config.isDarkTheme
            prefs[Keys.CONNECTION_MODE] = config.connectionMode.name
        }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.settingsDataStore.edit { it[Keys.DARK_THEME] = isDark }
    }

    suspend fun setConnectionMode(mode: ConnectionMode) {
        context.settingsDataStore.edit { it[Keys.CONNECTION_MODE] = mode.name }
    }

    suspend fun saveLastSync(utc: String) {
        context.settingsDataStore.edit { it[Keys.LAST_SYNC_UTC] = utc }
    }
}
