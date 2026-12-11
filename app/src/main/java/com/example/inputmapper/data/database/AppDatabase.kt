package com.example.inputmapper.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        KeymapProfile::class,
        TrackedGame::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun keymapProfileDao(): KeymapProfileDao
    abstract fun trackedGameDao(): TrackedGameDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "inputmapper_stage1.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
