package com.example.inputmapper.mapping.runtime

import kotlin.math.abs

/** Converts relative mouse movement into normalized look-zone movement. */
data class LookDelta(val x: Float, val y: Float)

object LookZoneMath {
    fun scale(
        deltaX: Float,
        deltaY: Float,
        sensitivityX: Float = 1f,
        sensitivityY: Float = 1f,
        deadZone: Float = 0f
    ): LookDelta {
        val sx = sensitivityX.coerceIn(0.05f, 10f)
        val sy = sensitivityY.coerceIn(0.05f, 10f)
        val dz = deadZone.coerceIn(0f, 0.95f)
        fun apply(value: Float, sensitivity: Float): Float {
            if (!value.isFinite() || abs(value) <= dz) return 0f
            val adjusted = if (value > 0f) value - dz else value + dz
            return (adjusted * sensitivity).coerceIn(-1f, 1f)
        }
        return LookDelta(apply(deltaX, sx), apply(deltaY, sy))
    }
}
