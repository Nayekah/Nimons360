package com.example.nayakaghanasubrata.feature.map.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface LocationHistoryDao {
    @Query("SELECT * FROM location_history ORDER BY recordedAtMillis ASC")
    suspend fun getAll(): List<LocationHistoryEntity>

    @Query("SELECT * FROM location_history ORDER BY recordedAtMillis DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<LocationHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: LocationHistoryEntity): Long

    @Query("DELETE FROM location_history")
    suspend fun clear()
}
