package com.example.inputmapper.input

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.accessibility.AccessibilityEvent
import com.example.inputmapper.InputMapperApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives hardware key events across apps after the user explicitly enables
 * InputMapper in Android Accessibility settings. Events are observed only;
 * this service never consumes or suppresses the user's key presses.
 */
class GlobalKeyCaptureService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onServiceConnected() {
        super.onServiceConnected()
        isConnected = true
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        // Keep key-down and key-up so the mapping engine can track key state.
        InputEventHub.getInstance().onKeyEvent(event)
        return false
    }

    /**
     * Android 14+ can deliver opted-in motion events to accessibility services.
     * Forward only recognized mouse or joystick motion sources; never consume them.
     * Availability depends on Android/device policy and is not guaranteed for every device.
     */
    override fun onMotionEvent(event: MotionEvent) {
        if (GlobalMouseMotionFilter.shouldForward(event.source)) {
            InputEventHub.getInstance().onGenericMotionEvent(event)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (packageName == this.packageName) {
            ActiveGameProfile.clear()
            return
        }
        serviceScope.launch {
            val app = application as? InputMapperApp ?: return@launch
            val game = app.gameRepository.getByPackage(packageName)
            if (game == null) {
                ActiveGameProfile.clear()
                return@launch
            }
            app.gameRepository.updateLastUsed(packageName)
            val profile = game.activeKeymapId?.let { app.keymapRepository.getById(it) }
                ?: app.keymapRepository.getDefaultGlobal()
            ActiveGameProfile.update(packageName, game.appName, profile?.id, profile?.name)
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        serviceScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        isConnected = false
        super.onDestroy()
    }

    companion object {
        @Volatile
        var isConnected: Boolean = false
            private set
    }
}


/** Last recognized game/profile. Detection requires this accessibility service to be enabled. */
object ActiveGameProfile {
    data class State(val packageName: String, val gameName: String, val keymapId: Long?, val keymapName: String?)
    private val mutableState = kotlinx.coroutines.flow.MutableStateFlow<State?>(null)
    val state: kotlinx.coroutines.flow.StateFlow<State?> = mutableState
    fun update(packageName: String, gameName: String, keymapId: Long?, keymapName: String?) {
        mutableState.value = State(packageName, gameName, keymapId, keymapName)
    }
    fun clear() { mutableState.value = null }
}
