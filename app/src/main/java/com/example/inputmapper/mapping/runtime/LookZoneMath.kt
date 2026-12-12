package com.example.inputmapper.mapping.runtime

import com.example.inputmapper.mapping.zones.MappingZone
import kotlin.math.abs
import kotlin.math.roundToInt

/** Normalized look movement after sensitivity and dead-zone processing. */
data class LookDelta(val x: Float, val y: Float)

/** A bounded swipe generated from one relative mouse-motion sample. */
data class LookSwipe(val startX: Int, val startY: Int, val endX: Int, val endY: Int)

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

    /**
     * Converts relative device pixels into a short swipe contained by the look zone.
     * Document and zone sensitivity are multiplied; each axis is independently bounded.
     */
    fun toSwipe(
        deltaX: Float,
        deltaY: Float,
        zone: MappingZone,
        screenWidth: Int,
        screenHeight: Int,
        documentSensitivityX: Float = 1f,
        documentSensitivityY: Float = 1f,
        maxFraction: Float = 0.35f
    ): LookSwipe? {
        if (screenWidth <= 0 || screenHeight <= 0) return null
        if (!deltaX.isFinite() || !deltaY.isFinite() || (deltaX == 0f && deltaY == 0f)) return null

        val left = (zone.rect.x.coerceIn(0f, 1f) * screenWidth).roundToInt().coerceIn(0, screenWidth - 1)
        val top = (zone.rect.y.coerceIn(0f, 1f) * screenHeight).roundToInt().coerceIn(0, screenHeight - 1)
        val right = ((zone.rect.x + zone.rect.w).coerceIn(0f, 1f) * screenWidth)
            .roundToInt().coerceIn(left + 1, screenWidth)
        val bottom = ((zone.rect.y + zone.rect.h).coerceIn(0f, 1f) * screenHeight)
            .roundToInt().coerceIn(top + 1, screenHeight)
        val startX = ((left + right) / 2).coerceIn(0, screenWidth - 1)
        val startY = ((top + bottom) / 2).coerceIn(0, screenHeight - 1)

        val sx = (documentSensitivityX * zone.sensitivityX).coerceIn(0.05f, 10f)
        val sy = (documentSensitivityY * zone.sensitivityY).coerceIn(0.05f, 10f)
        val fraction = maxFraction.coerceIn(0.01f, 0.5f)
        val maxDx = ((right - left) * fraction).roundToInt().coerceAtLeast(1)
        val maxDy = ((bottom - top) * fraction).roundToInt().coerceAtLeast(1)
        val dx = (deltaX * sx).takeIf { it.isFinite() }?.roundToInt()?.coerceIn(-maxDx, maxDx) ?: 0
        val dy = (deltaY * sy).takeIf { it.isFinite() }?.roundToInt()?.coerceIn(-maxDy, maxDy) ?: 0
        if (dx == 0 && dy == 0) return null

        return LookSwipe(
            startX = startX,
            startY = startY,
            endX = (startX + dx).coerceIn(left, right - 1),
            endY = (startY + dy).coerceIn(top, bottom - 1)
        ).takeIf { it.startX != it.endX || it.startY != it.endY }
    }
}
