package com.example.inputmapper.input

import android.view.InputDevice

/** Keeps the accessibility motion bridge limited to mouse-originated events. */
object GlobalMouseMotionFilter {
    fun shouldForward(source: Int): Boolean {
        val mouse = source and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE
        val relativeMouse = source and InputDevice.SOURCE_MOUSE_RELATIVE == InputDevice.SOURCE_MOUSE_RELATIVE
        return mouse || relativeMouse
    }
}
