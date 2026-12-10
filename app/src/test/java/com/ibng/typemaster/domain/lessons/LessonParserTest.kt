package com.ibng.typemaster.domain.lessons

import com.ibng.typemaster.domain.models.Language
import com.ibng.typemaster.domain.models.LessonCategory
import com.ibng.typemaster.domain.models.LessonLevel
import com.ibng.typemaster.ui.keyboard.KeyboardLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LessonParserTest {

    @Test
    fun parsesLessonsAndSkipsMalformedOnes() {
        val src = """
            # comment
            @lesson a-1 | BEGINNER | HOME_ROW | First
            asdf   jkl;
            fdsa
            @lesson broken | NOPE | HOME_ROW | Bad level
            text
            @lesson a-2 | ADVANCED | WORDS | Second
            hello world
        """.trimIndent()
        val lessons = LessonParser.parse(src, Language.ENGLISH)
        assertEquals(listOf("a-1", "a-2"), lessons.map { it.id })
        assertEquals("asdf jkl; fdsa", lessons[0].text)
        assertEquals(LessonLevel.ADVANCED, lessons[1].level)
        assertEquals(LessonCategory.WORDS, lessons[1].category)
    }

    private fun asset(path: String): String {
        val candidates = listOf(File("src/main/assets/$path"), File("app/src/main/assets/$path"))
        val f = candidates.firstOrNull { it.exists() }
        assertNotNull("asset $path not found", f)
        return f!!.readText(Charsets.UTF_8)
    }

    @Test
    fun bundledEnglishLessonsAreValidAndTypableOnTheVirtualKeyboard() {
        val lessons = LessonParser.parse(asset("english/lessons.txt"), Language.ENGLISH)
        assertTrue(lessons.size >= 25)
        assertEquals(lessons.size, lessons.map { it.id }.toSet().size)
        for (l in lessons) {
            for (c in l.text) {
                assertNotNull("Lesson ${l.id}: '$c' has no key on the virtual keyboard", KeyboardLayout.locate(c.toString()))
            }
        }
        val expected = listOf(
            LessonCategory.HOME_ROW, LessonCategory.TOP_ROW, LessonCategory.BOTTOM_ROW, LessonCategory.UPPERCASE,
            LessonCategory.NUMBERS, LessonCategory.SYMBOLS, LessonCategory.PUNCTUATION, LessonCategory.WORDS,
            LessonCategory.SENTENCES, LessonCategory.PARAGRAPHS
        )
        assertTrue(lessons.map { it.category }.toSet().containsAll(expected))
        assertEquals(LessonLevel.entries.toSet(), lessons.map { it.level }.toSet())
    }

    @Test
    fun bundledBengaliLessonsAreValid() {
        val lessons = LessonParser.parse(asset("bengali/lessons.txt"), Language.BENGALI)
        assertTrue(lessons.size >= 20)
        assertEquals(lessons.size, lessons.map { it.id }.toSet().size)
        val expected = listOf(
            LessonCategory.VOWELS, LessonCategory.CONSONANTS, LessonCategory.VOWEL_SIGNS, LessonCategory.FOLA,
            LessonCategory.CONJUNCTS, LessonCategory.PUNCTUATION, LessonCategory.NUMBERS,
            LessonCategory.PARAGRAPHS
        )
        assertTrue(lessons.map { it.category }.toSet().containsAll(expected))
        assertEquals(LessonLevel.entries.toSet(), lessons.map { it.level }.toSet())
    }
}
