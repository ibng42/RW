package com.example.inputmapper.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "games")
data class GameEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val isFavorite: Boolean = false,
    val lastUsedAt: Long = 0L,
    val activeKeymapId: Long? = null,
    val addedAt: Long = System.currentTimeMillis()
)
