package com.example.nayakaghanasubrata.feature.family.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PinnedFamilyRepository(context: Context) {
    private val dao = FamilyLocalDatabase.getInstance(context).pinnedFamilyDao()

    suspend fun getPinnedFamilyIds(): Set<Int> = withContext(Dispatchers.IO) {
        dao.getPinnedFamilyIds().toSet()
    }

    suspend fun setPinned(familyId: Int, pinned: Boolean) {
        withContext(Dispatchers.IO) {
            if (pinned) {
                dao.insertPinnedFamily(PinnedFamilyEntity(familyId = familyId))
            } else {
                dao.deletePinnedFamily(familyId)
            }
        }
    }
}
