package com.example.inputmapper.data.repository

import com.example.inputmapper.data.database.dao.MacroDao
import com.example.inputmapper.data.database.entity.MacroEntity
import com.example.inputmapper.domain.macro.MacroSequence
import com.example.inputmapper.domain.macro.MacroSequenceCodec
import kotlinx.coroutines.flow.Flow

class MacroRepository(private val dao: MacroDao) {
    fun observeAll(): Flow<List<MacroEntity>> = dao.observeAll()

    suspend fun getAllOnce(): List<MacroEntity> = dao.getAllOnce()

    suspend fun save(sequence: MacroSequence, id: Long = 0L) {
        val json = MacroSequenceCodec.encode(sequence)
        val now = System.currentTimeMillis()
        val entity = MacroEntity(
            id = id,
            name = sequence.name.trim(),
            stepsJson = json,
            enabled = sequence.enabled,
            createdAt = now,
            updatedAt = now
        )
        dao.insert(entity)
    }

    suspend fun delete(id: Long) = dao.deleteById(id)
}
