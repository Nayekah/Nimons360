package com.example.nayakaghanasubrata.feature.map.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_locations")
data class FavoriteLocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val criteria: String,
    val name: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
)