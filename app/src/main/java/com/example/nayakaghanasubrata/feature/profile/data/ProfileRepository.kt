package com.example.nayakaghanasubrata.feature.profile.data

import com.example.nayakaghanasubrata.core.network.ApiClientFactory
import com.example.nayakaghanasubrata.core.network.SessionExpiredException
import com.example.nayakaghanasubrata.core.network.UpdateMeRequest
import com.example.nayakaghanasubrata.core.network.UserDto
import com.example.nayakaghanasubrata.core.session.SessionManager
import retrofit2.HttpException

class ProfileRepository(sessionManager: SessionManager) {

    private val api = ApiClientFactory.createApiService(sessionManager)
    private val sessionManager = sessionManager

    suspend fun getMe(): UserDto {
        return safeAuthedCall {
            api.getMe().data
        }
    }

    suspend fun updateName(newName: String): UserDto {
        return safeAuthedCall {
            api.updateMe(UpdateMeRequest(fullName = newName)).data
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
