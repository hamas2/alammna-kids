package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        WatchProgressEntity::class,
        DownloadEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AlammnaDatabase : RoomDatabase() {
    abstract fun alammnaDao(): AlammnaDao

    companion object {
        @Volatile
        private var instance: AlammnaDatabase? = null

        fun getInstance(context: Context): AlammnaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AlammnaDatabase::class.java,
                    "alammna_kids.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
