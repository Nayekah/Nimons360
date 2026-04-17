package com.example.nayakaghanasubrata.feature.family.data.local

import android.content.Context

class PinnedFamilyRepository(context: Context) {
    private val dao = FamilyLocalDatabase.getInstance(context).pinnedFamilyDao()

    suspend fun getPinnedFamilyIds(): Set<Int> = dao.getPinnedFamilyIds().toSet()

    suspend fun setPinned(familyId: Int, pinned: Boolean) {
        if (pinned) {
            dao.insertPinnedFamily(PinnedFamilyEntity(familyId = familyId))
        } else {
            dao.deletePinnedFamily(familyId)
        }
    }
}
