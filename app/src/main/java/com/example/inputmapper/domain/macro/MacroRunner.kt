package com.example.inputmapper.domain.macro

import kotlinx.coroutines.delay

/**
 * Executes a validated sequence against a caller-provided sink. Stage 6 only
 * supplies the sequencer; a privileged input sink is intentionally deferred to Stage 7.
 */
class MacroRunner {
    suspend fun run(sequence: MacroSequence, sink: suspend (MacroEvent) -> Unit) {
        MacroSequenceCodec.validate(sequence)?.let { throw IllegalArgumentException(it) }
        sequence.steps.forEach { step ->
            when (step.action) {
                MacroAction.KEY_TAP -> {
                    sink(MacroEvent.KeyDown(step.keyCode))
                    sink(MacroEvent.KeyUp(step.keyCode))
                }
                MacroAction.KEY_DOWN -> sink(MacroEvent.KeyDown(step.keyCode))
                MacroAction.KEY_UP -> sink(MacroEvent.KeyUp(step.keyCode))
                MacroAction.DELAY -> {
                    sink(MacroEvent.Wait(step.delayMs))
                    delay(step.delayMs)
                }
            }
        }
    }
}

sealed interface MacroEvent {
    data class KeyDown(val keyCode: Int) : MacroEvent
    data class KeyUp(val keyCode: Int) : MacroEvent
    data class Wait(val durationMs: Long) : MacroEvent
}
