package com.ibng.typemaster.data.repository

import com.ibng.typemaster.data.local.LessonProgressEntity
import com.ibng.typemaster.data.local.TestSessionEntity
import com.ibng.typemaster.data.local.TypeMasterDao
import com.ibng.typemaster.domain.models.Lesson
import com.ibng.typemaster.domain.models.TestResult
import kotlinx.coroutines.flow.Flow

class TypeMasterRepository(private val dao: TypeMasterDao) {
    val recentSessions: Flow<List<TestSessionEntity>> = dao.observeRecentSessions()
    val lessonProgress: Flow<List<LessonProgressEntity>> = dao.observeLessonProgress()

    fun sessionsSince(since: Long): Flow<List<TestSessionEntity>> = dao.observeSessionsSince(since)

    suspend fun saveResult(result: TestResult, title: String, lesson: Lesson?) {
        dao.insertSession(
            TestSessionEntity(
                title = title,
                language = result.config.language.name,
                mode = result.config.mode.name,
                wpm = result.wpm,
                cpm = result.cpm,
                accuracy = result.accuracy,
                correctChars = result.correctChars,
                incorrectChars = result.incorrectChars,
                durationMs = result.durationMs,
                consistency = result.consistency,
                weakKeys = result.weakKeys.joinToString("|") { "${it.key.replace("|", "_")}:${it.misses}" },
                lessonId = lesson?.id
            )
        )
        if (lesson != null) {
            val old = dao.getLessonProgress(lesson.id)
            dao.upsertLessonProgress(
                LessonProgressEntity(
                    lessonId = lesson.id,
                    language = lesson.language.name,
                    title = lesson.title,
                    attempts = (old?.attempts ?: 0) + 1,
                    bestWpm = maxOf(old?.bestWpm ?: 0.0, result.wpm),
                    bestAccuracy = maxOf(old?.bestAccuracy ?: 0.0, result.accuracy),
                    lastPracticedAt = System.currentTimeMillis(),
                    completed = (old?.completed ?: false) || result.accuracy >= 80.0
                )
            )
        }
    }

    suspend fun deleteSession(id: Long) = dao.deleteSession(id)
    suspend fun clearHistory() = dao.clearSessions()
}
