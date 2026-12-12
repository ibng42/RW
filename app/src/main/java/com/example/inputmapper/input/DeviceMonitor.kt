package com.example.inputmapper.input

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import com.example.inputmapper.domain.model.DeviceStatus
import com.example.inputmapper.domain.model.InputDeviceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Monitors physical keyboards and mice via [InputManager].
 * Safe when no devices are connected; refreshes on add/remove.
 */
class DeviceMonitor(context: Context) {

    private val inputManager =
        context.applicationContext.getSystemService(Context.INPUT_SERVICE) as InputManager

    private val _status = MutableStateFlow(scan())
    val status: StateFlow<DeviceStatus> = _status.asStateFlow()

    private val listener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refresh()
        override fun onInputDeviceRemoved(deviceId: Int) {
            InputEventHub.getInstance().onDeviceRemoved(deviceId)
            refresh()
        }
        override fun onInputDeviceChanged(deviceId: Int) = refresh()
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    fun start() {
        inputManager.registerInputDeviceListener(listener, mainHandler)
        refresh()
    }

    fun stop() {
        try {
            inputManager.unregisterInputDeviceListener(listener)
        } catch (_: Exception) {
            // already unregistered
        }
    }

    fun refresh() {
        _status.value = scan()
    }

    private fun scan(): DeviceStatus {
        val keyboards = mutableListOf<InputDeviceInfo>()
        val mice = mutableListOf<InputDeviceInfo>()
        val other = mutableListOf<InputDeviceInfo>()

        for (id in InputDevice.getDeviceIds()) {
            val device = InputDevice.getDevice(id) ?: continue
            // Skip virtual / built-in touchscreen-only devices for "connected peripherals"
            val info = toInfo(device)
            when {
                info.isKeyboard && isUsefulKeyboard(device) -> keyboards += info
                info.isMouse && isUsefulMouse(device) -> mice += info
                info.isExternal && (info.isKeyboard || info.isMouse) -> {
                    // already classified
                }
                info.isExternal -> other += info
            }
            // A single device can be both (combo)
            if (info.isKeyboard && info.isMouse && isUsefulKeyboard(device)) {
                if (mice.none { it.id == info.id }) mice += info
            }
        }

        return DeviceStatus(
            keyboards = keyboards.distinctBy { it.id },
            mice = mice.distinctBy { it.id },
            other = other.distinctBy { it.id },
            lastUpdatedAt = System.currentTimeMillis()
        )
    }

    private fun toInfo(device: InputDevice): InputDeviceInfo {
        val sources = device.sources
        val isKeyboard = sources and InputDevice.SOURCE_KEYBOARD == InputDevice.SOURCE_KEYBOARD ||
            device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
        val isMouse = sources and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE ||
            sources and InputDevice.SOURCE_MOUSE_RELATIVE == InputDevice.SOURCE_MOUSE_RELATIVE
        return InputDeviceInfo(
            id = device.id,
            name = device.name ?: "Unknown",
            descriptor = device.descriptor ?: "",
            vendorId = device.vendorId,
            productId = device.productId,
            isKeyboard = isKeyboard,
            isMouse = isMouse,
            isExternal = !device.isVirtual,
            sources = sources,
            keyboardType = device.keyboardType
        )
    }

    /**
     * Prefer external / alphabetic keyboards. Built-in virtual keyboards are ignored
     * so the UI shows real OTG/BT peripherals.
     */
    private fun isUsefulKeyboard(device: InputDevice): Boolean {
        if (device.isVirtual) return false
        // Alphabetic physical keyboards
        if (device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC) return true
        // Some OTG boards report as non-alphabetic but still external SOURCE_KEYBOARD
        val sources = device.sources
        return (sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
            !device.name.contains("Virtual", ignoreCase = true) &&
            !device.name.contains("gpio", ignoreCase = true)
    }

    private fun isUsefulMouse(device: InputDevice): Boolean {
        if (device.isVirtual) return false
        val sources = device.sources
        val mouse = (sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
            (sources and InputDevice.SOURCE_MOUSE_RELATIVE) == InputDevice.SOURCE_MOUSE_RELATIVE
        if (!mouse) return false
        // Filter out touchscreen reported as mouse on some OEMs
        val name = device.name.lowercase()
        if (name.contains("touchscreen") || name.contains("touch panel")) return false
        return true
    }

    companion object {
        @Volatile
        private var instance: DeviceMonitor? = null

        fun getInstance(context: Context): DeviceMonitor {
            return instance ?: synchronized(this) {
                instance ?: DeviceMonitor(context.applicationContext).also { instance = it }
            }
        }
    }
}
