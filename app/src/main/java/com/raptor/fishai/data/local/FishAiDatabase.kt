package com.raptor.fishai.data.local

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [AllFishEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FishAiDatabase : RoomDatabase() {

    abstract fun allFishDao(): AllFishDao

    companion object {
        private const val DB_NAME = "fish_ai.db"
        private const val TAG = "FishAiDatabase"

        @Volatile
        private var instance: FishAiDatabase? = null

        fun getInstance(context: Context): FishAiDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FishAiDatabase::class.java,
                    DB_NAME
                ).addCallback(object : RoomDatabase.Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        try {
                            AllFishSeed.seedIfEmpty(context.applicationContext, db)
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to prepopulate allFish", e)
                        }
                    }
                }).build().also { instance = it }
            }
        }
    }
}

