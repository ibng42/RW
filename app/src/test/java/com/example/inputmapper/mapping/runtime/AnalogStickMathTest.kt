package com.example.inputmapper.mapping.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalogStickMathTest {
    @Test fun deadZoneReturnsCenter() {
        assertEquals(StickDirection.CENTER, AnalogStickMath.calculate(0.03f, 0.02f).direction)
    }

    @Test fun rightMovementIsNormalized() {
        val result = AnalogStickMath.calculate(0.8f, 0f)
        assertEquals(StickDirection.E, result.direction)
        assertTrue("Expected dead-zone-remapped magnitude near 0.773, was ${result.x}", result.x in 0.77f..0.78f)
        assertEquals(0f, result.y, 0.0001f)
    }

    @Test fun diagonalMovementIsCapped() {
        val result = AnalogStickMath.calculate(2f, -2f)
        assertEquals(StickDirection.NE, result.direction)
        assertTrue(result.magnitude <= 1f)
        assertTrue(result.x > 0f)
        assertTrue(result.y < 0f)
    }
}
