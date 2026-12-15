package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        VideoProgressEntity::class,
        NetworkStreamEntity::class,
        HiddenFolderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class VibeDatabase : RoomDatabase() {
    abstract fun videoProgressDao(): VideoProgressDao
    abstract fun networkStreamDao(): NetworkStreamDao
    abstract fun hiddenFolderDao(): HiddenFolderDao

    companion object {
        @Volatile
        private var INSTANCE: VibeDatabase? = null

        fun getInstance(context: Context): VibeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VibeDatabase::class.java,
                    "vibe_player_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
