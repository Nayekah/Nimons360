package com.example.nayakaghanasubrata.core.network

import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

interface ApiService {
    @POST("/api/login")
    suspend fun login(@Body request: LoginRequest): ApiEnvelope<LoginData>

    @GET("/api/me")
    suspend fun getMe(): ApiEnvelope<UserDto>

    @PATCH("/api/me")
    suspend fun updateMe(@Body request: UpdateMeRequest): ApiEnvelope<UserDto>

    @Multipart
    @POST("/api/me/photo")
    suspend fun uploadProfilePhoto(@Part photo: MultipartBody.Part): ApiEnvelope<UserDto>

    @POST("/api/notifications/subscribe")
    suspend fun subscribeDeviceToken(@Body request: SubscribeDeviceTokenRequest): ApiEnvelope<SubscriptionResultDto>

    @POST("/api/notifications/unsubscribe")
    suspend fun unsubscribeDeviceToken(): ApiEnvelope<SubscriptionResultDto>

    @POST("/api/notifications/send")
    suspend fun sendFamilyNotification(@Body request: SendFamilyNotificationRequest): ApiEnvelope<NotificationSendResultDto>

    @POST("/api/notifications/greeting")
    suspend fun sendGreeting(@Body request: SendGreetingRequest): ApiEnvelope<NotificationSendResultDto>

    @POST("/api/families")
    suspend fun createFamily(@Body request: CreateFamilyRequest): ApiEnvelope<FamilyDetailDto>

    @GET("/api/families")
    suspend fun getAllFamilies(): ApiEnvelope<List<FamilySummaryDto>>

    @GET("/api/me/families")
    suspend fun getMyFamilies(): ApiEnvelope<List<MyFamilyDto>>

    @GET("/api/families/discover")
    suspend fun getDiscoverFamilies(): ApiEnvelope<List<DiscoverFamilyDto>>

    @POST("/api/families/join")
    suspend fun joinFamily(@Body request: JoinFamilyRequest): ApiEnvelope<JoinFamilyResultDto>

    @POST("/api/families/leave")
    suspend fun leaveFamily(@Body request: LeaveFamilyRequest): ApiEnvelope<LeaveFamilyResultDto>

    @GET("/api/families/{familyId}")
    suspend fun getFamilyDetail(@Path("familyId") familyId: Int): ApiEnvelope<FamilyDetailDto>
}
