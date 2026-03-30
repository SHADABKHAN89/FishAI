package com.raptor.fishai.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PreviousCatchDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(entry: PreviousCatchEntity): Long

    @Query("SELECT * FROM previousCatch ORDER BY `Time & Date Created` DESC")
    fun getAll(): List<PreviousCatchEntity>

    @Query(
        "SELECT * FROM previousCatch WHERE `Latitude` IS NOT NULL AND `Longitude` IS NOT NULL ORDER BY `Time & Date Created` DESC"
    )
    fun getAllWithCoordinates(): List<PreviousCatchEntity>

    @Query("DELETE FROM previousCatch WHERE `Catch Id` = :catchId")
    fun deleteByCatchId(catchId: Int): Int
}

