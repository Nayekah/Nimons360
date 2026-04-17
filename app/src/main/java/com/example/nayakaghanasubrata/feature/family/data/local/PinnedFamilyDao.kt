package com.example.nayakaghanasubrata.feature.family.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PinnedFamilyDao {
    @Query("SELECT familyId FROM pinned_families")
    suspend fun getPinnedFamilyIds(): List<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPinnedFamily(entity: PinnedFamilyEntity)

    @Query("DELETE FROM pinned_families WHERE familyId = :familyId")
    suspend fun deletePinnedFamily(familyId: Int)
}
