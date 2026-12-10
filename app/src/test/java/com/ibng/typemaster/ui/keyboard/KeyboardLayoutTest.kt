package com.ibng.typemaster.ui.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeyboardLayoutTest {
    @Test
    fun lowercaseNeedsNoShift() {
        val hit = KeyboardLayout.locate("f")!!
        assertEquals("f", hit.keyId)
        assertEquals(null, hit.shiftId)
    }

    @Test
    fun uppercaseUsesOppositeHandShift() {
        // 'A' is typed by the left pinky -> right Shift.
        assertEquals("shiftR", KeyboardLayout.locate("A")!!.shiftId)
        // 'L' is typed by the right ring finger -> left Shift.
        assertEquals("shiftL", KeyboardLayout.locate("L")!!.shiftId)
    }

    @Test
    fun symbolsMapToTheirNumberRowKeys() {
        val hit = KeyboardLayout.locate("!")!!
        assertEquals("1", hit.keyId)
        assertEquals("shiftR", hit.shiftId)
        assertEquals("space", KeyboardLayout.locate(" ")!!.keyId)
    }

    @Test
    fun bengaliAndUnknownUnitsHaveNoKey() {
        assertNull(KeyboardLayout.locate("\u0995"))
        assertNull(KeyboardLayout.locate("ab"))
    }

    @Test
    fun rowsAreTheSameWidth() {
        KeyboardLayout.rows.forEach { row ->
            assertEquals(15.0, row.sumOf { it.weight.toDouble() }, 0.001)
        }
    }
}
