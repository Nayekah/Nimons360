package com.example.nayakaghanasubrata.feature.profile.data

import com.example.nayakaghanasubrata.core.network.ApiClientFactory
import com.example.nayakaghanasubrata.core.network.SessionExpiredException
import com.example.nayakaghanasubrata.core.network.UpdateMeRequest
import com.example.nayakaghanasubrata.core.network.UserDto
import com.example.nayakaghanasubrata.core.session.SessionManager
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException

class ProfileRepository(sessionManager: SessionManager) {

    private val api = ApiClientFactory.createApiService(sessionManager)
    private val sessionManager = sessionManager

    suspend fun getMe(): UserDto {
        return safeAuthedCall {
            api.getMe().data
        }.also { user -> sessionManager.saveUserData(user) }
    }

    suspend fun updateName(newName: String): UserDto {
        return safeAuthedCall {
            api.updateMe(UpdateMeRequest(fullName = newName)).data
        }.also { user -> sessionManager.saveUserData(user) }
    }

    suspend fun uploadProfilePhoto(photoBytes: ByteArray): UserDto {
        val body = photoBytes.toRequestBody("image/jpeg".toMediaType())
        val part = MultipartBody.Part.createFormData(
            name = "photo",
            filename = "profile_photo.jpg",
            body = body,
        )
        return safeAuthedCall {
            api.uploadProfilePhoto(part).data
        }.also { user ->
            sessionManager.saveUserData(user)
            sessionManager.touchUserProfileImageVersion()
        }
    }

    private suspend fun <T> safeAuthedCall(block: suspend () -> T): T {
        try {
            return block()
        } catch (e: HttpException) {
            if (e.code() == 401) {
                sessionManager.clearSession()
                throw SessionExpiredException()
            }
            throw e
        }
    }
}

private suspend fun SessionManager.saveUserData(user: UserDto) {
    saveUserData(
        name = user.fullName,
        email = user.email,
        nim = user.nim,
        profileImageUrl = user.profileImageUrl,
    )
}
