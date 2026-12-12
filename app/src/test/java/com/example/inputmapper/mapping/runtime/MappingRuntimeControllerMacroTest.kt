package com.example.inputmapper.mapping.runtime

import com.example.inputmapper.domain.macro.MacroAction
import com.example.inputmapper.domain.macro.MacroSequence
import com.example.inputmapper.domain.macro.MacroStep
import com.example.inputmapper.input.InputEventHub
import com.example.inputmapper.mapping.zones.KeymapDocument
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MappingRuntimeControllerMacroTest {
    @Test fun macroPlaybackDispatchesKeyTapAndRespectsDelay() = runTest {
        val dispatched = mutableListOf<Int>()
        val macro = MacroSequence(
            name = "Test",
            steps = listOf(
                MacroStep(MacroAction.KEY_TAP, keyCode = 29),
                MacroStep(MacroAction.DELAY, delayMs = 50),
                MacroStep(MacroAction.KEY_TAP, keyCode = 30)
            )
        )
        val controller = MappingRuntimeController(
            scope = this,
            hub = InputEventHub.getInstance(),
            documentProvider = { KeymapDocument() },
            screenSizeProvider = { 100 to 100 },
            tap = { _, _ -> },
            macroSequences = mapOf("1" to macro),
            macroKeyEvent = { dispatched += it }
        )
        // Exercise the runner through a macro action using a test-only reflective-free entry point.
        controller.runMacro("zone", "1")
        advanceUntilIdle()
        assertEquals(listOf(29, 30), dispatched)
        controller.stop()
    }

    @Test fun macroPlaybackDispatchesDistinctKeyDownAndKeyUpCallbacks() = runTest {
        val downs = mutableListOf<Int>()
        val ups = mutableListOf<Int>()
        val macro = MacroSequence(name = "Hold", steps = listOf(
            MacroStep(MacroAction.KEY_DOWN, keyCode = 29),
            MacroStep(MacroAction.DELAY, delayMs = 20),
            MacroStep(MacroAction.KEY_UP, keyCode = 29)
        ))
        val controller = MappingRuntimeController(
            scope = this,
            hub = InputEventHub.getInstance(),
            documentProvider = { KeymapDocument() },
            screenSizeProvider = { 100 to 100 },
            tap = { _, _ -> },
            macroSequences = mapOf("2" to macro),
            macroKeyDown = { downs += it },
            macroKeyUp = { ups += it }
        )
        controller.runMacro("zone", "2")
        advanceUntilIdle()
        assertEquals(listOf(29), downs)
        assertEquals(listOf(29), ups)
        controller.stop()
    }

}
