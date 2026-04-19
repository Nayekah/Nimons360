package com.example.nayakaghanasubrata.feature.livestream.data

import kotlinx.coroutines.flow.StateFlow

interface LivestreamRepository {
    val activeStreamsByFamily: StateFlow<Map<Int, List<LiveStreamSession>>>
    val lastAccessError: StateFlow<String?>

    fun ensureSeedData(familyIds: List<Int>)

    fun startStream(
        familyId: Int,
        hostUserId: String,
        hostDisplayName: String,
    )

    fun stopStream(
        familyId: Int,
        hostUserId: String,
    )

    suspend fun requestLivestreamAccess(
        familyId: Int,
        role: LivestreamRole,
        hostUserId: String? = null,
    ): LivestreamAccessConfig?
}

enum class LivestreamRole {
    HOST,
    VIEWER,
}

data class LivestreamAccessConfig(
    val roomName: String,
    val participantName: String,
    val rtcUrl: String,
    val token: String,
    val role: String? = null,
    val provider: String? = null,
    val expiresAtEpochSeconds: Long? = null,
)
