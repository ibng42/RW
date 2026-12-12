package com.example.inputmapper.domain.macro

import kotlinx.coroutines.delay
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Executes a validated sequence against a caller-provided sink. The runtime owns
 * delivery semantics; this class only sequences events and delays.
 */
class MacroRunner {
    suspend fun run(sequence: MacroSequence, sink: suspend (MacroEvent) -> Unit) {
        MacroSequenceCodec.validate(sequence)?.let { throw IllegalArgumentException(it) }
        val pressed = linkedSetOf<Int>()
        try {
            sequence.steps.forEach { step ->
                when (step.action) {
                    MacroAction.KEY_TAP -> {
                        if (pressed.add(step.keyCode)) sink(MacroEvent.KeyDown(step.keyCode))
                        if (pressed.remove(step.keyCode)) sink(MacroEvent.KeyUp(step.keyCode))
                    }
                    MacroAction.KEY_DOWN -> {
                        if (pressed.add(step.keyCode)) sink(MacroEvent.KeyDown(step.keyCode))
                    }
                    MacroAction.KEY_UP -> {
                        if (pressed.remove(step.keyCode)) sink(MacroEvent.KeyUp(step.keyCode))
                    }
                    MacroAction.DELAY -> {
                        sink(MacroEvent.Wait(step.delayMs))
                        delay(step.delayMs)
                    }
                }
            }
        } finally {
            // Never leave logical keys held when playback completes, fails, or is cancelled.
            withContext(NonCancellable) {
                pressed.toList().asReversed().forEach { keyCode ->
                    pressed.remove(keyCode)
                    sink(MacroEvent.KeyUp(keyCode))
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
