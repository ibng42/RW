package com.example.inputmapper

import android.app.Application
import com.example.inputmapper.data.database.AppDatabase
import com.example.inputmapper.data.preferences.SettingsDataStore
import com.example.inputmapper.data.repository.GameRepository
import com.example.inputmapper.data.repository.KeymapRepository
import com.example.inputmapper.data.repository.MacroRepository
import com.example.inputmapper.input.DeviceMonitor
import com.example.inputmapper.input.InputEventHub

class InputMapperApp : Application() {

    val database by lazy { AppDatabase.getInstance(this) }
    val settingsDataStore by lazy { SettingsDataStore(this) }
    val gameRepository by lazy { GameRepository(database.gameDao()) }
    val keymapRepository by lazy { KeymapRepository(database.keymapDao()) }
    val macroRepository by lazy { MacroRepository(database.macroDao()) }
    val deviceMonitor by lazy { DeviceMonitor.getInstance(this) }
    val inputEventHub by lazy { InputEventHub.getInstance() }

    override fun onCreate() {
        super.onCreate()
        instance = this
        // Start peripheral monitoring early
        deviceMonitor.start()
    }

    companion object {
        lateinit var instance: InputMapperApp
            private set
    }
}
