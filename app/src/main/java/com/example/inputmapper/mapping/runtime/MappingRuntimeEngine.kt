package com.example.inputmapper.mapping.runtime

import com.example.inputmapper.domain.model.MappedInputEvent
import com.example.inputmapper.mapping.zones.KeyActionMode
import com.example.inputmapper.mapping.zones.KeymapDocument
import com.example.inputmapper.mapping.zones.MappingZone
import com.example.inputmapper.mapping.zones.ZoneType

/** Converts normalized hardware events into safe, screen-bounded touch actions. */
class MappingRuntimeEngine {
    sealed interface Action {
        data class Tap(val x: Int, val y: Int) : Action
    }

    private val pressedKeys = mutableSetOf<Int>()

    fun process(event: MappedInputEvent, document: KeymapDocument, width: Int, height: Int): List<Action> {
        if (width <= 0 || height <= 0) return emptyList()
        val key = event as? MappedInputEvent.Key ?: return emptyList()
        if (key.down) {
            // Ignore OS key-repeat events while a physical key remains held.
            if (!pressedKeys.add(key.keyCode)) return emptyList()
            val zone = document.zones.firstOrNull { candidate ->
                candidate.enabled && candidate.type == ZoneType.KEY && key.keyCode in candidate.keyCodes
            } ?: return emptyList()
            val x = (zone.rect.centerX() * width).toInt().coerceIn(0, width - 1)
            val y = (zone.rect.centerY() * height).toInt().coerceIn(0, height - 1)
            return when (zone.actionMode) {
                KeyActionMode.TAP -> listOf(Action.Tap(x, y))
                KeyActionMode.DOUBLE_TAP -> listOf(Action.Tap(x, y), Action.Tap(x, y))
                // HOLD/TOGGLE/LONG_PRESS/REPEAT require persistent touch-down/up support;
                // they are deliberately not approximated as taps.
                else -> emptyList()
            }
        }
        pressedKeys.remove(key.keyCode)
        return emptyList()
    }

    fun reset() = pressedKeys.clear()
}
