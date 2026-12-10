package com.ibng.typemaster.domain.engine

import com.ibng.typemaster.domain.models.WeakKey
import java.text.Normalizer
import kotlin.math.sqrt

enum class UnitState { UNTYPED, CORRECT, INCORRECT, PENDING }

// Both target and typed text are compared in NFC so that precomposed and decomposed
// Bengali forms (e.g. ড় / ড+়, ো / ে+া) match regardless of what the IME emits.
private fun nfc(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFC)
private fun nfd(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD)

/**
 * Splits text into "typing units" (user-perceived characters).
 * Deterministic and platform independent: combining marks (Bengali vowel signs,
 * chandrabindu, hasanta, ...) attach to the previous unit, and a Bengali letter
 * following a hasanta joins it, so a conjunct such as ক্ষ is ONE unit.
 */
object TextSegmenter {
    private const val HASANTA = '\u09CD'
    private const val ZWJ = '\u200D'

    fun units(text: String): List<String> {
        val out = ArrayList<StringBuilder>()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val len = Character.charCount(cp)
            val prev = out.lastOrNull()
            if (prev != null && (isExtender(cp) || (isBengaliLetter(cp) && endsWithJoiningHasanta(prev)))) {
                prev.appendCodePoint(cp)
            } else {
                out.add(StringBuilder().appendCodePoint(cp))
            }
            i += len
        }
        return out.map { it.toString() }
    }

    private fun isExtender(cp: Int): Boolean {
        if (cp == 0x200C || cp == 0x200D) return true
        val type = Character.getType(cp)
        return type == Character.NON_SPACING_MARK.toInt() ||
            type == Character.ENCLOSING_MARK.toInt() ||
            type == Character.COMBINING_SPACING_MARK.toInt()
    }

    private fun isBengaliLetter(cp: Int): Boolean =
        cp in 0x0985..0x09B9 || cp in 0x09DC..0x09DF || cp == 0x09CE || cp == 0x09F0 || cp == 0x09F1

    private fun endsWithJoiningHasanta(sb: StringBuilder): Boolean {
        var n = sb.length
        if (n > 0 && sb[n - 1] == ZWJ) n--
        return n > 0 && sb[n - 1] == HASANTA
    }
}

/**
 * Pure-Kotlin typing engine (no Android dependencies, unit-testable).
 * Feed it the full text currently typed; it diffs against the previous text,
 * counts keystrokes and tracks the expected unit for every mistake.
 */
class TypingEngine(targetText: String, val zen: Boolean = false) {
    var target: List<String> = if (zen) emptyList() else TextSegmenter.units(nfc(targetText))
        private set
    var typed: List<String> = emptyList()
        private set
    var correctKeystrokes: Int = 0
        private set
    var errorKeystrokes: Int = 0
        private set

    private val errorByKey = HashMap<String, Int>()

    val typedText: String get() = typed.joinToString("")

    fun appendTarget(more: String) {
        if (!zen) target = target + TextSegmenter.units(nfc(more))
    }

    fun stateAt(i: Int): UnitState = stateOf(typed, i)

    private fun stateOf(units: List<String>, i: Int): UnitState {
        if (i < 0 || i >= units.size) return UnitState.UNTYPED
        if (zen) return UnitState.CORRECT
        if (i >= target.size) return UnitState.INCORRECT
        val t = units[i]
        val expected = target[i]
        return when {
            t == expected -> UnitState.CORRECT
            // The last unit may be mid-composition (e.g. "ক্" on the way to "ক্ষ").
            i == units.lastIndex && t.isNotEmpty() && nfd(expected).startsWith(nfd(t)) -> UnitState.PENDING
            else -> UnitState.INCORRECT
        }
    }

    fun update(text: String) {
        var next = TextSegmenter.units(nfc(text))
        if (!zen && next.size > target.size) next = next.subList(0, target.size).toList()
        val old = typed
        var p = 0
        val m = minOf(old.size, next.size)
        while (p < m && old[p] == next[p]) p++
        // A previously pending last unit becomes final once something follows it.
        val from = if (p > 0 && p == old.size && stateOf(old, p - 1) == UnitState.PENDING) p - 1 else p
        for (i in from until next.size) {
            when (stateOf(next, i)) {
                UnitState.CORRECT -> correctKeystrokes++
                UnitState.INCORRECT -> {
                    errorKeystrokes++
                    if (!zen && i < target.size) {
                        val key = target[i]
                        errorByKey[key] = (errorByKey[key] ?: 0) + 1
                    }
                }
                else -> Unit
            }
        }
        typed = next
    }

    fun correctChars(): Int {
        var c = 0
        for (i in typed.indices) if (stateAt(i) == UnitState.CORRECT) c++
        return c
    }

    fun incorrectChars(): Int = typed.size - correctChars()

    val cursorIndex: Int
        get() = if (typed.isNotEmpty() && stateAt(typed.lastIndex) == UnitState.PENDING) typed.lastIndex else typed.size

    val isComplete: Boolean
        get() = !zen && target.isNotEmpty() && typed.size == target.size &&
            stateAt(typed.lastIndex) != UnitState.PENDING

    fun displayUnits(): List<String> = if (zen) typed else target

    fun displayStates(): List<UnitState> {
        val n = displayUnits().size
        return List(n) { stateAt(it) }
    }

    fun weakKeys(limit: Int = 5): List<WeakKey> =
        errorByKey.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(limit).map { WeakKey(it.key, it.value) }
}

object Metrics {
    /** Standard convention: one "word" = 5 typing units. */
    fun wpm(correctUnits: Int, elapsedMs: Long): Double =
        if (elapsedMs <= 0L) 0.0 else (correctUnits / 5.0) / (elapsedMs / 60000.0)

    fun cpm(correctUnits: Int, elapsedMs: Long): Double =
        if (elapsedMs <= 0L) 0.0 else correctUnits / (elapsedMs / 60000.0)

    fun accuracy(correctKeystrokes: Int, totalKeystrokes: Int): Double =
        if (totalKeystrokes <= 0) 0.0 else correctKeystrokes * 100.0 / totalKeystrokes

    /** 100 = perfectly even per-second speed. Null when there are too few samples. */
    fun consistency(perSecondWpm: List<Double>): Double? {
        if (perSecondWpm.size < 3) return null
        val mean = perSecondWpm.average()
        if (mean <= 0.0) return 0.0
        val variance = perSecondWpm.sumOf { (it - mean) * (it - mean) } / perSecondWpm.size
        val cv = sqrt(variance) / mean
        return (100.0 * (1.0 - cv)).coerceIn(0.0, 100.0)
    }
}
