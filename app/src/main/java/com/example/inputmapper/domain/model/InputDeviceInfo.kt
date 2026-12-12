package com.example.inputmapper.domain.model

/**
 * Snapshot of a physical input device detected by the system.
 */
data class InputDeviceInfo(
    val id: Int,
    val name: String,
    val descriptor: String,
    val vendorId: Int,
    val productId: Int,
    val isKeyboard: Boolean,
    val isMouse: Boolean,
    val isExternal: Boolean,
    val sources: Int,
    val keyboardType: Int = 0
) {
    val displayType: String
        get() = when {
            isKeyboard && isMouse -> "Keyboard + Mouse"
            isKeyboard -> "Keyboard"
            isMouse -> "Mouse"
            else -> "Other"
        }
}

data class DeviceStatus(
    val keyboards: List<InputDeviceInfo> = emptyList(),
    val mice: List<InputDeviceInfo> = emptyList(),
    val other: List<InputDeviceInfo> = emptyList(),
    val lastUpdatedAt: Long = 0L
) {
    val keyboardConnected: Boolean get() = keyboards.isNotEmpty()
    val mouseConnected: Boolean get() = mice.isNotEmpty()
    val keyboardName: String? get() = keyboards.firstOrNull()?.name
    val mouseName: String? get() = mice.firstOrNull()?.name
    val summary: String
        get() {
            val parts = mutableListOf<String>()
            if (keyboards.isNotEmpty()) parts += "KB: ${keyboards.joinToString { it.name }}"
            if (mice.isNotEmpty()) parts += "Mouse: ${mice.joinToString { it.name }}"
            return if (parts.isEmpty()) "No external devices" else parts.joinToString(" · ")
        }
}

/**
 * Normalized input events for the mapping engine (Stage 3+).
 */
sealed class MappedInputEvent {
    data class Key(
        val keyCode: Int,
        val scanCode: Int,
        val down: Boolean,
        val metaState: Int,
        val deviceId: Int,
        val eventTime: Long
    ) : MappedInputEvent()

    data class MouseButton(
        val button: Int, // MotionEvent.BUTTON_*
        val down: Boolean,
        val deviceId: Int,
        val eventTime: Long
    ) : MappedInputEvent()

    data class MouseMove(
        val dx: Float,
        val dy: Float,
        val deviceId: Int,
        val eventTime: Long
    ) : MappedInputEvent()

    data class StickMove(
        val x: Float,
        val y: Float,
        val deviceId: Int,
        val eventTime: Long
    ) : MappedInputEvent()

    data class MouseScroll(
        val vScroll: Float,
        val hScroll: Float,
        val deviceId: Int,
        val eventTime: Long
    ) : MappedInputEvent()

    /** Emitted by DeviceMonitor when Android reports a physical device removal. */
    data class DeviceRemoved(val deviceId: Int, val eventTime: Long) : MappedInputEvent()
}
