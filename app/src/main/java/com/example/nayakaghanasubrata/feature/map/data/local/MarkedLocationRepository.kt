package com.example.nayakaghanasubrata.feature.map.data.local

import android.content.Context
import com.example.nayakaghanasubrata.feature.family.data.local.FamilyLocalDatabase
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class MarkedLocationRepository(context: Context) {
    private val dao = FamilyLocalDatabase.getInstance(context).markedLocationDao()

    fun getAllLocations(): Flow<List<MarkedLocationEntity>> = dao.getAllLocations()

    suspend fun getPhotosForLocation(locationId: Long): List<LocationPhotoEntity> = withContext(Dispatchers.IO) {
        dao.getPhotosForLocation(locationId)
    }

    suspend fun insertLocation(
        name: String,
        description: String,
        latitude: Double,
        longitude: Double,
        photoPaths: List<String>,
    ): Long = withContext(Dispatchers.IO) {
        val locationId = dao.insertLocation(
            MarkedLocationEntity(
                name = name,
                description = description,
                latitude = latitude,
                longitude = longitude,
            )
        )
        photoPaths.distinct().forEach { path ->
            dao.insertPhoto(LocationPhotoEntity(locationId = locationId, filePath = path))
        }
        locationId
    }

    suspend fun updateLocation(location: MarkedLocationEntity, photoPaths: List<String>) = withContext(Dispatchers.IO) {
        val oldPhotos = dao.getPhotosForLocation(location.id)
        val newPaths = photoPaths.distinct()
        val removedPaths = oldPhotos.map { it.filePath }.toSet() - newPaths.toSet()

        dao.updateLocation(location)
        dao.deletePhotosForLocation(location.id)
        newPaths.forEach { path ->
            dao.insertPhoto(LocationPhotoEntity(locationId = location.id, filePath = path))
        }
        removedPaths.forEach { path -> File(path).delete() }
    }

    suspend fun deleteLocation(location: MarkedLocationEntity) = withContext(Dispatchers.IO) {
        val photos = dao.getPhotosForLocation(location.id)
        photos.forEach { photo -> File(photo.filePath).delete() }
        dao.deletePhotosForLocation(location.id)
        dao.deleteLocation(location)
    }
}
