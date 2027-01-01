package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [StackRecordEntity::class], version = 1, exportSchema = false)
abstract class AetherDatabase : RoomDatabase() {
    abstract fun stackRecordDao(): StackRecordDao

    companion object {
        @Volatile
        private var INSTANCE: AetherDatabase? = null

        fun getInstance(context: Context): AetherDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AetherDatabase::class.java,
                    "aetherstack.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
