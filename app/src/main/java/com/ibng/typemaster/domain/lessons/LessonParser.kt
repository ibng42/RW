package com.ibng.typemaster.domain.lessons

import com.ibng.typemaster.domain.models.Language
import com.ibng.typemaster.domain.models.Lesson
import com.ibng.typemaster.domain.models.LessonCategory
import com.ibng.typemaster.domain.models.LessonLevel
import java.text.Normalizer

/**
 * Parses the plain-text lesson format used in assets/<language>/lessons.txt:
 *   @lesson id | LEVEL | CATEGORY | title
 *   body lines (joined with single spaces)
 * Lines starting with '#' are comments. Malformed lessons are skipped.
 */
object LessonParser {
    fun parse(content: String, language: Language): List<Lesson> {
        val out = ArrayList<Lesson>()
        var header: List<String>? = null
        val body = StringBuilder()

        fun flush() {
            val h = header
            val text = Normalizer.normalize(body.toString(), Normalizer.Form.NFC)
                .replace(Regex("\\s+"), " ").trim()
            body.setLength(0)
            header = null
            if (h == null || h.size < 4 || text.isEmpty()) return
            val level = LessonLevel.entries.firstOrNull { it.name == h[1].uppercase() } ?: return
            val category = LessonCategory.entries.firstOrNull { it.name == h[2].uppercase() } ?: return
            if (h[0].isEmpty()) return
            out.add(Lesson(h[0], language, level, category, h[3], text))
        }

        for (raw in content.removePrefix("\uFEFF").lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("@lesson") -> {
                    flush()
                    header = line.removePrefix("@lesson").split("|").map { it.trim() }
                }
                line.isEmpty() || line.startsWith("#") -> Unit
                else -> body.append(line).append(' ')
            }
        }
        flush()
        return out
    }
}
