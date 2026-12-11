package com.example.inputmapper.data.repository

import com.example.inputmapper.data.database.dao.GameDao
import com.example.inputmapper.data.database.entity.GameEntity
import kotlinx.coroutines.flow.Flow

class GameRepository(private val gameDao: GameDao) {

    fun observeGames(): Flow<List<GameEntity>> = gameDao.observeAll()

    fun search(query: String): Flow<List<GameEntity>> = gameDao.search(query)

    suspend fun getByPackage(packageName: String): GameEntity? = gameDao.getByPackage(packageName)

    suspend fun addGame(packageName: String, appName: String) {
        val existing = gameDao.getByPackage(packageName)
        if (existing == null) {
            gameDao.insert(
                GameEntity(
                    packageName = packageName,
                    appName = appName,
                    addedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun updateLastUsed(packageName: String) {
        val game = gameDao.getByPackage(packageName) ?: return
        gameDao.update(game.copy(lastUsedAt = System.currentTimeMillis()))
    }

    suspend fun setActiveKeymap(packageName: String, keymapId: Long?) {
        val game = gameDao.getByPackage(packageName) ?: return
        gameDao.update(game.copy(activeKeymapId = keymapId))
    }

    suspend fun removeGame(packageName: String) {
        gameDao.deleteByPackage(packageName)
    }

    suspend fun count(): Int = gameDao.count()
}
