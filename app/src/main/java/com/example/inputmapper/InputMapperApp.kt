package com.example.inputmapper

import android.app.Application
import com.example.inputmapper.data.database.AppDatabase
import com.example.inputmapper.data.preferences.SettingsDataStore
import com.example.inputmapper.data.repository.ProfileRepository

class InputMapperApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }
    val profileRepository: ProfileRepository by lazy { ProfileRepository(database) }
}
