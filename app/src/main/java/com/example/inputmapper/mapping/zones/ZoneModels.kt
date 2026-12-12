package com.example.inputmapper.mapping.zones

import java.util.UUID

enum class ZoneType {
    KEY,
    LOOK,
    ANALOG,
    FREE_LOOK,
    MACRO,
    PASSTHROUGH,
    SCROLL
}

enum class KeyActionMode {
    TAP,
    HOLD,
    TOGGLE,
    DOUBLE_TAP,
    LONG_PRESS,
    REPEAT
}

/**
 * Normalized rect 0..1 relative to screen (or preview area).
 */
data class NormRect(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float
) {
    fun centerX() = x + w / 2f
    fun centerY() = y + h / 2f
    fun contains(nx: Float, ny: Float) = nx in x..(x + w) && ny in y..(y + h)
}

/**
 * One mapping zone on the editor canvas / runtime overlay.
 */
data class MappingZone(
    val id: String = UUID.randomUUID().toString(),
    val type: ZoneType = ZoneType.KEY,
    val name: String = "Zone",
    val rect: NormRect = NormRect(0.4f, 0.4f, 0.12f, 0.12f),
    val enabled: Boolean = true,
    /** Android KeyEvent key codes bound to this zone */
    val keyCodes: List<Int> = emptyList(),
    /** MotionEvent.BUTTON_* values assigned to this zone. */
    val mouseButtons: List<Int> = emptyList(),
    /** Android KeyEvent META_* flags required in addition to one of keyCodes. */
    val requiredMetaState: Int = 0,
    val actionMode: KeyActionMode = KeyActionMode.HOLD,
    /** Look / mouse sensitivity multipliers */
    val sensitivityX: Float = 1f,
    val sensitivityY: Float = 1f,
    val deadZone: Float = 0.05f,
    /** Analog stick radius in normalized units */
    val analogRadius: Float = 0.1f,
    val macroId: String? = null,
    val notes: String = ""
)

/**
 * Versioned keymap document stored as JSON in Room.
 */
data class KeymapDocument(
    val version: Int = 1,
    val name: String = "Untitled",
    val packageName: String? = null,
    val zones: List<MappingZone> = emptyList(),
    val mouseSensitivityX: Float = 1f,
    val mouseSensitivityY: Float = 1f,
    val lookZoneId: String? = null,
    val cursorVisible: Boolean = true
)
