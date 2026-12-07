package com.mohammedai.lens.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [LensResultEntity::class], version = 1, exportSchema = false)
abstract class LensDatabase : RoomDatabase() {
    abstract fun lensResultDao(): LensResultDao

    companion object {
        @Volatile
        private var INSTANCE: LensDatabase? = null

        fun getInstance(context: Context): LensDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LensDatabase::class.java,
                    "mohammed_ai_lens.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
