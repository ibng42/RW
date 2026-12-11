package com.example.inputmapper.input.keyboard

import android.view.KeyEvent

/**
 * Helpers for key mapping UI and conflict detection (used more in Stage 3).
 */
object KeyCodes {

    fun displayName(keyCode: Int): String {
        return KeyEvent.keyCodeToString(keyCode)
            .removePrefix("KEYCODE_")
            .replace('_', ' ')
    }

    fun isModifier(keyCode: Int): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT,
        KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT,
        KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT,
        KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_META_RIGHT,
        KeyEvent.KEYCODE_CAPS_LOCK, KeyEvent.KEYCODE_NUM_LOCK,
        KeyEvent.KEYCODE_FUNCTION -> true
        else -> false
    }

    fun metaLabel(metaState: Int): String {
        val parts = mutableListOf<String>()
        if (metaState and KeyEvent.META_CTRL_ON != 0) parts += "Ctrl"
        if (metaState and KeyEvent.META_ALT_ON != 0) parts += "Alt"
        if (metaState and KeyEvent.META_SHIFT_ON != 0) parts += "Shift"
        if (metaState and KeyEvent.META_META_ON != 0) parts += "Meta"
        return parts.joinToString("+")
    }
}
