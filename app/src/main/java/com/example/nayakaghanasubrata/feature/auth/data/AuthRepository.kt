package com.example.nayakaghanasubrata.feature.auth.data

import com.example.nayakaghanasubrata.core.network.ApiClientFactory
import com.example.nayakaghanasubrata.core.network.LoginRequest
import com.example.nayakaghanasubrata.core.network.UserDto
import com.example.nayakaghanasubrata.core.session.SessionManager

class AuthRepository(private val sessionManager: SessionManager) {

    private val api = ApiClientFactory.createApiService(sessionManager)

    suspend fun login(email: String, password: String): UserDto {
        val response = api.login(LoginRequest(email = email, password = password))
        sessionManager.saveSession(
            token = response.data.token,
            expiresAt = response.data.expiresAt,
        )
        sessionManager.saveUserData(
            name = response.data.user.fullName,
            email = response.data.user.email,
            nim = response.data.user.nim,
            profileImageUrl = response.data.user.profileImageUrl,
        )
        return response.data.user
    }

    suspend fun logout() {
        sessionManager.clearSession()
    }
}
