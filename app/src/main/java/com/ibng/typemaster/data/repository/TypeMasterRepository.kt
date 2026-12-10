package com.ibng.typemaster.data.repository

import com.ibng.typemaster.data.local.LessonProgressEntity
import com.ibng.typemaster.data.local.TestSessionEntity
import com.ibng.typemaster.data.local.TypeMasterDao
import com.ibng.typemaster.domain.models.Lesson
import com.ibng.typemaster.domain.models.TestResult
import kotlinx.coroutines.flow.Flow
import androidx.room.withTransaction
import com.ibng.typemaster.data.local.TypeMasterDatabase
import org.json.JSONArray
import org.json.JSONObject

class TypeMasterRepository(private val dao: TypeMasterDao, private val database: TypeMasterDatabase? = null) {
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

    suspend fun exportBackup(): String {
        val root = JSONObject()
        root.put("format", "typemaster-backup")
        root.put("version", 1)
        val tests = JSONArray()
        dao.getAllSessions().forEach { s ->
            tests.put(JSONObject().apply {
                put("id", s.id); put("title", s.title); put("language", s.language); put("mode", s.mode)
                put("wpm", s.wpm); put("cpm", s.cpm); put("accuracy", s.accuracy)
                put("correctChars", s.correctChars); put("incorrectChars", s.incorrectChars)
                put("durationMs", s.durationMs); put("consistency", s.consistency ?: JSONObject.NULL)
                put("weakKeys", s.weakKeys); put("lessonId", s.lessonId ?: JSONObject.NULL); put("completedAt", s.completedAt)
            })
        }
        root.put("sessions", tests)
        val progress = JSONArray()
        dao.getAllLessonProgress().forEach { p ->
            progress.put(JSONObject().apply {
                put("lessonId", p.lessonId); put("language", p.language); put("title", p.title)
                put("attempts", p.attempts); put("bestWpm", p.bestWpm); put("bestAccuracy", p.bestAccuracy)
                put("lastPracticedAt", p.lastPracticedAt); put("completed", p.completed)
            })
        }
        root.put("lessonProgress", progress)
        return root.toString(2)
    }

    suspend fun importBackup(json: String) {
        val root = JSONObject(json)
        require(root.optString("format") == "typemaster-backup") { "Not a TypeMaster backup file" }
        require(root.optInt("version") == 1) { "Unsupported backup version" }
        val sessions = mutableListOf<TestSessionEntity>()
        val tests = root.optJSONArray("sessions") ?: JSONArray()
        for (i in 0 until tests.length()) {
            val o = tests.getJSONObject(i)
            sessions += TestSessionEntity(
                id = o.optLong("id"), title = o.optString("title"), language = o.optString("language"),
                mode = o.optString("mode"), wpm = o.optDouble("wpm"), cpm = o.optDouble("cpm"),
                accuracy = o.optDouble("accuracy"), correctChars = o.optInt("correctChars"),
                incorrectChars = o.optInt("incorrectChars"), durationMs = o.optLong("durationMs"),
                consistency = if (o.isNull("consistency")) null else o.optDouble("consistency"),
                weakKeys = o.optString("weakKeys"), lessonId = if (o.isNull("lessonId")) null else o.optString("lessonId"),
                completedAt = o.optLong("completedAt")
            )
        }
        val lessons = mutableListOf<LessonProgressEntity>()
        val progress = root.optJSONArray("lessonProgress") ?: JSONArray()
        for (i in 0 until progress.length()) {
            val o = progress.getJSONObject(i)
            lessons += LessonProgressEntity(
                lessonId = o.optString("lessonId"), language = o.optString("language"), title = o.optString("title"),
                attempts = o.optInt("attempts"), bestWpm = o.optDouble("bestWpm"), bestAccuracy = o.optDouble("bestAccuracy"),
                lastPracticedAt = o.optLong("lastPracticedAt"), completed = o.optBoolean("completed")
            )
        }
        require(sessions.size <= 100000 && lessons.size <= 10000) { "Backup contains too many records" }
        if (database != null) database.withTransaction {
            dao.clearAllSessions(); dao.clearLessonProgress()
            if (sessions.isNotEmpty()) dao.insertSessions(sessions)
            if (lessons.isNotEmpty()) dao.insertLessonProgressList(lessons)
        } else {
            dao.clearAllSessions(); dao.clearLessonProgress()
            if (sessions.isNotEmpty()) dao.insertSessions(sessions)
            if (lessons.isNotEmpty()) dao.insertLessonProgressList(lessons)
        }
    }

    suspend fun resetAllProgress() {
        dao.clearAllSessions()
        dao.clearLessonProgress()
    }
}
