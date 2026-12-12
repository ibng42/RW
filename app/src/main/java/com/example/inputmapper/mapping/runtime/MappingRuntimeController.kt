package com.example.inputmapper.mapping.runtime

import com.example.inputmapper.input.InputEventHub
import com.example.inputmapper.mapping.zones.KeymapDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** Lifecycle-owned bridge from InputEventHub to the authorized root touch injector. */
class MappingRuntimeController(
    private val scope: CoroutineScope,
    private val hub: InputEventHub,
    private val documentProvider: () -> KeymapDocument,
    private val screenSizeProvider: () -> Pair<Int, Int>,
    private val tap: (x: Int, y: Int) -> Unit,
    private val onError: (Throwable) -> Unit = {}
) {
    private val engine = MappingRuntimeEngine()
    private var collection: Job? = null

    @Synchronized
    fun start() {
        if (collection?.isActive == true) return
        engine.reset()
        collection = scope.launch {
            hub.events.collect { event ->
                try {
                    val (width, height) = screenSizeProvider()
                    engine.process(event, documentProvider(), width, height).forEach { action ->
                        when (action) {
                            is MappingRuntimeEngine.Action.Tap -> tap(action.x, action.y)
                        }
                    }
                } catch (error: Throwable) {
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    onError(error)
                }
            }
        }
    }

    @Synchronized
    fun stop() {
        collection?.cancel()
        collection = null
        engine.reset()
    }
}
