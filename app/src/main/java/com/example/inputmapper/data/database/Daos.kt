package com.example.inputmapper.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface KeymapProfileDao {
    @Query("SELECT * FROM keymap_profiles ORDER BY updatedAtEpochMs DESC")
    fun observeProfiles(): Flow<List<KeymapProfile>>

    @Insert
    suspend fun insertProfile(profile: KeymapProfile): Long

    @Query("DELETE FROM keymap_profiles WHERE id = :id")
    suspend fun deleteProfile(id: Long)
}

@Dao
interface TrackedGameDao {
    @Query("SELECT * FROM tracked_games ORDER BY appName ASC")
    fun observeGames(): Flow<List<TrackedGame>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGame(game: TrackedGame)
}
