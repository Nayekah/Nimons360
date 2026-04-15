package com.example.nayakaghanasubrata.core.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST

interface ApiService {
    @POST("/api/login")
    suspend fun login(@Body request: LoginRequest): ApiEnvelope<LoginData>

    @GET("/api/me")
    suspend fun getMe(): ApiEnvelope<UserDto>

    @PATCH("/api/me")
    suspend fun updateMe(@Body request: UpdateMeRequest): ApiEnvelope<UserDto>
}
