package com.example.nayakaghanasubrata.feature.livestream.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

data class LiveStreamSession(
    val streamId: String,
    val familyId: Int,
    val hostUserId: String,
    val hostDisplayName: String,
    val startedAtMs: Long,
)

class FakeLivestreamRepository private constructor() : LivestreamRepository {

    private val _activeStreamsByFamily = MutableStateFlow<Map<Int, List<LiveStreamSession>>>(emptyMap())
    override val activeStreamsByFamily: StateFlow<Map<Int, List<LiveStreamSession>>> = _activeStreamsByFamily.asStateFlow()
    private val _lastAccessError = MutableStateFlow<String?>(null)
    override val lastAccessError: StateFlow<String?> = _lastAccessError.asStateFlow()

    @Volatile
    private var seeded = false

    override fun ensureSeedData(familyIds: List<Int>) {
        if (seeded || familyIds.isEmpty()) return

        val sortedIds = familyIds.distinct().sorted()
        val seedMap = mutableMapOf<Int, MutableList<LiveStreamSession>>()

        if (sortedIds.isNotEmpty()) {
            val familyId = sortedIds.first()
            seedMap.getOrPut(familyId) { mutableListOf() }.addAll(
                listOf(
                    createSession(familyId = familyId, hostUserId = "demo-raka", hostDisplayName = "Raka"),
                    createSession(familyId = familyId, hostUserId = "demo-salsa", hostDisplayName = "Salsa"),
                ),
            )
        }

        if (sortedIds.size > 1) {
            val familyId = sortedIds[1]
            seedMap.getOrPut(familyId) { mutableListOf() }.add(
                createSession(familyId = familyId, hostUserId = "demo-dina", hostDisplayName = "Dina"),
            )
        }

        _activeStreamsByFamily.value = seedMap.mapValues { (_, sessions) -> sessions.toList() }
        seeded = true
    }

    override fun startStream(
        familyId: Int,
        hostUserId: String,
        hostDisplayName: String,
    ) {
        _activeStreamsByFamily.update { current ->
            val existing = current[familyId].orEmpty()
            if (existing.any { it.hostUserId == hostUserId }) {
                return@update current
            }

            val updated = current.toMutableMap()
            updated[familyId] = existing + createSession(
                familyId = familyId,
                hostUserId = hostUserId,
                hostDisplayName = hostDisplayName,
            )
            updated
        }
    }

    override fun stopStream(
        familyId: Int,
        hostUserId: String,
    ) {
        _activeStreamsByFamily.update { current ->
            val existing = current[familyId].orEmpty()
            val remaining = existing.filterNot { it.hostUserId == hostUserId }
            if (remaining.size == existing.size) {
                return@update current
            }

            val updated = current.toMutableMap()
            if (remaining.isEmpty()) {
                updated.remove(familyId)
            } else {
                updated[familyId] = remaining
            }
            updated
        }
    }

    override suspend fun requestLivestreamAccess(
        familyId: Int,
        role: LivestreamRole,
        hostUserId: String?,
    ): LivestreamAccessConfig? {
        _lastAccessError.value = null
        val participantName = hostUserId ?: "viewer-${System.currentTimeMillis()}"
        return LivestreamAccessConfig(
            roomName = "family-$familyId",
            participantName = participantName,
            rtcUrl = "",
            token = "",
        )
    }

    private fun createSession(
        familyId: Int,
        hostUserId: String,
        hostDisplayName: String,
    ): LiveStreamSession {
        return LiveStreamSession(
            streamId = "stream-${UUID.randomUUID()}",
            familyId = familyId,
            hostUserId = hostUserId,
            hostDisplayName = hostDisplayName,
            startedAtMs = System.currentTimeMillis(),
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: FakeLivestreamRepository? = null

        fun getInstance(): FakeLivestreamRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: FakeLivestreamRepository().also { INSTANCE = it }
            }
    }
}
