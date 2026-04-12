package com.raptor.fishai.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface RecommendationDao {
    @Query("SELECT * FROM recommendation ORDER BY sortOrder ASC")
    fun getAllForHome(): List<RecommendationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAll(entries: List<RecommendationEntity>)

    @Query("DELETE FROM recommendation")
    fun clearAll()
}

