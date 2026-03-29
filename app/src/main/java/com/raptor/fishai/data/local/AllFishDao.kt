package com.raptor.fishai.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface AllFishDao {
    @Query("SELECT * FROM allFish ORDER BY `Fish Id` ASC")
    fun getAll(): List<AllFishEntity>

    @Query("SELECT * FROM allFish WHERE `Fish Id` = :fishId LIMIT 1")
    fun getByFishId(fishId: Int): AllFishEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAll(entries: List<AllFishEntity>)
}

