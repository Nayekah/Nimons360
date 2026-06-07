package com.example.nayakaghanasubrata.feature.map.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MarkedLocationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocation(location: MarkedLocationEntity): Long

    @Query("SELECT * FROM marked_locations ORDER BY createdAt DESC")
    fun getAllLocations(): Flow<List<MarkedLocationEntity>>

    @Query("SELECT * FROM marked_locations WHERE id = :id LIMIT 1")
    suspend fun getLocationById(id: Long): MarkedLocationEntity?

    @Update
    suspend fun updateLocation(location: MarkedLocationEntity)

    @Delete
    suspend fun deleteLocation(location: MarkedLocationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: LocationPhotoEntity): Long

    @Query("SELECT * FROM location_photos WHERE locationId = :locationId ORDER BY id ASC")
    suspend fun getPhotosForLocation(locationId: Long): List<LocationPhotoEntity>

    @Query("DELETE FROM location_photos WHERE locationId = :locationId")
    suspend fun deletePhotosForLocation(locationId: Long)
}
