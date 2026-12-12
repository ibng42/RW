package com.example.inputmapper.input

import android.view.InputDevice

/** Allows pointer and game-controller motion events through the accessibility bridge. */
object GlobalMouseMotionFilter {
    fun shouldForward(source: Int): Boolean {
        val mouse = source and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE
        val relativeMouse = source and InputDevice.SOURCE_MOUSE_RELATIVE == InputDevice.SOURCE_MOUSE_RELATIVE
        val joystick = source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        val gamepad = source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD
        return mouse || relativeMouse || joystick || gamepad
    }
}
