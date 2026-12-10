package com.ibng.typemaster.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "test_sessions", indices = [Index(value = ["completedAt"]), Index(value = ["lessonId"])])
data class TestSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val language: String,
    val mode: String,
    val wpm: Double,
    val cpm: Double,
    val accuracy: Double,
    val correctChars: Int,
    val incorrectChars: Int,
    val durationMs: Long,
    val consistency: Double?,
    val weakKeys: String,
    val lessonId: String?,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val language: String,
    val title: String,
    val attempts: Int = 0,
    val bestWpm: Double = 0.0,
    val bestAccuracy: Double = 0.0,
    val lastPracticedAt: Long = System.currentTimeMillis(),
    val completed: Boolean = false
)
