package com.ibng.typemaster.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TestSessionEntity::class, LessonProgressEntity::class],
    version = 1,
    exportSchema = false
)
abstract class TypeMasterDatabase : RoomDatabase() {
    abstract fun typeMasterDao(): TypeMasterDao

    companion object {
        @Volatile private var INSTANCE: TypeMasterDatabase? = null

        fun getInstance(context: Context): TypeMasterDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TypeMasterDatabase::class.java,
                    "typemaster.db"
                ).build().also { INSTANCE = it }
            }
    }
}
