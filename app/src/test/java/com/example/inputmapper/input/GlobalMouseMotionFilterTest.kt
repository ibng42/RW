package com.example.inputmapper.input

import android.view.InputDevice
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalMouseMotionFilterTest {
    @Test fun acceptsMouseSource() {
        assertTrue(GlobalMouseMotionFilter.shouldForward(InputDevice.SOURCE_MOUSE))
    }

    @Test fun acceptsRelativeMouseSource() {
        assertTrue(GlobalMouseMotionFilter.shouldForward(InputDevice.SOURCE_MOUSE_RELATIVE))
    }

    @Test fun acceptsJoystickSource() {
        assertTrue(GlobalMouseMotionFilter.shouldForward(InputDevice.SOURCE_JOYSTICK))
    }

    @Test fun acceptsGamepadSource() {
        assertTrue(GlobalMouseMotionFilter.shouldForward(InputDevice.SOURCE_GAMEPAD))
    }

    @Test fun rejectsTouchscreenSource() {
        assertFalse(GlobalMouseMotionFilter.shouldForward(InputDevice.SOURCE_TOUCHSCREEN))
    }

    @Test fun rejectsUnknownSource() {
        assertFalse(GlobalMouseMotionFilter.shouldForward(0))
    }
}
