package com.example.nayakaghanasubrata.feature.map.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "marked_locations")
data class MarkedLocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "location_photos")
data class LocationPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val locationId: Long,
    val filePath: String,
)
