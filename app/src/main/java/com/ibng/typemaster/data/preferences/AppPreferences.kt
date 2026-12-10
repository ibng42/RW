package com.ibng.typemaster.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.typeMasterStore by preferencesDataStore(name = "typemaster_preferences")

data class AppSettings(
    val theme: String = "system",
    val fontScale: Float = 1f,
    val typingWidth: Int = 100,
    val dailyGoal: Int = 3,
    val showTimer: Boolean = true,
    val showKeyboard: Boolean = true,
    val keyboardSound: Boolean = false
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val fontScale = floatPreferencesKey("font_scale")
        val typingWidth = intPreferencesKey("typing_width")
        val dailyGoal = intPreferencesKey("daily_goal")
        val showTimer = booleanPreferencesKey("show_timer")
        val showKeyboard = booleanPreferencesKey("show_keyboard")
        val keyboardSound = booleanPreferencesKey("keyboard_sound")
    }

    val settings: Flow<AppSettings> = context.typeMasterStore.data.map { p ->
        AppSettings(
            theme = p[Keys.theme] ?: "system", fontScale = p[Keys.fontScale] ?: 1f,
            typingWidth = p[Keys.typingWidth] ?: 100, dailyGoal = p[Keys.dailyGoal] ?: 3,
            showTimer = p[Keys.showTimer] ?: true, showKeyboard = p[Keys.showKeyboard] ?: true,
            keyboardSound = p[Keys.keyboardSound] ?: false
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.typeMasterStore.edit { p ->
            val old = AppSettings(
                p[Keys.theme] ?: "system", p[Keys.fontScale] ?: 1f, p[Keys.typingWidth] ?: 100,
                p[Keys.dailyGoal] ?: 3, p[Keys.showTimer] ?: true, p[Keys.showKeyboard] ?: true,
                p[Keys.keyboardSound] ?: false
            )
            val n = transform(old)
            p[Keys.theme] = n.theme
            p[Keys.fontScale] = n.fontScale.coerceIn(0.8f, 1.5f)
            p[Keys.typingWidth] = n.typingWidth.coerceIn(60, 100)
            p[Keys.dailyGoal] = n.dailyGoal.coerceIn(1, 20)
            p[Keys.showTimer] = n.showTimer
            p[Keys.showKeyboard] = n.showKeyboard
            p[Keys.keyboardSound] = n.keyboardSound
        }
    }

    suspend fun reset() { context.typeMasterStore.edit { it.clear() } }
}
