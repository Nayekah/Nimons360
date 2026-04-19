package com.example.nayakaghanasubrata.core.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface ApiService {
    @POST("/api/login")
    suspend fun login(@Body request: LoginRequest): ApiEnvelope<LoginData>

    @GET("/api/me")
    suspend fun getMe(): ApiEnvelope<UserDto>

    @PATCH("/api/me")
    suspend fun updateMe(@Body request: UpdateMeRequest): ApiEnvelope<UserDto>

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

    @GET("/api/families/{familyId}/livestreams")
    suspend fun getFamilyLivestreams(@Path("familyId") familyId: Int): ApiEnvelope<List<LivestreamSessionDto>>

    @POST("/api/families/{familyId}/livestreams/start")
    suspend fun startFamilyLivestream(
        @Path("familyId") familyId: Int,
        @Body request: StartLivestreamRequest,
    ): ApiEnvelope<LivestreamSessionDto>

    @POST("/api/families/{familyId}/livestreams/stop")
    suspend fun stopFamilyLivestream(
        @Path("familyId") familyId: Int,
        @Body request: StopLivestreamRequest,
    ): ApiEnvelope<LivestreamSessionDto>

    @POST("/api/families/{familyId}/livestreams/token")
    suspend fun requestLivestreamToken(
        @Path("familyId") familyId: Int,
        @Body request: LivestreamTokenRequest,
    ): ApiEnvelope<LivestreamTokenDto>
}
