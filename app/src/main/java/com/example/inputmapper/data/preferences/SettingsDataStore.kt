package com.example.inputmapper.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.stage1DataStore: DataStore<Preferences> by preferencesDataStore(
    name = "stage1_settings"
)

data class AppSettings(
    val autoStartService: Boolean = false,
    val overlayEnabled: Boolean = false,
    val sensitivity: Float = 1.0f
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val AUTO_START = booleanPreferencesKey("auto_start_service")
        val OVERLAY = booleanPreferencesKey("overlay_enabled")
        val SENSITIVITY = floatPreferencesKey("sensitivity")
    }

    val settingsFlow: Flow<AppSettings> = context.stage1DataStore.data.map { prefs ->
        AppSettings(
            autoStartService = prefs[Keys.AUTO_START] ?: false,
            overlayEnabled = prefs[Keys.OVERLAY] ?: false,
            sensitivity = (prefs[Keys.SENSITIVITY] ?: 1.0f).coerceIn(0.2f, 3.0f)
        )
    }

    suspend fun setAutoStartService(value: Boolean) {
        context.stage1DataStore.edit { it[Keys.AUTO_START] = value }
    }

    suspend fun setOverlayEnabled(value: Boolean) {
        context.stage1DataStore.edit { it[Keys.OVERLAY] = value }
    }

    suspend fun setSensitivity(value: Float) {
        context.stage1DataStore.edit { it[Keys.SENSITIVITY] = value.coerceIn(0.2f, 3.0f) }
    }
}
