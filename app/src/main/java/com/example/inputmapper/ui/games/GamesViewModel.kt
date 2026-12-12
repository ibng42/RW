package com.example.inputmapper.ui.games

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.inputmapper.InputMapperApp
import com.example.inputmapper.data.database.entity.GameEntity
import com.example.inputmapper.data.database.entity.KeymapEntity
import com.example.inputmapper.mapping.KeymapJson
import com.example.inputmapper.mapping.zones.KeymapDocument
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GamesViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as InputMapperApp
    private val gameRepo = app.gameRepository
    private val keymapRepo = app.keymapRepository

    val games: StateFlow<List<GameEntity>> = gameRepo.observeGames()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val keymaps: StateFlow<List<KeymapEntity>> = keymapRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addGame(packageName: String, appName: String) = viewModelScope.launch {
        gameRepo.addGame(packageName, appName)
    }

    fun assignKeymap(packageName: String, keymapId: Long?) = viewModelScope.launch {
        gameRepo.setActiveKeymap(packageName, keymapId)
    }

    fun createGameProfile(game: GameEntity) = viewModelScope.launch {
        val doc = KeymapDocument(name = "${game.appName} Profile", packageName = game.packageName)
        val json = KeymapJson.toJson(doc)
        val id = keymapRepo.create(doc.name, game.packageName, json)
        gameRepo.setActiveKeymap(game.packageName, id)
    }

    fun removeGame(packageName: String) = viewModelScope.launch {
        gameRepo.removeGame(packageName)
    }
}
