package com.example.nayakaghanasubrata.feature.livestream.presentation

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material3.ButtonDefaults
import androidx.core.content.ContextCompat
import com.example.nayakaghanasubrata.feature.family.presentation.FamilyListItemUiState
import com.example.nayakaghanasubrata.feature.family.presentation.LiveHostUiState
import com.example.nayakaghanasubrata.feature.livestream.rtc.LivestreamConnectionState
import io.livekit.android.renderer.SurfaceViewRenderer
import io.livekit.android.room.track.VideoTrack

@Composable
fun LivestreamHubScreen(
    familyName: String,
    family: FamilyListItemUiState?,
    livestreamFamilyId: Int?,
    canControlOwnLivestream: Boolean,
    isCurrentUserLive: Boolean,
    selectedHostId: String?,
    hosts: List<LiveHostUiState>,
    cameraPermissionGranted: Boolean,
    microphonePermissionGranted: Boolean,
    livestreamAccessLoading: Boolean,
    livestreamAccessReady: Boolean,
    livestreamAccessError: String?,
    livestreamAccessRoomName: String?,
    livestreamAccessParticipant: String?,
    livestreamRtcState: LivestreamConnectionState,
    livestreamRtcMessage: String?,
    livestreamRemoteVideoTrack: VideoTrack?,
    onDismiss: () -> Unit,
    onSelectHost: (String) -> Unit,
    onGrantCameraPermission: () -> Unit,
    onGrantMicrophonePermission: () -> Unit,
    onToggleMyLivestream: (Int) -> Unit,
    onRetryLivestreamAccess: () -> Unit,
    onAttachRemoteRenderer: (SurfaceViewRenderer, VideoTrack) -> Unit,
    onDetachRemoteRenderer: (SurfaceViewRenderer, VideoTrack) -> Unit,
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    var permissionsRequested by rememberSaveable { mutableStateOf(false) }

    val cameraGranted = cameraPermissionGranted || hasPermission(context, Manifest.permission.CAMERA)
    val microphoneGranted = microphonePermissionGranted || hasPermission(context, Manifest.permission.RECORD_AUDIO)
    val cameraPermanentlyDenied = permissionsRequested &&
        !cameraGranted &&
        activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == false
    val microphonePermanentlyDenied = permissionsRequested &&
        !microphoneGranted &&
        activity?.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) == false

    val requestPermissions = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        permissionsRequested = true
        if (grants[Manifest.permission.CAMERA] == true) {
            onGrantCameraPermission()
        }
        if (grants[Manifest.permission.RECORD_AUDIO] == true) {
            onGrantMicrophonePermission()
        }
    }

    val canToggleOwnLive = canControlOwnLivestream && livestreamFamilyId != null
    val canUseCameraAndMic = cameraGranted && microphoneGranted
    val showPreviewToggle = canToggleOwnLive && canUseCameraAndMic

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        PreviewPanel(
            selectedHost = null,
            cameraPermissionGranted = cameraGranted,
            microphonePermissionGranted = microphoneGranted,
            isCurrentUserLive = isCurrentUserLive,
            canControlOwnLivestream = canControlOwnLivestream,
            livestreamFamilyId = livestreamFamilyId,
            remoteVideoTrack = livestreamRemoteVideoTrack,
            onToggleMyLivestream = onToggleMyLivestream,
            onAttachRemoteRenderer = onAttachRemoteRenderer,
            onDetachRemoteRenderer = onDetachRemoteRenderer,
            modifier = Modifier.fillMaxSize(),
            showCenterOverlay = false,
        )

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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusChip(text = "LIVE STUDIO", active = false)
                        StatusChip(text = "HOST", active = isCurrentUserLive)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = familyName,
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isCurrentUserLive) {
                            "You are live now"
                        } else {
                            "Prepare your camera and microphone, then start livestream"
                        },
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.bodySmall,
                    )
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

        if (showPreviewToggle) {
            Button(
                onClick = { onToggleMyLivestream(livestreamFamilyId!!) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 172.dp),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCurrentUserLive) Color(0xFFB3261E) else Color(0xFFE42D2D),
                    contentColor = Color.White,
                ),
            ) {
                Text(
                    text = if (isCurrentUserLive) "Stop Livestream" else "Start Livestream",
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                    ),
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!canUseCameraAndMic) {
                    OutlinedButton(
                        onClick = {
                            requestPermissions.launch(
                                arrayOf(
                                    Manifest.permission.CAMERA,
                                    Manifest.permission.RECORD_AUDIO,
                                ),
                            )
                        },
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Black.copy(alpha = 0.3f),
                            contentColor = Color.White,
                        ),
                    ) {
                        Text(
                            if (cameraPermanentlyDenied || microphonePermanentlyDenied) {
                                "Open Settings for Camera/Mic"
                            } else {
                                "Grant Camera + Microphone"
                            },
                        )
                    }
                }

                CompactAccessStatus(
                    loading = livestreamAccessLoading,
                    ready = livestreamAccessReady,
                    error = livestreamAccessError,
                    rtcState = livestreamRtcState,
                    onRetry = onRetryLivestreamAccess,
                )
            }
        }
    }
}

