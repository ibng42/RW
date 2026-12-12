package com.example.inputmapper.root

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RootInputInjectorTest {
    private class FakeProcess(private val resultCode: Int = 0) : Process() {
        override fun getOutputStream() = java.io.ByteArrayOutputStream()
        override fun getInputStream() = java.io.ByteArrayInputStream(ByteArray(0))
        override fun getErrorStream() = java.io.ByteArrayInputStream(ByteArray(0))
        override fun waitFor(): Int = resultCode
        override fun exitValue(): Int = resultCode
        override fun destroy() = Unit
        override fun isAlive(): Boolean = false
    }

    @Test fun keyEventBuildsOnlyValidatedKeyCommand() {
        var command = ""
        val injector = RootInputInjector(processFactory = { command = it; FakeProcess() })
        injector.keyEvent(66)
        assertEquals("input keyevent 66", command)
    }

    @Test fun motionEventBuildsValidatedTouchCommand() {
        var command = ""
        val injector = RootInputInjector(processFactory = { command = it; FakeProcess() })
        injector.motionEvent(RootInputInjector.TouchAction.DOWN, 12, 34, 100, 200)
        assertEquals("input motionevent DOWN 12 34", command)
    }

    @Test fun motionEventRejectsCoordinatesOutsideDisplay() {
        val injector = RootInputInjector(processFactory = { FakeProcess() })
        assertThrows(IllegalArgumentException::class.java) {
            injector.motionEvent(RootInputInjector.TouchAction.MOVE, 100, 0, 100, 200)
        }
    }

    @Test fun tapRejectsCoordinatesOutsideDisplay() {
        val injector = RootInputInjector(processFactory = { FakeProcess() })
        assertThrows(IllegalArgumentException::class.java) { injector.tap(100, 0, 100, 200) }
    }

    @Test fun swipeRejectsExcessiveDuration() {
        val injector = RootInputInjector(processFactory = { FakeProcess() })
        assertThrows(IllegalArgumentException::class.java) {
            injector.swipe(0, 0, 10, 10, 100, 100, 10_001)
        }
    }

    @Test fun rejectsOutOfRangeKeyCode() {
        val injector = RootInputInjector(processFactory = { FakeProcess() })
        assertThrows(IllegalArgumentException::class.java) { injector.keyEvent(999) }
    }
}
