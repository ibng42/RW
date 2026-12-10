package com.ibng.typemaster.domain.models

enum class Language(val label: String) {
    ENGLISH("English"),
    BENGALI("বাংলা")
}

enum class TestMode(val label: String) {
    TIME("Time"),
    WORDS("Words"),
    QUOTE("Quote"),
    PARAGRAPH("Paragraph"),
    CUSTOM("Custom text"),
    ZEN("Zen")
}

data class TestConfig(
    val language: Language = Language.ENGLISH,
    val mode: TestMode = TestMode.TIME,
    val durationSeconds: Int = 60,
    val wordCount: Int = 25,
    val customText: String = ""
)

data class WeakKey(val key: String, val misses: Int)

data class TestResult(
    val config: TestConfig,
    val wpm: Double,
    val cpm: Double,
    val accuracy: Double,
    val correctChars: Int,
    val incorrectChars: Int,
    val correctKeystrokes: Int,
    val errorKeystrokes: Int,
    val durationMs: Long,
    val consistency: Double?,
    val weakKeys: List<WeakKey>
)

enum class LessonLevel(val label: String) {
    BEGINNER("Beginner"),
    INTERMEDIATE("Intermediate"),
    ADVANCED("Advanced")
}

/** Declaration order is the display order. */
enum class LessonCategory(val label: String) {
    HOME_ROW("Home row"),
    TOP_ROW("Top row"),
    BOTTOM_ROW("Bottom row"),
    UPPERCASE("Uppercase"),
    NUMBERS("Numbers"),
    SYMBOLS("Symbols"),
    PUNCTUATION("Punctuation"),
    WORDS("Words"),
    SENTENCES("Sentences"),
    PARAGRAPHS("Paragraphs"),
    VOWELS("Vowels · স্বরবর্ণ"),
    CONSONANTS("Consonants · ব্যঞ্জনবর্ণ"),
    VOWEL_SIGNS("Vowel signs · কার"),
    FOLA("Fola & Ref · ফলা ও রেফ"),
    CONJUNCTS("Conjuncts · যুক্তাক্ষর")
}

data class Lesson(
    val id: String,
    val language: Language,
    val level: LessonLevel,
    val category: LessonCategory,
    val title: String,
    val text: String
)
