package com.example.inputmapper.mapping.runtime

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.floor
import kotlin.math.sin

enum class StickDirection { CENTER, N, NE, E, SE, S, SW, W, NW }

data class StickVector(val x: Float, val y: Float, val magnitude: Float, val direction: StickDirection)

object AnalogStickMath {
    /** Input is displacement from the stick center, normalized by stick radius. */
    fun calculate(dx: Float, dy: Float, deadZone: Float = 0.12f): StickVector {
        if (!dx.isFinite() || !dy.isFinite()) return centered()
        val radius = hypot(dx, dy)
        val dead = deadZone.coerceIn(0f, 0.95f)
        if (radius <= dead || radius == 0f) return centered()
        val magnitude = ((radius - dead) / (1f - dead)).coerceIn(0f, 1f)
        val nx = (dx / radius) * magnitude
        val ny = (dy / radius) * magnitude
        val angle = Math.toDegrees(atan2(-ny.toDouble(), nx.toDouble()))
        val sector = floor((angle + 22.5 + 360.0) % 360.0 / 45.0).toInt() % 8
        val direction = when (sector) {
            0 -> StickDirection.E
            1 -> StickDirection.NE
            2 -> StickDirection.N
            3 -> StickDirection.NW
            4 -> StickDirection.W
            5 -> StickDirection.SW
            6 -> StickDirection.S
            else -> StickDirection.SE
        }
        return StickVector(nx, ny, magnitude, direction)
    }

    fun centered() = StickVector(0f, 0f, 0f, StickDirection.CENTER)
}
