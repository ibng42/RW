package com.ibng.typemaster.domain.engine

import com.ibng.typemaster.domain.models.Language
import com.ibng.typemaster.domain.models.TestConfig
import com.ibng.typemaster.domain.models.TestMode
import kotlin.random.Random

/** Built-in practice content. Stage 2 moves lessons to assets/english and assets/bengali. */
object ContentProvider {

    fun passage(config: TestConfig, random: Random = Random.Default): String = when (config.mode) {
        TestMode.TIME -> words(config.language, 80, random)
        TestMode.WORDS -> words(config.language, config.wordCount, random)
        TestMode.QUOTE -> quotes(config.language).random(random)
        TestMode.PARAGRAPH -> paragraphs(config.language).random(random)
        TestMode.CUSTOM -> normalize(config.customText)
        TestMode.ZEN -> ""
    }

    fun words(language: Language, count: Int, random: Random = Random.Default): String {
        val pool = if (language == Language.ENGLISH) englishWords else bengaliWords
        val sb = StringBuilder()
        var last = ""
        repeat(count) { index ->
            var w: String
            do {
                w = pool.random(random)
            } while (w == last && pool.size > 1)
            if (index > 0) sb.append(' ')
            sb.append(w)
            last = w
        }
        return sb.toString()
    }

    fun normalize(text: String): String = text.replace(Regex("\\s+"), " ").trim()

    private fun quotes(language: Language) = if (language == Language.ENGLISH) englishQuotes else bengaliQuotes
    private fun paragraphs(language: Language) = if (language == Language.ENGLISH) englishParagraphs else bengaliParagraphs

    private val englishWords = listOf(
        "the", "be", "of", "and", "a", "to", "in", "he", "have", "it", "that", "for", "they", "with", "as",
        "not", "on", "she", "at", "by", "this", "we", "you", "do", "but", "from", "or", "which", "one", "would",
        "all", "will", "there", "say", "who", "make", "when", "can", "more", "if", "no", "man", "out", "other",
        "so", "what", "time", "up", "go", "about", "than", "into", "could", "state", "only", "new", "year",
        "some", "take", "come", "these", "know", "see", "use", "get", "like", "then", "first", "any", "work",
        "now", "may", "such", "give", "over", "think", "most", "even", "find", "day", "also", "after", "way",
        "many", "must", "look", "before", "great", "back", "through", "long", "where", "much", "should", "well",
        "people", "down", "own", "just", "because", "good", "each", "those", "feel", "seem", "how", "high",
        "too", "place", "little", "world", "very", "still", "nation", "hand", "old", "life", "tell", "write",
        "become", "here", "show", "house", "both", "between", "need", "mean", "call", "develop", "under", "last"
    )

    private val englishQuotes = listOf(
        "Practice makes perfect, but only if you practice with care.",
        "A journey of a thousand miles begins with a single step.",
        "Slow is smooth, and smooth is fast.",
        "Every expert was once a beginner.",
        "Small steps every day lead to big results.",
        "Accuracy first, speed will follow."
    )

    private val englishParagraphs = listOf(
        "Typing is a skill that grows with steady practice. Start slowly, keep your fingers on the home row, and focus on accuracy before speed. Speed will follow naturally as your muscle memory improves.",
        "The morning was quiet and the air was cool. A few birds were singing near the river while the town slowly woke up. It was the perfect time to sit down, take a deep breath, and begin the day with a clear mind."
    )

    private val bengaliWords = listOf(
        "বাংলা", "ভাষা", "দেশ", "মাটি", "আকাশ", "নদী", "পাখি", "ফুল", "গান", "বই", "স্কুল", "বন্ধু", "মা", "বাবা",
        "ভালো", "সুন্দর", "সকাল", "রাত", "জল", "আলো", "স্বপ্ন", "শিক্ষা", "মানুষ", "জীবন", "সময়", "কাজ", "শহর",
        "গ্রাম", "বিদ্যালয়", "পরিশ্রম", "সফলতা", "কথা", "মন", "হাত", "চোখ", "ঘর", "পথ", "আশা", "ভালোবাসা",
        "শান্তি", "বৃষ্টি", "রোদ", "গাছ", "পাতা", "সাগর", "পাহাড়", "খেলা", "উৎসব", "খাবার", "চা"
    )

    private val bengaliQuotes = listOf(
        "বাংলা আমাদের মাতৃভাষা।",
        "পরিশ্রম সফলতার চাবিকাঠি।",
        "সময়ের কাজ সময়ে করা উচিত।",
        "বই পড়লে জ্ঞান বাড়ে এবং মন আলোকিত হয়।",
        "প্রতিদিন অল্প অল্প অনুশীলন করলে বড় সাফল্য আসে।"
    )

    private val bengaliParagraphs = listOf(
        "সকালে ঘুম থেকে উঠে আমি নদীর ধারে হাঁটতে যাই। পাখিদের গান আর ঠান্ডা বাতাস মনকে সতেজ করে তোলে। নতুন দিনের জন্য এটাই সবচেয়ে সুন্দর শুরু।",
        "টাইপিং শেখার জন্য নিয়মিত অনুশীলন খুব জরুরি। প্রথমে ধীরে ও নির্ভুলভাবে টাইপ করা উচিত। ধীরে ধীরে গতি নিজে থেকেই বেড়ে যায়।"
    )
}
