package com.example.inputmapper.mapping.runtime

import com.example.inputmapper.mapping.zones.MappingZone
import com.example.inputmapper.mapping.zones.NormRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LookZoneMathTest {
    @Test fun deadZoneSuppressesSmallMovement() {
        assertEquals(LookDelta(0f, 0f), LookZoneMath.scale(0.02f, -0.03f, deadZone = 0.05f))
    }

    @Test fun sensitivityScalesMovementAndClamps() {
        assertEquals(LookDelta(0.5f, -1f), LookZoneMath.scale(0.25f, -2f, 2f, 1f))
    }

    @Test fun convertsRelativeMovementIntoBoundedZoneSwipe() {
        val zone = MappingZone(rect = NormRect(0.5f, 0.25f, 0.4f, 0.5f))
        val swipe = LookZoneMath.toSwipe(12f, -8f, zone, 1000, 800)
        assertEquals(LookSwipe(700, 400, 712, 392), swipe)
    }

    @Test fun clampsLargeMovementToZoneBounds() {
        val zone = MappingZone(rect = NormRect(0.5f, 0.25f, 0.2f, 0.2f))
        val swipe = LookZoneMath.toSwipe(5000f, -5000f, zone, 1000, 1000)
        assertEquals(LookSwipe(600, 350, 670, 280), swipe)
    }

    @Test fun rejectsInvalidScreenAndZeroMovement() {
        val zone = MappingZone()
        assertNull(LookZoneMath.toSwipe(1f, 1f, zone, 0, 100))
        assertNull(LookZoneMath.toSwipe(0f, 0f, zone, 100, 100))
    }
}
