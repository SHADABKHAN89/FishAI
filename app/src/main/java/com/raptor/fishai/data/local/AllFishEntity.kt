package com.raptor.fishai.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "allFish")
data class AllFishEntity(
    @field:PrimaryKey
    @field:ColumnInfo(name = "Fish Id")
    val fishId: Int,
    @field:ColumnInfo(name = "Common Name")
    val commonName: String,
    @field:ColumnInfo(name = "Scientific Name")
    val scientificName: String,
    @field:ColumnInfo(name = "a")
    val a: Float?,
    @field:ColumnInfo(name = "b")
    val b: Float?,
    @field:ColumnInfo(name = "facts")
    val facts: String?
)


