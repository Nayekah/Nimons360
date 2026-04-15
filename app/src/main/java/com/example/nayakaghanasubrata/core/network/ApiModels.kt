package com.example.nayakaghanasubrata.core.network

data class ApiEnvelope<T>(
    val data: T,
)

data class LoginRequest(
    val email: String,
    val password: String,
)

data class LoginData(
    val token: String,
    val expiresAt: String,
    val user: UserDto,
)

data class UpdateMeRequest(
    val fullName: String,
)

data class UserDto(
    val id: Int,
    val nim: String,
    val email: String,
    val fullName: String,
)

class SessionExpiredException : Exception("Session expired. Please login again.")
