package com.example.inputmapper.input

import android.view.KeyEvent
import android.view.MotionEvent
import com.example.inputmapper.domain.model.MappedInputEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Central bus for normalized keyboard / mouse events.
 * Activities/fragments can feed system events; the mapping engine (later stages)
 * and monitoring UI subscribe.
 *
 * Does NOT inject into other apps — only observes and republishes within this process.
 */
class InputEventHub {

    private val _events = MutableSharedFlow<MappedInputEvent>(
        extraBufferCapacity = 64,
        replay = 0
    )
    val events: SharedFlow<MappedInputEvent> = _events.asSharedFlow()

    private val _stats = MutableSharedFlow<InputStats>(extraBufferCapacity = 8, replay = 1)
    val stats: SharedFlow<InputStats> = _stats.asSharedFlow()

    @Volatile
    private var keyDownCount = 0L
    @Volatile
    private var mouseMoveCount = 0L
    @Volatile
    private var mouseClickCount = 0L
    @Volatile
    private var scrollCount = 0L

    fun onDeviceRemoved(deviceId: Int) {
        _events.tryEmit(MappedInputEvent.DeviceRemoved(deviceId, android.os.SystemClock.uptimeMillis()))
    }

    fun onKeyEvent(event: KeyEvent): Boolean {
        // Only care about external devices when possible
        val device = event.device
        if (device != null && device.isVirtual) {
            // Still accept if alphabetic — some keyboards report oddly
        }
        val mapped = MappedInputEvent.Key(
            keyCode = event.keyCode,
            scanCode = event.scanCode,
            down = event.action == KeyEvent.ACTION_DOWN, //|| event.action == KeyEvent.ACTION_MULTIPLE
            metaState = event.metaState,
            deviceId = event.deviceId,
            eventTime = event.eventTime
        )
        if (event.action == KeyEvent.ACTION_DOWN) keyDownCount++
        _events.tryEmit(mapped)
        emitStats()
        return false // never consume at this stage — UI can still handle
    }

    fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val sources = event.source
        val isMouse = sources and android.view.InputDevice.SOURCE_MOUSE == android.view.InputDevice.SOURCE_MOUSE ||
            sources and android.view.InputDevice.SOURCE_MOUSE_RELATIVE == android.view.InputDevice.SOURCE_MOUSE_RELATIVE
        val isJoystick = sources and android.view.InputDevice.SOURCE_JOYSTICK == android.view.InputDevice.SOURCE_JOYSTICK ||
            sources and android.view.InputDevice.SOURCE_GAMEPAD == android.view.InputDevice.SOURCE_GAMEPAD
        if (!isMouse && !isJoystick) return false

        if (isJoystick && event.actionMasked == MotionEvent.ACTION_MOVE) {
            val x = event.getAxisValue(MotionEvent.AXIS_X)
            val y = event.getAxisValue(MotionEvent.AXIS_Y)
            if (x.isFinite() && y.isFinite()) {
                _events.tryEmit(MappedInputEvent.StickMove(x, y, event.deviceId, event.eventTime))
            }
            return true
        }
        if (!isMouse) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_SCROLL -> {
                val v = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                val h = event.getAxisValue(MotionEvent.AXIS_HSCROLL)
                if (v != 0f || h != 0f) {
                    scrollCount++
                    _events.tryEmit(
                        MappedInputEvent.MouseScroll(
                            vScroll = v,
                            hScroll = h,
                            deviceId = event.deviceId,
                            eventTime = event.eventTime
                        )
                    )
                    emitStats()
                }
            }
            MotionEvent.ACTION_BUTTON_PRESS, MotionEvent.ACTION_BUTTON_RELEASE -> {
                val down = event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS
                val button = event.actionButton
                mouseClickCount++
                _events.tryEmit(
                    MappedInputEvent.MouseButton(
                        button = button,
                        down = down,
                        deviceId = event.deviceId,
                        eventTime = event.eventTime
                    )
                )
                emitStats()
            }
            MotionEvent.ACTION_HOVER_MOVE, MotionEvent.ACTION_MOVE -> {
                // Relative movement preferred when available
                val dx = event.getAxisValue(MotionEvent.AXIS_RELATIVE_X).takeIf { it != 0f }
                    ?: event.x // fallback absolute (not ideal for mapping)
                val dy = event.getAxisValue(MotionEvent.AXIS_RELATIVE_Y).takeIf { it != 0f }
                    ?: event.y
                // Only emit if relative axes present to avoid flood of absolute coords
                val hasRelative =
                    event.device?.motionRanges?.any {
                        it.axis == MotionEvent.AXIS_RELATIVE_X || it.axis == MotionEvent.AXIS_RELATIVE_Y
                    } == true
                if (hasRelative && (dx != 0f || dy != 0f)) {
                    mouseMoveCount++
                    _events.tryEmit(
                        MappedInputEvent.MouseMove(
                            dx = event.getAxisValue(MotionEvent.AXIS_RELATIVE_X),
                            dy = event.getAxisValue(MotionEvent.AXIS_RELATIVE_Y),
                            deviceId = event.deviceId,
                            eventTime = event.eventTime
                        )
                    )
                    // Stats throttled: emit every N moves
                    if (mouseMoveCount % 30L == 0L) emitStats()
                }
            }
        }
        return false
    }

    private fun emitStats() {
        _stats.tryEmit(
            InputStats(
                keyDownCount = keyDownCount,
                mouseMoveCount = mouseMoveCount,
                mouseClickCount = mouseClickCount,
                scrollCount = scrollCount
            )
        )
    }

    fun resetStats() {
        keyDownCount = 0
        mouseMoveCount = 0
        mouseClickCount = 0
        scrollCount = 0
        emitStats()
    }

    data class InputStats(
        val keyDownCount: Long = 0,
        val mouseMoveCount: Long = 0,
        val mouseClickCount: Long = 0,
        val scrollCount: Long = 0
    )

    companion object {
        @Volatile
        private var instance: InputEventHub? = null

        fun getInstance(): InputEventHub {
            return instance ?: synchronized(this) {
                instance ?: InputEventHub().also { instance = it }
            }
        }
    }
}
