package com.example.nayakaghanasubrata.data

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class UserRepository(private val sessionManager: SessionManager) {

    private val api: ApiService = Retrofit.Builder()
        .baseUrl("https://mad.labpro.hmif.dev")
        .addConverterFactory(GsonConverterFactory.create())
        .client(createHttpClient())
        .build()
        .create(ApiService::class.java)

    suspend fun login(email: String, password: String): UserDto {
        val response = api.login(LoginRequest(email = email, password = password))
        sessionManager.saveToken(response.data.token)
        return response.data.user
    }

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

    suspend fun logout() {
        sessionManager.clearSession()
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

    private fun createHttpClient(): OkHttpClient {
        val authInterceptor = Interceptor { chain ->
            val currentToken = runBlocking { sessionManager.getTokenOnce() }
            val request = chain.request().newBuilder().apply {
                if (!currentToken.isNullOrBlank()) {
                    addHeader("Authorization", "Bearer $currentToken")
                }
            }.build()
            chain.proceed(request)
        }

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .build()
    }
}
