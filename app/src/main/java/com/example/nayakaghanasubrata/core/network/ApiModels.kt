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

data class SubscribeDeviceTokenRequest(
    val fcmToken: String,
)

data class SendFamilyNotificationRequest(
    val familyId: Int,
    val message: String,
)

data class SendGreetingRequest(
    val familyId: Int,
    val targetUserId: Int,
    val message: String,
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
    val profileImageUrl: String? = null,
)

data class FamilyMemberDto(
    val id: Int? = null,
    val fullName: String,
    val email: String,
    val joinedAt: String? = null,
    val profileImageUrl: String? = null,
)

data class DiscoverFamilyMemberDto(
    val fullName: String,
    val email: String,
    val profileImageUrl: String? = null,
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

data class SubscriptionResultDto(
    val subscribed: Boolean? = null,
    val unsubscribed: Boolean? = null,
)

data class NotificationSendResultDto(
    val sent: Boolean? = null,
    val delivered: Boolean? = null,
)

class SessionExpiredException : Exception("Session expired. Please login again.")
