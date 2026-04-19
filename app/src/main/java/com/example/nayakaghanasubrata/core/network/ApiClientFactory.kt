package com.example.nayakaghanasubrata.core.network

import com.example.nayakaghanasubrata.core.session.SessionManager
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClientFactory {

    private const val DEFAULT_BASE_URL = "https://mad.adharidwan.com"

    fun createApiService(
        sessionManager: SessionManager,
        baseUrl: String = DEFAULT_BASE_URL,
    ): ApiService {
        return Retrofit.Builder()
            .baseUrl(normalizeBaseUrl(baseUrl))
            .addConverterFactory(GsonConverterFactory.create())
            .client(createHttpClient(sessionManager))
            .build()
            .create(ApiService::class.java)
    }

    private fun normalizeBaseUrl(baseUrl: String): String {
        return if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/"
    }

    private fun createHttpClient(sessionManager: SessionManager): OkHttpClient {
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