@Composable
private fun CompactAccessStatus(
    loading: Boolean,
    ready: Boolean,
    error: String?,
    rtcState: LivestreamConnectionState,
    onRetry: () -> Unit,
) {
    when {
        loading -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
                Text(
                    text = "Preparing livestream token...",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        ready -> {
            val statusText = when (rtcState) {
                LivestreamConnectionState.CONNECTING -> "Connecting..."
                LivestreamConnectionState.CONNECTED -> "Connected"
                LivestreamConnectionState.ERROR -> "Connection error"
                LivestreamConnectionState.IDLE -> "Ready"
            }
            StatusChip(text = statusText, active = rtcState == LivestreamConnectionState.CONNECTED)
        }

        !error.isNullOrBlank() -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = error,
                    color = Color(0xFFFFC9C9),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Black.copy(alpha = 0.3f),
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Retry")
                }
            }
        }

        else -> Unit
    }
}

@Composable
private fun LivestreamModePanel(
    isCurrentUserLive: Boolean,
    selectedHost: LiveHostUiState?,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrentUserLive) Color(0xFFEAF4FF) else Color(0xFFF7F2FF),
        border = BorderStroke(
            1.dp,
            if (isCurrentUserLive) Color(0xFFB9D8FF) else Color(0xFFD8C3FF),
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = if (isCurrentUserLive) "Host Mode" else "Viewer Mode",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1D1A23),
            )
            Text(
                text = if (isCurrentUserLive) {
                    "You are live now. Your camera and microphone feed are being published."
                } else {
                    "Watching ${selectedHost?.displayName ?: "selected host"}. Tap Start Livestream to become a host."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF5F5A6A),
            )
        }
    }
}

