package com.example.inputmapper.mapping.runtime

import com.example.inputmapper.domain.model.MappedInputEvent
import com.example.inputmapper.domain.macro.MacroEvent
import com.example.inputmapper.domain.macro.MacroRunner
import com.example.inputmapper.domain.macro.MacroSequence
import com.example.inputmapper.input.InputEventHub
import com.example.inputmapper.mapping.zones.KeymapDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineStart
import kotlin.coroutines.coroutineContext

/** Lifecycle-owned bridge from InputEventHub to authorized input injection. */
class MappingRuntimeController(
    private val scope: CoroutineScope,
    private val hub: InputEventHub,
    private val documentProvider: () -> KeymapDocument,
    private val screenSizeProvider: () -> Pair<Int, Int>,
    private val tap: (x: Int, y: Int) -> Unit,
    private val swipe: (startX: Int, startY: Int, endX: Int, endY: Int, durationMs: Int) -> Unit = { _, _, _, _, _ -> },
    private val touch: (action: TouchAction, x: Int, y: Int) -> Unit = { _, _, _ -> },
    private val macroSequences: Map<String, MacroSequence> = emptyMap(),
    private val macroKeyEvent: (keyCode: Int) -> Unit = {},
    private val onError: (Throwable) -> Unit = {},
    private val macroKeyDown: (keyCode: Int) -> Unit = {},
    private val macroKeyUp: (keyCode: Int) -> Unit = macroKeyEvent
) {
    enum class TouchAction { DOWN, MOVE, UP }
    private val engine = MappingRuntimeEngine()
    @Volatile private var documentOverride: KeymapDocument? = null
    private var collection: Job? = null
    private var touchRelease: Job? = null
    private val scheduled = mutableMapOf<String, Job>()
    private val activeLongPress = mutableMapOf<String, Pair<Int, Int>>()
    private val macroJobs = mutableMapOf<String, Job>()
    private val macroRunner = MacroRunner()

    @Synchronized fun start() {
        if (collection?.isActive == true) return
        engine.reset().forEach(::dispatch)
        collection = scope.launch {
            hub.events.collect { event ->
                try {
                    val (width, height) = screenSizeProvider()
                    val actions = engine.process(event, documentOverride ?: documentProvider(), width, height)
                    actions.forEach(::dispatch)
                    if (event is MappedInputEvent.MouseMove && actions.any { it is MappingRuntimeEngine.Action.TouchDown || it is MappingRuntimeEngine.Action.TouchMove }) scheduleIdleRelease()
                } catch (error: Throwable) {
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    onError(error)
                }
            }
        }
    }

    private fun dispatch(action: MappingRuntimeEngine.Action) {
        when (action) {
            is MappingRuntimeEngine.Action.Tap -> tap(action.x, action.y)
            is MappingRuntimeEngine.Action.Swipe -> swipe(action.startX, action.startY, action.endX, action.endY, LOOK_SWIPE_DURATION_MS)
            is MappingRuntimeEngine.Action.TouchDown -> touch(TouchAction.DOWN, action.x, action.y)
            is MappingRuntimeEngine.Action.TouchMove -> touch(TouchAction.MOVE, action.x, action.y)
            is MappingRuntimeEngine.Action.TouchUp -> touch(TouchAction.UP, action.x, action.y)
            is MappingRuntimeEngine.Action.LongPressStart -> startLongPress(action.zoneId, action.x, action.y)
            is MappingRuntimeEngine.Action.RepeatStart -> startRepeat(action.zoneId, action.x, action.y)
            is MappingRuntimeEngine.Action.CancelScheduled -> cancelScheduled(action.zoneId)
            is MappingRuntimeEngine.Action.RunMacro -> runMacro(action.zoneId, action.macroId)
        }
    }

    @Synchronized internal fun runMacro(zoneId: String, macroId: String) {
        macroJobs.remove(zoneId)?.cancel()
        val sequence = macroSequences[macroId]
        if (sequence == null || !sequence.enabled) {
            onError(IllegalStateException("Macro $macroId is missing or disabled"))
            return
        }
        val playback = scope.launch(start = CoroutineStart.LAZY) {
            try {
                macroRunner.run(sequence) { event ->
                    when (event) {
                        is MacroEvent.KeyDown -> macroKeyDown(event.keyCode)
                        is MacroEvent.KeyUp -> macroKeyUp(event.keyCode)
                        is MacroEvent.Wait -> Unit
                    }
                }
            } catch (error: Throwable) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                onError(error)
            } finally {
                synchronized(this@MappingRuntimeController) {
                    if (macroJobs[zoneId] === coroutineContext[Job]) macroJobs.remove(zoneId)
                }
            }
        }
        macroJobs[zoneId] = playback
        playback.start()
    }

    private fun startLongPress(id: String, x: Int, y: Int) {
        cancelScheduled(id)
        scheduled[id] = scope.launch {
            delay(LONG_PRESS_DELAY_MS)
            activeLongPress[id] = x to y
            touch(TouchAction.DOWN, x, y)
        }
    }

    private fun startRepeat(id: String, x: Int, y: Int) {
        cancelScheduled(id)
        scheduled[id] = scope.launch {
            tap(x, y)
            while (true) { delay(REPEAT_INTERVAL_MS); tap(x, y) }
        }
    }

    @Synchronized private fun cancelScheduled(id: String) {
        scheduled.remove(id)?.cancel()
        activeLongPress.remove(id)?.let { touch(TouchAction.UP, it.first, it.second) }
    }

    private fun scheduleIdleRelease() {
        touchRelease?.cancel()
        touchRelease = scope.launch { delay(TOUCH_IDLE_RELEASE_MS); engine.releaseLookTouch().forEach(::dispatch) }
    }

    /** Switches profiles without restarting the foreground service or input event stream. */
    @Synchronized fun updateDocument(document: KeymapDocument) {
        touchRelease?.cancel()
        touchRelease = null
        scheduled.keys.toList().forEach(::cancelScheduled)
        macroJobs.values.forEach { it.cancel() }
        macroJobs.clear()
        engine.reset().forEach(::dispatch)
        documentOverride = document
    }

    @Synchronized fun stop() {
        touchRelease?.cancel(); touchRelease = null
        collection?.cancel(); collection = null
        scheduled.keys.toList().forEach(::cancelScheduled)
        macroJobs.values.forEach { it.cancel() }
        macroJobs.clear()
        engine.reset().forEach(::dispatch)
    }

    companion object {
        const val LOOK_SWIPE_DURATION_MS = 24
        const val TOUCH_IDLE_RELEASE_MS = 140L
        const val LONG_PRESS_DELAY_MS = 450L
        const val REPEAT_INTERVAL_MS = 120L
    }
}
