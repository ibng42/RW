package com.example.inputmapper.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val MOUSE_SENSITIVITY_X = floatPreferencesKey("mouse_sensitivity_x")
        val MOUSE_SENSITIVITY_Y = floatPreferencesKey("mouse_sensitivity_y")
        val CURSOR_SIZE = floatPreferencesKey("cursor_size")
        val CURSOR_OPACITY = floatPreferencesKey("cursor_opacity")
        val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
        val SHOW_CURSOR = booleanPreferencesKey("show_cursor")
        val SERVICE_AUTO_START = booleanPreferencesKey("service_auto_start")
        val LAST_ACTIVE_PACKAGE = stringPreferencesKey("last_active_package")
        val THEME_MODE = stringPreferencesKey("theme_mode") // system | light | dark
    }

    val mouseSensitivityX: Flow<Float> = context.dataStore.data.map {
        it[Keys.MOUSE_SENSITIVITY_X] ?: 1.0f
    }

    val mouseSensitivityY: Flow<Float> = context.dataStore.data.map {
        it[Keys.MOUSE_SENSITIVITY_Y] ?: 1.0f
    }

    val showCursor: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.SHOW_CURSOR] ?: true
    }

    val serviceAutoStart: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.SERVICE_AUTO_START] ?: false
    }

    val lastActivePackage: Flow<String?> = context.dataStore.data.map {
        it[Keys.LAST_ACTIVE_PACKAGE]
    }

    suspend fun setMouseSensitivity(x: Float, y: Float) {
        context.dataStore.edit {
            it[Keys.MOUSE_SENSITIVITY_X] = x
            it[Keys.MOUSE_SENSITIVITY_Y] = y
        }
    }

    suspend fun setShowCursor(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_CURSOR] = show }
    }

    suspend fun setServiceAutoStart(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SERVICE_AUTO_START] = enabled }
    }

    suspend fun setLastActivePackage(packageName: String?) {
        context.dataStore.edit {
            if (packageName == null) it.remove(Keys.LAST_ACTIVE_PACKAGE)
            else it[Keys.LAST_ACTIVE_PACKAGE] = packageName
        }
    }
}
