package com.example.nayakaghanasubrata.feature.family.data

import com.example.nayakaghanasubrata.core.network.ApiClientFactory
import com.example.nayakaghanasubrata.core.network.CreateFamilyRequest
import com.example.nayakaghanasubrata.core.network.FamilyDetailDto
import com.example.nayakaghanasubrata.core.network.FamilySummaryDto
import com.example.nayakaghanasubrata.core.network.MyFamilyDto
import com.example.nayakaghanasubrata.core.network.SessionExpiredException
import com.example.nayakaghanasubrata.core.session.SessionManager
import retrofit2.HttpException

class FamilyRepository(sessionManager: SessionManager) {

    private val api = ApiClientFactory.createApiService(sessionManager)
    private val sessionManager = sessionManager

    suspend fun createFamily(name: String, iconUrl: String): FamilyDetailDto {
        return safeAuthedCall {
            api.createFamily(CreateFamilyRequest(name = name, iconUrl = iconUrl)).data
        }
    }

    suspend fun getAllFamilies(): List<FamilySummaryDto> {
        return safeAuthedCall {
            api.getAllFamilies().data
        }
    }

    suspend fun getMyFamilies(): List<MyFamilyDto> {
        return safeAuthedCall {
            api.getMyFamilies().data
        }
    }

    suspend fun getFamilyDetail(familyId: Int): FamilyDetailDto {
        return safeAuthedCall {
            api.getFamilyDetail(familyId).data
        }
    }

    private suspend fun <T> safeAuthedCall(block: suspend () -> T): T {
        try {
            return block()
        } catch (e: HttpException) {
            if (e.code() == 409 || e.code() == 401) {
                sessionManager.clearSession()
                throw SessionExpiredException()
            }
            throw e
        }
    }
}
