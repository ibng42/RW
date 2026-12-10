package com.ibng.typemaster.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingEngineTest {

    @Test
    fun perfectTypingIsCompleteAndAccurate() {
        val e = TypingEngine("abc")
        e.update("a"); e.update("ab"); e.update("abc")
        assertEquals(3, e.correctChars())
        assertEquals(0, e.incorrectChars())
        assertEquals(3, e.correctKeystrokes)
        assertEquals(0, e.errorKeystrokes)
        assertTrue(e.isComplete)
    }

    @Test
    fun mistakeThenBackspaceKeepsKeystrokeHistory() {
        val e = TypingEngine("abc")
        e.update("a")
        e.update("ax")
        e.update("a")
        e.update("ab")
        assertEquals(2, e.correctKeystrokes)
        assertEquals(1, e.errorKeystrokes)
        assertEquals(2, e.correctChars())
        assertEquals(listOf("b"), e.weakKeys().map { it.key })
        assertFalse(e.isComplete)
    }

    @Test
    fun inputBeyondTargetIsTruncated() {
        val e = TypingEngine("ab")
        e.update("abcd")
        assertEquals("ab", e.typedText)
        assertTrue(e.isComplete)
    }

    @Test
    fun bengaliConjunctIsOneUnit() {
        assertEquals(1, TextSegmenter.units("\u0995\u09CD\u09B7").size)
        assertEquals(1, TextSegmenter.units("\u0995\u09BF").size)
        assertEquals(2, TextSegmenter.units("\u0986\u09AE\u09BF").size)
    }

    @Test
    fun bengaliCompositionIsPendingNotError() {
        val e = TypingEngine("\u0995\u09CD\u09B7")
        e.update("\u0995")
        assertEquals(0, e.errorKeystrokes)
        assertEquals(UnitState.PENDING, e.stateAt(0))
        e.update("\u0995\u09CD")
        assertEquals(0, e.errorKeystrokes)
        e.update("\u0995\u09CD\u09B7")
        assertEquals(1, e.correctKeystrokes)
        assertEquals(0, e.errorKeystrokes)
        assertTrue(e.isComplete)
    }

    @Test
    fun zenModeCountsEverythingAsCorrect() {
        val e = TypingEngine("", zen = true)
        e.update("hello")
        assertEquals(5, e.correctChars())
        assertEquals(0, e.errorKeystrokes)
        assertFalse(e.isComplete)
    }

    @Test
    fun metricsAreDerivedFromRealData() {
        assertEquals(10.0, Metrics.wpm(50, 60000L), 0.001)
        assertEquals(50.0, Metrics.cpm(50, 60000L), 0.001)
        assertEquals(90.0, Metrics.accuracy(9, 10), 0.001)
        assertEquals(0.0, Metrics.wpm(10, 0L), 0.001)
        assertEquals(100.0, Metrics.consistency(listOf(60.0, 60.0, 60.0))!!, 0.001)
        assertNull(Metrics.consistency(listOf(60.0)))
    }

    @Test
    fun precomposedAndDecomposedBengaliMatch() {
        val e = TypingEngine("\u09DC")
        e.update("\u09A1")
        assertEquals(UnitState.PENDING, e.stateAt(0))
        e.update("\u09A1\u09BC")
        assertEquals(1, e.correctKeystrokes)
        assertEquals(0, e.errorKeystrokes)
        assertTrue(e.isComplete)
    }

    @Test
    fun splitVowelSignCompositionIsNotAnError() {
        val e = TypingEngine("\u0995\u09CB")
        e.update("\u0995\u09C7")
        assertEquals(0, e.errorKeystrokes)
        e.update("\u0995\u09C7\u09BE")
        assertEquals(1, e.correctKeystrokes)
        assertEquals(0, e.errorKeystrokes)
        assertTrue(e.isComplete)
    }
}
