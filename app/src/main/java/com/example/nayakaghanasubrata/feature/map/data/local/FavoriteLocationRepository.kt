package com.example.nayakaghanasubrata.feature.map.data.local

import android.content.Context
import com.example.nayakaghanasubrata.feature.family.data.local.FamilyLocalDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class FavoriteLocationRepository(context: Context) {
    private val dao = FamilyLocalDatabase.getInstance(context).favoriteLocationDao()

    suspend fun getAll(): List<FavoriteLocationEntity> = withContext(Dispatchers.IO) {
        dao.getAll()
    }

    suspend fun insert(
        criteria: String,
        name: String,
        description: String,
        latitude: Double,
        longitude: Double,
    ): Long = withContext(Dispatchers.IO) {
        dao.insert(
            FavoriteLocationEntity(
                criteria = criteria,
                name = name,
                description = description,
                latitude = latitude,
                longitude = longitude,
            )
        )
    }

    suspend fun update(
        id: Long,
        criteria: String,
        name: String,
        description: String,
        latitude: Double,
        longitude: Double,
    ): Long = withContext(Dispatchers.IO) {
        dao.insert(
            FavoriteLocationEntity(
                id = id,
                criteria = criteria,
                name = name,
                description = description,
                latitude = latitude,
                longitude = longitude,
            )
        )
    }

    suspend fun deleteById(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteById(id)
    }
}