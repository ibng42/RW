package com.example.inputmapper.data.repository

import com.example.inputmapper.data.database.dao.KeymapDao
import com.example.inputmapper.data.database.entity.KeymapEntity
import kotlinx.coroutines.flow.Flow

class KeymapRepository(private val keymapDao: KeymapDao) {

    fun observeAll(): Flow<List<KeymapEntity>> = keymapDao.observeAll()

    fun observeForPackage(packageName: String): Flow<List<KeymapEntity>> =
        keymapDao.observeForPackage(packageName)

    suspend fun getById(id: Long): KeymapEntity? = keymapDao.getById(id)

    suspend fun getDefaultGlobal(): KeymapEntity? = keymapDao.getDefaultGlobal()

    suspend fun create(name: String, packageName: String? = null, jsonContent: String = "{}"): Long {
        return keymapDao.insert(
            KeymapEntity(
                name = name,
                packageName = packageName,
                jsonContent = jsonContent,
                version = 1
            )
        )
    }

    suspend fun update(keymap: KeymapEntity) {
        keymapDao.update(keymap.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun rename(id: Long, newName: String) {
        val km = keymapDao.getById(id) ?: return
        keymapDao.update(km.copy(name = newName, updatedAt = System.currentTimeMillis()))
    }

    suspend fun duplicate(id: Long, newName: String): Long? {
        val source = keymapDao.getById(id) ?: return null
        return keymapDao.insert(
            source.copy(
                id = 0,
                name = newName,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                isDefault = false
            )
        )
    }

    suspend fun delete(id: Long) {
        keymapDao.deleteById(id)
    }

    suspend fun replaceAll(keymaps: List<KeymapEntity>) = keymapDao.replaceAll(keymaps)

    suspend fun count(): Int = keymapDao.count()
}
