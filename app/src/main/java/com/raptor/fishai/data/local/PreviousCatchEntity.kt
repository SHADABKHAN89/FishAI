package com.raptor.fishai.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "previousCatch",
    foreignKeys = [
        ForeignKey(
            entity = AllFishEntity::class,
            parentColumns = ["Fish Id"],
            childColumns = ["Fish Id"],
            onDelete = ForeignKey.NO_ACTION,
            onUpdate = ForeignKey.NO_ACTION
        )
    ],
    indices = [Index(value = ["Fish Id"])]
)
data class PreviousCatchEntity(
    @field:PrimaryKey(autoGenerate = true)
    @field:ColumnInfo(name = "Catch Id")
    val catchId: Int = 0,
    @field:ColumnInfo(name = "Fish Id")
    val fishId: Int,
    @field:ColumnInfo(name = "Time & Date Created")
    val timeDateCreated: Long,
    @field:ColumnInfo(name = "Time & Date Modified")
    val timeDateModified: Long,
    @field:ColumnInfo(name = "Location Name")
    val locationName: String? = null,
    @field:ColumnInfo(name = "Folder Location")
    val folderLocation: String? = null,
    @field:ColumnInfo(name = "Classification Image Location")
    val classificationImageLocation: String? = null,
    @field:ColumnInfo(name = "Freshness Image Location")
    val freshnessImageLocation: String? = null,
    @field:ColumnInfo(name = "Latitude")
    val latitude: Float? = null,
    @field:ColumnInfo(name = "Longitude")
    val longitude: Float? = null,
    @field:ColumnInfo(name = "Freshness Score")
    val freshnessScore: Float? = null,
    @field:ColumnInfo(name = "AI Confidence")
    val aiConfidence: Float? = null,
    @field:ColumnInfo(name = "Length")
    val length: Float? = null,
    @field:ColumnInfo(name = "Weight")
    val weight: Float? = null,
    @field:ColumnInfo(name = "Note")
    val note: String? = null
)

