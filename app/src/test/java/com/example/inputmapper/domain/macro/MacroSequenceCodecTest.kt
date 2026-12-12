package com.example.inputmapper.domain.macro

import org.junit.Assert.*
import org.junit.Test

class MacroSequenceCodecTest {
    @Test fun roundTripPreservesSteps() {
        val source = MacroSequence(name = "Jump", steps = listOf(
            MacroStep(MacroAction.KEY_TAP, keyCode = 62),
            MacroStep(MacroAction.DELAY, delayMs = 150),
            MacroStep(MacroAction.KEY_DOWN, keyCode = 29),
            MacroStep(MacroAction.KEY_UP, keyCode = 29)
        ))
        assertEquals(source, MacroSequenceCodec.decode(MacroSequenceCodec.encode(source)))
    }

    @Test fun rejectsEmptySequence() {
        assertNotNull(MacroSequenceCodec.validate(MacroSequence(name = "Empty", steps = emptyList())))
    }

    @Test fun rejectsOutOfRangeKeyCode() {
        val sequence = MacroSequence(name = "Bad key", steps = listOf(MacroStep(MacroAction.KEY_TAP, keyCode = 999)))
        assertNotNull(MacroSequenceCodec.validate(sequence))
    }

    @Test fun rejectsExcessiveDelay() {
        val sequence = MacroSequence(name = "Slow", steps = listOf(MacroStep(MacroAction.DELAY, delayMs = 10_001)))
        assertNotNull(MacroSequenceCodec.validate(sequence))
    }

    @Test fun decodeManyAcceptsSingleMacroAndExportedBundle() {
        val first = MacroSequence(name = "First", steps = listOf(MacroStep(MacroAction.KEY_TAP, 29)))
        val second = MacroSequence(name = "Second", steps = listOf(MacroStep(MacroAction.DELAY, delayMs = 25)))
        val single = MacroSequenceCodec.encode(first)
        assertEquals(listOf(first), MacroSequenceCodec.decodeMany(single))
        val bundle = org.json.JSONArray()
            .put(org.json.JSONObject(MacroSequenceCodec.encode(first)))
            .put(org.json.JSONObject(MacroSequenceCodec.encode(second)))
            .toString()
        assertEquals(listOf(first, second), MacroSequenceCodec.decodeMany(bundle))
    }
}
