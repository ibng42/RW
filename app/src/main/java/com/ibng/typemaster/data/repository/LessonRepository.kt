package com.ibng.typemaster.data.repository

import android.content.Context
import com.ibng.typemaster.domain.lessons.LessonParser
import com.ibng.typemaster.domain.models.Language
import com.ibng.typemaster.domain.models.Lesson

/** Loads lessons from bundled assets. Returns an empty list if an asset is missing or unreadable. */
object LessonRepository {
    private val cache = HashMap<Language, List<Lesson>>()

    fun load(context: Context, language: Language): List<Lesson> = cache.getOrPut(language) {
        val dir = if (language == Language.ENGLISH) "english" else "bengali"
        runCatching {
            context.applicationContext.assets.open("$dir/lessons.txt")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.map { LessonParser.parse(it, language) }.getOrDefault(emptyList())
    }
}
