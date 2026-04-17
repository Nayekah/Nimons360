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

    data class CreateFamilyRequest(
        val name: String,
        val iconUrl: String,
    )

    data class JoinFamilyRequest(
        val familyId: Int,
        val familyCode: String,
    )

    data class LeaveFamilyRequest(
        val familyId: Int,
    )

    data class FamilySummaryDto(
        val id: Int,
        val name: String,
        val iconUrl: String,
    )

    data class UserDto(
        val id: Int,
        val nim: String,
        val email: String,
        val fullName: String,
    )

    data class FamilyMemberDto(
        val id: Int? = null,
        val fullName: String,
        val email: String,
        val joinedAt: String? = null,
    )

    data class FamilyDetailDto(
        val id: Int,
        val name: String,
        val iconUrl: String,
        val isMember: Boolean,
        val familyCode: String? = null,
        val createdAt: String,
        val updatedAt: String,
        val members: List<FamilyMemberDto>,
    )

    data class MyFamilyDto(
        val id: Int,
        val name: String,
        val iconUrl: String,
        val familyCode: String,
        val createdAt: String,
        val updatedAt: String,
        val members: List<FamilyMemberDto>,
    )

    data class JoinFamilyResultDto(
        val joined: Boolean,
    )

    data class LeaveFamilyResultDto(
        val left: Boolean,
    )

    class SessionExpiredException : Exception("Session expired. Please login again.")
