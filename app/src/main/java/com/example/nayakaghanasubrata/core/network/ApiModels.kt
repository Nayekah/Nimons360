package com.example.nayakaghanasubrata.core.network

import com.google.gson.annotations.SerializedName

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

data class DiscoverFamilyMemberDto(
    val fullName: String,
    val email: String,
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

data class DiscoverFamilyDto(
    val id: Int,
    val name: String,
    val iconUrl: String,
    val createdAt: String,
    val members: List<DiscoverFamilyMemberDto>,
)

data class JoinFamilyResultDto(
    val joined: Boolean,
)

data class LeaveFamilyResultDto(
    val left: Boolean,
)

data class StartLivestreamRequest(
    val hostUserId: Int? = null,
)

data class StopLivestreamRequest(
    val hostUserId: Int? = null,
)

data class LivestreamSessionDto(
    val streamId: String,
    val familyId: Int,
    val hostUserId: String,
    val hostDisplayName: String,
    val startedAtMs: Long,
    val stoppedAtMs: Long? = null,
    val isActive: Boolean? = null,
)

data class LivestreamTokenRequest(
    val role: String,
    val hostUserId: Int? = null,
)

data class LivestreamTokenDto(
    @SerializedName(value = "roomName", alternate = ["room", "channelName"])
    val roomName: String,
    val participantName: String,
    @SerializedName(value = "rtcUrl", alternate = ["livekitUrl", "serverUrl", "wsUrl", "url"])
    val rtcUrl: String,
    @SerializedName(value = "token", alternate = ["participantToken", "accessToken", "livekitToken"])
    val token: String,
    val role: String? = null,
    val provider: String? = null,
    val expiresAtEpochSeconds: Long? = null,
)

class SessionExpiredException : Exception("Session expired. Please login again.")
