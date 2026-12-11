package com.example.inputmapper.mapping.runtime

import org.junit.Assert.assertEquals
import org.junit.Test

class LookZoneMathTest {
    @Test fun deadZoneSuppressesSmallMovement() {
        assertEquals(LookDelta(0f, 0f), LookZoneMath.scale(0.02f, -0.03f, deadZone = 0.05f))
    }

    @Test fun sensitivityScalesMovementAndClamps() {
        assertEquals(LookDelta(0.5f, -1f), LookZoneMath.scale(0.25f, -2f, 2f, 1f))
    }
}
