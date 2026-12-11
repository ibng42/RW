package com.example.inputmapper.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.inputmapper.data.database.entity.KeymapEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface KeymapDao {

    @Query("SELECT * FROM keymaps ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<KeymapEntity>>

    @Query("SELECT * FROM keymaps WHERE packageName = :packageName ORDER BY updatedAt DESC")
    fun observeForPackage(packageName: String): Flow<List<KeymapEntity>>

    @Query("SELECT * FROM keymaps WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): KeymapEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(keymap: KeymapEntity): Long

    @Update
    suspend fun update(keymap: KeymapEntity)

    @Delete
    suspend fun delete(keymap: KeymapEntity)

    @Query("DELETE FROM keymaps WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM keymaps")
    suspend fun count(): Int
}
