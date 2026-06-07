package com.example.nayakaghanasubrata.core.network

import com.example.nayakaghanasubrata.core.session.SessionManager
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClientFactory {

    private const val BASE_URL = "https://mad.labpro.hmif.dev"

    fun createApiService(sessionManager: SessionManager): ApiService {
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .client(createHttpClient(sessionManager))
            .build()
            .create(ApiService::class.java)
    }

    private fun createHttpClient(sessionManager: SessionManager): OkHttpClient {
        val authInterceptor = Interceptor { chain ->
            val currentToken = runBlocking { sessionManager.getValidTokenOrNull() }
            val request = chain.request().newBuilder().apply {
                if (!currentToken.isNullOrBlank()) {
                    addHeader("Authorization", "Bearer $currentToken")
                }
            }.build()
            chain.proceed(request)
        }

        val logging = HttpLoggingInterceptor().apply {
            level = if (com.example.nayakaghanasubrata.BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .build()
    }
}
