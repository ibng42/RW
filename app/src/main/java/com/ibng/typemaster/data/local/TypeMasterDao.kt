package com.ibng.typemaster.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TypeMasterDao {
    @Insert
    suspend fun insertSession(session: TestSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<TestSessionEntity>)

    @Query("SELECT * FROM lesson_progress")
    suspend fun getAllLessonProgress(): List<LessonProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessonProgressList(items: List<LessonProgressEntity>)

    @Query("DELETE FROM lesson_progress")
    suspend fun clearLessonProgress()

    @Query("DELETE FROM test_sessions")
    suspend fun clearAllSessions()

    @Query("SELECT * FROM test_sessions ORDER BY completedAt DESC")
    fun observeRecentSessions(): Flow<List<TestSessionEntity>>

    @Query("SELECT * FROM test_sessions ORDER BY completedAt DESC")
    suspend fun getAllSessions(): List<TestSessionEntity>

    @Query("SELECT * FROM test_sessions WHERE completedAt >= :since ORDER BY completedAt ASC")
    fun observeSessionsSince(since: Long): Flow<List<TestSessionEntity>>

    @Query("SELECT * FROM lesson_progress ORDER BY lastPracticedAt DESC")
    fun observeLessonProgress(): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress WHERE lessonId = :lessonId LIMIT 1")
    suspend fun getLessonProgress(lessonId: String): LessonProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLessonProgress(progress: LessonProgressEntity)

    @Query("DELETE FROM test_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    @Query("DELETE FROM test_sessions")
    suspend fun clearSessions()
}
