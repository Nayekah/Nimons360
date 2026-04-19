package com.example.nayakaghanasubrata.feature.livestream.rtc

import android.content.Context
import io.livekit.android.LiveKit
import io.livekit.android.events.RoomEvent
import io.livekit.android.renderer.SurfaceViewRenderer
import io.livekit.android.room.Room
import io.livekit.android.room.track.Track
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

enum class LivestreamConnectionState {
    IDLE,
    CONNECTING,
    CONNECTED,
    ERROR,
}

data class LivestreamConnectionUiState(
    val state: LivestreamConnectionState = LivestreamConnectionState.IDLE,
    val message: String? = null,
)

class LiveKitSessionManager private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _connectionState = MutableStateFlow(LivestreamConnectionUiState())
    val connectionState: StateFlow<LivestreamConnectionUiState> = _connectionState.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private var room: Room? = null
    private var eventsJob: Job? = null
    private var preferredParticipantName: String? = null

    fun connect(
        rtcUrl: String,
        token: String,
        asHost: Boolean,
        preferredParticipantName: String? = null,
    ) {
        disconnect()
        this.preferredParticipantName = preferredParticipantName
        _connectionState.value = LivestreamConnectionUiState(
            state = LivestreamConnectionState.CONNECTING,
            message = "Connecting to media server...",
        )

        scope.launch {
            runCatching {
                val createdRoom = LiveKit.create(appContext = appContext)

                room = createdRoom
                eventsJob?.cancel()
                eventsJob = scope.launch {
                    createdRoom.events.events.collectLatest { event ->
                        when (event) {
                            is RoomEvent.Connected -> {
                                syncRemoteVideoTrack(createdRoom)
                                _connectionState.value = LivestreamConnectionUiState(
                                    state = LivestreamConnectionState.CONNECTED,
                                    message = if (asHost) "Connected and publishing" else "Connected and viewing",
                                )
                            }

                            is RoomEvent.TrackPublished -> {
                                syncRemoteVideoTrack(createdRoom)
                            }

                            is RoomEvent.TrackSubscribed -> {
                                syncRemoteVideoTrack(createdRoom)
                            }

                            is RoomEvent.TrackUnsubscribed -> {
                                syncRemoteVideoTrack(createdRoom)
                            }

                            is RoomEvent.FailedToConnect -> {
                                _connectionState.value = LivestreamConnectionUiState(
                                    state = LivestreamConnectionState.ERROR,
                                    message = event.error.message ?: "Failed to connect",
                                )
                            }

                            is RoomEvent.Disconnected -> {
                                _remoteVideoTrack.value = null
                                _connectionState.value = LivestreamConnectionUiState(
                                    state = LivestreamConnectionState.IDLE,
                                    message = event.error?.message,
                                )
                            }

                            else -> Unit
                        }
                    }
                }

                createdRoom.connect(
                    url = rtcUrl,
                    token = token,
                )

                syncRemoteVideoTrack(createdRoom)

                if (asHost) {
                    createdRoom.localParticipant.setCameraEnabled(enabled = true)
                    createdRoom.localParticipant.setMicrophoneEnabled(enabled = true)
                }

            }.onFailure { error ->
                _connectionState.value = LivestreamConnectionUiState(
                    state = LivestreamConnectionState.ERROR,
                    message = error.message ?: "Media connection failed",
                )
                disconnect()
            }
        }
    }

    fun disconnect() {
        eventsJob?.cancel()
        eventsJob = null
        preferredParticipantName = null
        val activeRoom = room
        if (activeRoom != null) {
            scope.launch {
                runCatching { activeRoom.localParticipant.setCameraEnabled(enabled = false) }
                runCatching { activeRoom.localParticipant.setMicrophoneEnabled(enabled = false) }
                runCatching { activeRoom.disconnect() }
            }
        }
        room = null
        _remoteVideoTrack.value = null
        _connectionState.value = LivestreamConnectionUiState(
            state = LivestreamConnectionState.IDLE,
            message = null,
        )
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer, videoTrack: VideoTrack) {
        room?.initVideoRenderer(renderer)
        videoTrack.addRenderer(renderer)
    }

    fun detachRemoteRenderer(renderer: SurfaceViewRenderer, videoTrack: VideoTrack) {
        runCatching { videoTrack.removeRenderer(renderer) }
    }

    private fun syncRemoteVideoTrack(room: Room) {
        val preferredName = preferredParticipantName?.trim().orEmpty()

        val nextRemoteVideoTrack = room.remoteParticipants.values
            .asSequence()
            .sortedByDescending { participant ->
                participant.name == preferredName
            }
            .mapNotNull { participant ->
                val cameraPublication = participant.getTrackPublication(Track.Source.CAMERA)
                val cameraTrack = cameraPublication?.track as? VideoTrack
                if (cameraTrack != null && cameraPublication.subscribed) {
                    return@mapNotNull cameraTrack
                }

                participant.videoTrackPublications
                    .mapNotNull { publicationAndTrack ->
                        val publication = publicationAndTrack.first
                        val track = publicationAndTrack.second as? VideoTrack
                        if (track != null && publication.subscribed) track else null
                    }
                    .firstOrNull()
            }
            .firstOrNull()

        _remoteVideoTrack.value = nextRemoteVideoTrack
    }

    companion object {
        @Volatile
        private var INSTANCE: LiveKitSessionManager? = null

        fun getInstance(context: Context): LiveKitSessionManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LiveKitSessionManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
