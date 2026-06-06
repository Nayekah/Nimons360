package com.example.nayakaghanasubrata.feature.map.data.local

import android.content.Context
import android.location.Location
import com.example.nayakaghanasubrata.feature.family.data.local.FamilyLocalDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocationHistoryRepository(context: Context) {
    private val dao = FamilyLocalDatabase.getInstance(context).locationHistoryDao()

    suspend fun getAll(): List<LocationHistoryEntity> = withContext(Dispatchers.IO) {
        dao.getAll()
    }

    suspend fun getRecent(limit: Int = 10): List<LocationHistoryEntity> = withContext(Dispatchers.IO) {
        dao.getRecent(limit)
    }

    suspend fun recordLocation(latitude: Double, longitude: Double, recordedAtMillis: Long) {
        withContext(Dispatchers.IO) {
            val recent = dao.getRecent(1).firstOrNull()
            if (recent != null) {
                val distance = FloatArray(1)
                Location.distanceBetween(
                    recent.latitude,
                    recent.longitude,
                    latitude,
                    longitude,
                    distance,
                )
                val withinThirtySeconds = recordedAtMillis - recent.recordedAtMillis < 30_000L
                if (withinThirtySeconds && distance.firstOrNull() ?: 0f < 10f) {
                    return@withContext
                }
            }
            dao.insert(
                LocationHistoryEntity(
                    latitude = latitude,
                    longitude = longitude,
                    recordedAtMillis = recordedAtMillis,
                ),
            )
        }
    }
}
