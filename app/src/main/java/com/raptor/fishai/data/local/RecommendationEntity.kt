package com.raptor.fishai.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recommendation")
data class RecommendationEntity(
    @field:PrimaryKey
    @field:ColumnInfo(name = "type")
    val type: String,
    @field:ColumnInfo(name = "title")
    val title: String,
    @field:ColumnInfo(name = "subtitle")
    val subtitle: String,
    @field:ColumnInfo(name = "latitude")
    val latitude: Double,
    @field:ColumnInfo(name = "longitude")
    val longitude: Double,
    @field:ColumnInfo(name = "score")
    val score: Float,
    @field:ColumnInfo(name = "sourceCatchCount")
    val sourceCatchCount: Int,
    @field:ColumnInfo(name = "sortOrder")
    val sortOrder: Int,
    @field:ColumnInfo(name = "generatedAt")
    val generatedAt: Long
)

