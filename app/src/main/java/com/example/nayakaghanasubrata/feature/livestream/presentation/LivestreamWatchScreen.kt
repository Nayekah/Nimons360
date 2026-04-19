package com.example.nayakaghanasubrata.feature.livestream.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import com.example.nayakaghanasubrata.feature.livestream.rtc.LivestreamConnectionState
import io.livekit.android.renderer.SurfaceViewRenderer
import io.livekit.android.room.track.VideoTrack

@Composable
fun LivestreamWatchScreen(
    hostDisplayName: String,
    livestreamAccessLoading: Boolean,
    livestreamAccessReady: Boolean,
    livestreamAccessError: String?,
    livestreamAccessRoomName: String?,
    livestreamAccessParticipant: String?,
    livestreamRtcState: LivestreamConnectionState,
    livestreamRtcMessage: String?,
    livestreamRemoteVideoTrack: VideoTrack?,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onAttachRemoteRenderer: (SurfaceViewRenderer, VideoTrack) -> Unit,
    onDetachRemoteRenderer: (SurfaceViewRenderer, VideoTrack) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (livestreamRemoteVideoTrack != null) {
            WatchRemoteVideoPreview(
                videoTrack = livestreamRemoteVideoTrack,
                onAttachRemoteRenderer = onAttachRemoteRenderer,
                onDetachRemoteRenderer = onDetachRemoteRenderer,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF111216)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (livestreamAccessLoading) "Connecting to livestream..." else "Waiting for video stream...",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent),
                    ),
                )
                .padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "WATCHING LIVE",
                        color = Color(0xFFFFC9C9),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = hostDisplayName,
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!livestreamAccessRoomName.isNullOrBlank()) {
                        Text(
                            text = "Room: $livestreamAccessRoomName",
                            color = Color.White.copy(alpha = 0.82f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (!livestreamAccessParticipant.isNullOrBlank()) {
                        Text(
                            text = "Viewer: $livestreamAccessParticipant",
                            color = Color.White.copy(alpha = 0.82f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                IconButton(onClick = onDismiss) {
                    Text(
                        text = "✕",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        if (livestreamAccessLoading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 48.dp),
                color = Color.White,
            )
        }

        val showError = !livestreamAccessError.isNullOrBlank() || livestreamRtcState == LivestreamConnectionState.ERROR
        if (showError) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 18.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.68f),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = livestreamAccessError ?: livestreamRtcMessage ?: "Failed to load livestream",
                        color = Color(0xFFFFD7D7),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE42D2D),
                            contentColor = Color.White,
                        ),
                    ) {
                        Text(
                            text = "Retry",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        if (!livestreamAccessLoading && !livestreamAccessReady && livestreamAccessError.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 18.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.56f),
            ) {
                Text(
                    text = livestreamRtcMessage ?: "Getting stream access...",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
        }
    }
}

@Composable
private fun WatchRemoteVideoPreview(
    videoTrack: VideoTrack,
    onAttachRemoteRenderer: (SurfaceViewRenderer, VideoTrack) -> Unit,
    onDetachRemoteRenderer: (SurfaceViewRenderer, VideoTrack) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val renderer = remember {
        SurfaceViewRenderer(context).apply {
            setEnableHardwareScaler(true)
            setMirror(false)
        }
    }

    DisposableEffect(videoTrack) {
        onAttachRemoteRenderer(renderer, videoTrack)
        onDispose {
            onDetachRemoteRenderer(renderer, videoTrack)
        }
    }

    AndroidView(
        factory = { renderer },
        modifier = modifier,
    )
}
