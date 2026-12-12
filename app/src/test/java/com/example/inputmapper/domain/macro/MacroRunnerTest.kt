package com.example.inputmapper.domain.macro

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MacroRunnerTest {
    @Test fun downUpAreBalancedAndDuplicateTransitionsAreIgnored() = runTest {
        val events = mutableListOf<MacroEvent>()
        val sequence = MacroSequence(name = "Hold", steps = listOf(
            MacroStep(MacroAction.KEY_DOWN, 29),
            MacroStep(MacroAction.KEY_DOWN, 29),
            MacroStep(MacroAction.DELAY, delayMs = 10),
            MacroStep(MacroAction.KEY_UP, 29),
            MacroStep(MacroAction.KEY_UP, 29)
        ))
        MacroRunner().run(sequence) { events += it }
        assertEquals(listOf(MacroEvent.KeyDown(29), MacroEvent.Wait(10), MacroEvent.KeyUp(29)), events)
    }

    @Test fun outstandingKeysAreReleasedWhenPlaybackIsCancelled() = runTest {
        val events = mutableListOf<MacroEvent>()
        val sequence = MacroSequence(name = "Cancel", steps = listOf(
            MacroStep(MacroAction.KEY_DOWN, 29),
            MacroStep(MacroAction.DELAY, delayMs = 1_000)
        ))
        val job = launch { MacroRunner().run(sequence) { events += it } }
        runCurrent()
        job.cancelAndJoin()
        assertEquals(listOf(MacroEvent.KeyDown(29), MacroEvent.Wait(1_000), MacroEvent.KeyUp(29)), events)
    }

    @Test fun keyTapProducesBalancedPair() = runTest {
        val events = mutableListOf<MacroEvent>()
        MacroRunner().run(MacroSequence(name = "Tap", steps = listOf(MacroStep(MacroAction.KEY_TAP, 30)))) { events += it }
        assertEquals(listOf(MacroEvent.KeyDown(30), MacroEvent.KeyUp(30)), events)
    }

    @Test fun outstandingKeysAreReleasedWhenPlaybackFails() = runTest {
        val events = mutableListOf<MacroEvent>()
        val sequence = MacroSequence(name = "Failure", steps = listOf(
            MacroStep(MacroAction.KEY_DOWN, 31),
            MacroStep(MacroAction.DELAY, delayMs = 5)
        ))
        runCatching {
            MacroRunner().run(sequence) { event ->
                events += event
                if (event is MacroEvent.Wait) error("sink failure")
            }
        }
        assertEquals(
            listOf(MacroEvent.KeyDown(31), MacroEvent.Wait(5), MacroEvent.KeyUp(31)),
            events
        )
    }
}
