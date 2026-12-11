package com.example.inputmapper.data.repository

import com.example.inputmapper.data.database.AppDatabase
import com.example.inputmapper.data.database.KeymapProfile
import kotlinx.coroutines.flow.Flow

class ProfileRepository(private val database: AppDatabase) {

    fun observeProfiles(): Flow<List<KeymapProfile>> =
        database.keymapProfileDao().observeProfiles()

    suspend fun createProfile(name: String, packageName: String? = null): Long {
        val cleanName = name.trim().ifEmpty { "Default Profile" }
        return database.keymapProfileDao().insertProfile(
            KeymapProfile(
                name = cleanName,
                packageName = packageName?.trim()?.ifEmpty { null },
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }
}
