package com.example.inputmapper.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "keymap_profiles")
data class KeymapProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val packageName: String? = null,
    val schemaVersion: Int = 1,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "tracked_games")
data class TrackedGame(
    @PrimaryKey val packageName: String,
    val appName: String,
    val profileId: Long? = null
)
