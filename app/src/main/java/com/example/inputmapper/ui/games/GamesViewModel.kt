package com.example.inputmapper.ui.games

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.inputmapper.InputMapperApp
import com.example.inputmapper.data.database.entity.GameEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class GamesViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as InputMapperApp).gameRepository

    val games: StateFlow<List<GameEntity>> = repo.observeGames()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