@Composable
private fun LivestreamAccessPanel(
    loading: Boolean,
    ready: Boolean,
    error: String?,
    roomName: String?,
    participantName: String?,
    rtcState: LivestreamConnectionState,
    rtcMessage: String?,
    onRetry: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE5E0EC)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Livestream backend access",
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFF1D1A23),
                fontWeight = FontWeight.SemiBold,
            )

            when {
                loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = "Preparing media access token...",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF625F6F),
                        )
                    }
                }

                ready -> {
                    StatusChip(text = "Token ready", active = true)
                    Text(
                        text = "Room: ${roomName.orEmpty()} | Participant: ${participantName.orEmpty()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF625F6F),
                    )
                    val mediaStatus = when (rtcState) {
                        LivestreamConnectionState.CONNECTING -> "Media connecting..."
                        LivestreamConnectionState.CONNECTED -> rtcMessage ?: "Media connected"
                        LivestreamConnectionState.ERROR -> rtcMessage ?: "Media connection failed"
                        LivestreamConnectionState.IDLE -> "Media not connected"
                    }
                    StatusChip(
                        text = mediaStatus,
                        active = rtcState == LivestreamConnectionState.CONNECTED,
                    )
                }

                !error.isNullOrBlank() -> {
                    StatusChip(text = "Token unavailable", active = false)
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF9B2E2E),
                    )
                    OutlinedButton(onClick = onRetry, shape = RoundedCornerShape(999.dp)) {
                        Text("Retry token request")
                    }
                }

                else -> {
                    Text(
                        text = "Token status will appear after you pick a host or start your livestream.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF625F6F),
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewPanel(
    selectedHost: LiveHostUiState?,
    cameraPermissionGranted: Boolean,
    microphonePermissionGranted: Boolean,
    isCurrentUserLive: Boolean,
    canControlOwnLivestream: Boolean,
    livestreamFamilyId: Int?,
    remoteVideoTrack: VideoTrack?,
    onToggleMyLivestream: (Int) -> Unit,
    onAttachRemoteRenderer: (SurfaceViewRenderer, VideoTrack) -> Unit,
    onDetachRemoteRenderer: (SurfaceViewRenderer, VideoTrack) -> Unit,
    modifier: Modifier = Modifier,
    showCenterOverlay: Boolean = true,
) {
    val previewBrush = Brush.linearGradient(
        colors = listOf(Color(0xFF15141B), Color(0xFF2A2339), Color(0xFF47365F)),
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, Color(0xFF3C3550)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(previewBrush)
                .padding(18.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(text = if (cameraPermissionGranted) "Camera ready" else "Camera needed", active = cameraPermissionGranted)
                    StatusChip(text = if (microphonePermissionGranted) "Mic ready" else "Mic needed", active = microphonePermissionGranted)
                }
                Spacer(modifier = Modifier.height(22.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.Black.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (cameraPermissionGranted) {
                        LocalCameraPreview(
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.22f)),
                        )
                    }

                    if (showCenterOverlay) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!cameraPermissionGranted) {
                            Box(
                                modifier = Modifier
                                    .size(78.dp)
                                    .background(Color.White.copy(alpha = 0.14f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = selectedHost?.displayName?.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        Text(
                            text = selectedHost?.displayName ?: "No host selected",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when {
                                isCurrentUserLive -> "You are broadcasting live"
                                selectedHost != null -> "Viewing live stream preview"
                                else -> "Choose a host to preview"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.82f),
                        )

                        val canStartFromPreview =
                            !isCurrentUserLive &&
                                canControlOwnLivestream &&
                                livestreamFamilyId != null &&
                                cameraPermissionGranted &&
                                microphonePermissionGranted

                        if (canStartFromPreview) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { onToggleMyLivestream(livestreamFamilyId) },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFE42D2D),
                                    contentColor = Color.White,
                                ),
                            ) {
                                Text(
                                    text = "Start Livestream",
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteVideoPreview(
    modifier: Modifier = Modifier,
    videoTrack: VideoTrack,
    onAttachRemoteRenderer: (SurfaceViewRenderer, VideoTrack) -> Unit,
    onDetachRemoteRenderer: (SurfaceViewRenderer, VideoTrack) -> Unit,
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

@Composable
private fun LocalCameraPreview(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        cameraProviderFuture.addListener(
            {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_FRONT_CAMERA,
                        preview,
                    )
                } catch (_: Exception) {
                    runCatching {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                        )
                    }
                }
            },
            mainExecutor,
        )

        onDispose {
            runCatching {
                cameraProviderFuture.get().unbindAll()
            }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}

@Composable
private fun PermissionPanel(
    cameraPermissionGranted: Boolean,
    microphonePermissionGranted: Boolean,
    permissionsRequested: Boolean,
    cameraPermanentlyDenied: Boolean,
    microphonePermanentlyDenied: Boolean,
    onRequestPermissions: () -> Unit,
) {
    val allGranted = cameraPermissionGranted && microphonePermissionGranted

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PermissionRow(
            title = "Camera permission",
            subtitle = permissionSubtitle(
                granted = cameraPermissionGranted,
                requested = permissionsRequested,
                permanentlyDenied = cameraPermanentlyDenied,
                neededText = "Needed to start broadcasting",
            ),
            granted = cameraPermissionGranted,
            requested = permissionsRequested,
            actionLabel = if (cameraPermissionGranted) "Ready" else "Pending",
            onAction = onRequestPermissions,
        )
        PermissionRow(
            title = "Microphone permission",
            subtitle = permissionSubtitle(
                granted = microphonePermissionGranted,
                requested = permissionsRequested,
                permanentlyDenied = microphonePermanentlyDenied,
                neededText = "Needed so viewers can hear you",
            ),
            granted = microphonePermissionGranted,
            requested = permissionsRequested,
            actionLabel = if (microphonePermissionGranted) "Ready" else "Pending",
            onAction = onRequestPermissions,
        )

        if (!allGranted) {
            OutlinedButton(
                onClick = onRequestPermissions,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (cameraPermanentlyDenied || microphonePermanentlyDenied) {
                        "Open Settings to Enable Permissions"
                    } else {
                        "Grant Camera + Microphone"
                    }
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    requested: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, if (granted) Color(0xFFB8DFC8) else Color(0xFFE3D7E5)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1D1A23),
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666172),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            if (granted) {
                StatusChip(text = "Granted", active = true)
            } else {
                OutlinedButton(onClick = onAction, shape = RoundedCornerShape(999.dp)) {
                    Text(if (requested) "Retry" else actionLabel)
                }
            }
        }
    }
}

@Composable
private fun HostRow(
    host: LiveHostUiState,
    isSelected: Boolean,
    onSelectHost: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelectHost),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) Color(0xFFF0E9FF) else Color.White,
        border = BorderStroke(1.dp, if (isSelected) Color(0xFFBC9BFF) else Color(0xFFE5E0EC)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(Color(0xFF2A78CF).copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = host.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2A78CF),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (host.isCurrentUser) "${host.displayName} (You)" else host.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1D1A23),
                    )
                    Text(
                        text = "Live now",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF8A3556),
                    )
                }
            }

            OutlinedButton(onClick = onSelectHost, shape = RoundedCornerShape(999.dp)) {
                Text(if (isSelected) "Selected" else "Watch")
            }
        }
    }
}

@Composable
private fun StatusChip(
    text: String,
    active: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (active) Color(0xFFE9F7EE) else Color(0xFFF9EAEA),
        border = BorderStroke(1.dp, if (active) Color(0xFFB7E0C8) else Color(0xFFF0C1C1)),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (active) Color(0xFF22734C) else Color(0xFF9B2E2E),
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun EmptyHostState() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE5E0EC)),
    ) {
        Text(
            text = "No active host yet. Start your own stream to become the first live member.",
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF666172),
        )
    }
}

private fun hasPermission(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

private fun permissionSubtitle(
    granted: Boolean,
    requested: Boolean,
    permanentlyDenied: Boolean,
    neededText: String,
): String {
    return when {
        granted -> "Enabled for this session"
        permanentlyDenied -> "Permission blocked. Enable it manually from app settings."
        requested -> "Permission was denied. Tap grant to ask again."
        else -> neededText
    }
}

private tailrec fun Context.findActivity(): Activity? {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
