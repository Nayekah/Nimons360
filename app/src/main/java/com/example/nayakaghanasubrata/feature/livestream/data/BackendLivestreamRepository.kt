package com.example.nayakaghanasubrata.feature.livestream.data

import com.example.nayakaghanasubrata.core.network.ApiClientFactory
import com.example.nayakaghanasubrata.core.network.LivestreamSessionDto
import com.example.nayakaghanasubrata.core.network.LivestreamTokenRequest
import com.example.nayakaghanasubrata.core.network.StartLivestreamRequest
import com.example.nayakaghanasubrata.core.network.StopLivestreamRequest
import com.example.nayakaghanasubrata.core.session.SessionManager
import retrofit2.HttpException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class BackendLivestreamRepository(
    sessionManager: SessionManager,
    livestreamBaseUrl: String,
) : LivestreamRepository {

    private val api = ApiClientFactory.createApiService(
        sessionManager = sessionManager,
        baseUrl = livestreamBaseUrl,
    )
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _activeStreamsByFamily = MutableStateFlow<Map<Int, List<LiveStreamSession>>>(emptyMap())
    override val activeStreamsByFamily: StateFlow<Map<Int, List<LiveStreamSession>>> =
        _activeStreamsByFamily.asStateFlow()
    private val _lastAccessError = MutableStateFlow<String?>(null)
    override val lastAccessError: StateFlow<String?> = _lastAccessError.asStateFlow()

    override fun ensureSeedData(familyIds: List<Int>) {
        if (familyIds.isEmpty()) return

        scope.launch {
            val refreshed = mutableMapOf<Int, List<LiveStreamSession>>()
            familyIds.distinct().forEach { familyId ->
                runCatching {
                    api.getFamilyLivestreams(familyId).data
                }.onSuccess { sessions ->
                    val activeSessions = sessions.mapNotNull { it.toDomainIfActive() }
                    if (activeSessions.isNotEmpty()) {
                        refreshed[familyId] = activeSessions
                    }
                }
            }

            if (refreshed.isNotEmpty()) {
                _activeStreamsByFamily.update { current ->
                    current.toMutableMap().apply {
                        familyIds.forEach { remove(it) }
                        putAll(refreshed)
                    }
                }
            }
        }
    }

    override fun startStream(
        familyId: Int,
        hostUserId: String,
        hostDisplayName: String,
    ) {
        val optimisticSession = LiveStreamSession(
            streamId = "local-${UUID.randomUUID()}",
            familyId = familyId,
            hostUserId = hostUserId,
            hostDisplayName = hostDisplayName,
            startedAtMs = System.currentTimeMillis(),
        )

        _activeStreamsByFamily.update { current ->
            val existing = current[familyId].orEmpty()
            if (existing.any { it.hostUserId == hostUserId }) {
                current
            } else {
                current.toMutableMap().apply {
                    put(familyId, existing + optimisticSession)
                }
            }
        }

        scope.launch {
            runCatching {
                api.startFamilyLivestream(
                    familyId = familyId,
                    // Backend validates host against JWT; omit hostUserId from client to avoid mismatch.
                    request = StartLivestreamRequest(),
                ).data
            }.onSuccess { remoteSession ->
                _activeStreamsByFamily.update { current ->
                    val existing = current[familyId].orEmpty().filterNot { it.hostUserId == hostUserId }
                    val activeRemoteSession = remoteSession.toDomainIfActive()
                    current.toMutableMap().apply {
                        if (activeRemoteSession != null) {
                            put(familyId, existing + activeRemoteSession)
                        } else if (existing.isEmpty()) {
                            remove(familyId)
                        } else {
                            put(familyId, existing)
                        }
                    }
                }
            }
        }
    }

    override fun stopStream(
        familyId: Int,
        hostUserId: String,
    ) {
        _activeStreamsByFamily.update { current ->
            val existing = current[familyId].orEmpty()
            val remaining = existing.filterNot { it.hostUserId == hostUserId }
            current.toMutableMap().apply {
                if (remaining.isEmpty()) {
                    remove(familyId)
                } else {
                    put(familyId, remaining)
                }
            }
        }

        scope.launch {
            runCatching {
                api.stopFamilyLivestream(
                    familyId = familyId,
                    // Backend validates host against JWT; omit hostUserId from client to avoid mismatch.
                    request = StopLivestreamRequest(),
                )
            }
        }
    }

    override suspend fun requestLivestreamAccess(
        familyId: Int,
        role: LivestreamRole,
        hostUserId: String?,
    ): LivestreamAccessConfig? {
        _lastAccessError.value = null
        val resolvedHostUserId = when (role) {
            LivestreamRole.HOST -> null
            LivestreamRole.VIEWER -> hostUserId?.toIntOrNull()
        }

        return runCatching {
            api.requestLivestreamToken(
                familyId = familyId,
                request = LivestreamTokenRequest(
                    role = role.name.lowercase(),
                    hostUserId = resolvedHostUserId,
                ),
            ).data
        }.map { response ->
            LivestreamAccessConfig(
                roomName = response.roomName,
                participantName = response.participantName,
                rtcUrl = response.rtcUrl,
                token = response.token,
                role = response.role,
                provider = response.provider,
                expiresAtEpochSeconds = response.expiresAtEpochSeconds,
            )
        }.onFailure { error ->
            _lastAccessError.value = error.toReadableMessage()
        }.getOrNull()?.also { access ->
            if (access.token.isBlank() || access.rtcUrl.isBlank()) {
                _lastAccessError.value = "Token response incomplete: token or rtcUrl is empty"
            }
        }
    }

    private fun Throwable.toReadableMessage(): String {
        return when (this) {
            is HttpException -> {
                val body = runCatching { response()?.errorBody()?.string() }.getOrNull().orEmpty()
                val compactBody = body.replace("\n", " ").trim()
                if (compactBody.isBlank()) {
                    "Token request failed (${code()})"
                } else {
                    "Token request failed (${code()}): $compactBody"
                }
            }

            else -> message ?: "Token request failed"
        }
    }

    private fun LivestreamSessionDto.toDomainIfActive(): LiveStreamSession? {
        val active = isActive ?: (stoppedAtMs == null)
        if (!active) return null

        return LiveStreamSession(
            streamId = streamId,
            familyId = familyId,
            hostUserId = hostUserId,
            hostDisplayName = hostDisplayName,
            startedAtMs = startedAtMs,
        )
    }
}
