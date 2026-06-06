package com.example.nayakaghanasubrata.feature.map.presentation

import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.view.View
import android.widget.ImageView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.nayakaghanasubrata.R
import com.example.nayakaghanasubrata.feature.map.custompin.CustomPinCatalog
import com.example.nayakaghanasubrata.feature.map.custompin.CustomPinOption
import java.io.File
import java.net.URL

private val ScreenBackground = Color(0xFFF7F6F9)
private val AccentBlue = Color(0xFF1976D2)
private val AccentBlueSoft = Color(0xFFEAF4FF)
private val TextPrimary = Color(0xFF24222E)
private val TextSecondary = Color(0xFF6D6877)
private val DisabledText = Color(0xFFC2BDCA)

@Composable
fun CustomPinScreen(
    state: MapToolsUiState,
    currentUserName: String,
    currentUserProfileImageUrl: String?,
    onDownloadPin: (String) -> Unit,
    onSelectPin: (String?) -> Unit,
) {
    val context = LocalContext.current
    val selectedPin = state.selectedPinId?.let(CustomPinCatalog::fromId)
    val tiles = buildSkinTiles(
        context = context,
        downloadedPinIds = state.downloadedPinIds,
        selectedPinId = state.selectedPinId,
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            CurrentPinCard(
                selectedPin = selectedPin,
                currentUserName = currentUserName,
                currentUserProfileImageUrl = currentUserProfileImageUrl,
            )
        }

        item {
            Text(
                text = "Choose a Skin",
                color = TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.chunked(3).forEach { rowTiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowTiles.forEach { tile ->
                            SkinTile(
                                tile = tile,
                                currentUserName = currentUserName,
                                currentUserProfileImageUrl = currentUserProfileImageUrl,
                                onClick = {
                                    when {
                                        tile.isDefault -> onSelectPin(null)
                                        tile.isDownloaded -> onSelectPin(tile.pin!!.id)
                                        else -> onDownloadPin(tile.pin!!.id)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - rowTiles.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrentPinCard(
    selectedPin: CustomPinOption?,
    currentUserName: String,
    currentUserProfileImageUrl: String?,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(10.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "YOUR CURRENT PIN",
                color = TextSecondary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(16.dp))
            CurrentPinPreview(
                selectedPin = selectedPin,
                currentUserName = currentUserName,
                currentUserProfileImageUrl = currentUserProfileImageUrl,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Appears on map for others",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun CurrentPinPreview(
    selectedPin: CustomPinOption?,
    currentUserName: String,
    currentUserProfileImageUrl: String?,
) {
    val context = LocalContext.current
    if (selectedPin == null) {
        AvatarCircle(
            name = currentUserName,
            profileImageUrl = currentUserProfileImageUrl,
            modifier = Modifier.size(54.dp),
        )
    } else {
        PinAssetPreview(
            file = CustomPinCatalog.resolveFile(context, selectedPin.id).takeIf { it.exists() },
            remoteUrl = selectedPin.url,
            contentDescription = selectedPin.title,
            locked = false,
            modifier = Modifier.size(58.dp),
        )
    }
}

@Composable
private fun SkinTile(
    tile: SkinTileModel,
    currentUserName: String,
    currentUserProfileImageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val border = if (tile.isSelected) BorderStroke(2.dp, AccentBlue) else null
    val textColor = if (tile.isLocked) DisabledText else TextPrimary

    Card(
        modifier = modifier
            .aspectRatio(1f)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (tile.isSelected) AccentBlueSoft else Color.White,
        ),
        shape = RoundedCornerShape(10.dp),
        border = border,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                when {
                    tile.isDefault -> AvatarCircle(
                        name = currentUserName,
                        profileImageUrl = currentUserProfileImageUrl,
                        modifier = Modifier.size(44.dp),
                    )

                    tile.pin != null -> PinAssetPreview(
                        file = tile.localFile,
                        remoteUrl = tile.pin.url,
                        contentDescription = tile.title,
                        locked = tile.isLocked,
                        modifier = Modifier.size(48.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = tile.title,
                    color = textColor,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (tile.isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(24.dp)
                        .background(AccentBlue, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else if (tile.isLocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 2.dp)
                        .size(30.dp)
                        .background(Color(0xFFEAF4FF), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_download_arrow),
                        contentDescription = "Download",
                        tint = AccentBlue,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AvatarCircle(
    name: String,
    profileImageUrl: String?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(Color.White)
            .padding(3.dp)
            .clip(CircleShape)
            .background(AccentBlue),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initialsOf(name),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        if (!profileImageUrl.isNullOrBlank()) {
            AndroidView(
                factory = { context ->
                    ImageView(context).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                },
                update = { imageView ->
                    imageView.loadRemoteCircleImage(profileImageUrl)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
        }
    }
}

@Composable
private fun PinAssetPreview(
    file: File?,
    remoteUrl: String,
    contentDescription: String,
    locked: Boolean,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        factory = { context ->
            ImageView(context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                adjustViewBounds = true
            }
        },
        update = { imageView ->
            imageView.loadPinAsset(
                file = file,
                remoteUrl = remoteUrl,
                contentDescription = contentDescription,
                locked = locked,
            )
        },
        modifier = modifier.alpha(if (locked) 0.38f else 1f),
    )
}

private data class SkinTileModel(
    val title: String,
    val pin: CustomPinOption?,
    val localFile: File?,
    val isDefault: Boolean,
    val isDownloaded: Boolean,
    val isSelected: Boolean,
    val isLocked: Boolean,
)

private fun buildSkinTiles(
    context: android.content.Context,
    downloadedPinIds: Set<String>,
    selectedPinId: String?,
): List<SkinTileModel> {
    val pinOptions = CustomPinCatalog.options
    val defaultTile = SkinTileModel(
        title = "Avatar",
        pin = null,
        localFile = null,
        isDefault = true,
        isDownloaded = true,
        isSelected = selectedPinId == null,
        isLocked = false,
    )
    return listOf(defaultTile) + pinOptions.map { pin ->
        val file = CustomPinCatalog.resolveFile(context, pin.id)
        val downloaded = pin.id in downloadedPinIds && file.exists()
        SkinTileModel(
            title = pin.title,
            pin = pin,
            localFile = file.takeIf { it.exists() },
            isDefault = false,
            isDownloaded = downloaded,
            isSelected = selectedPinId == pin.id,
            isLocked = !downloaded,
        )
    }
}

private fun ImageView.loadPinAsset(
    file: File?,
    remoteUrl: String,
    contentDescription: String,
    locked: Boolean,
) {
    this.contentDescription = contentDescription
    val resolvedSource = file?.takeIf { it.exists() }?.absolutePath ?: remoteUrl.toAbsoluteImageUrl()
    val tagValue = "$resolvedSource|$locked"
    if (tag == tagValue) return

    tag = tagValue
    visibility = View.VISIBLE
    alpha = 1f
    colorFilter = if (locked) {
        ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    } else {
        null
    }
    setImageDrawable(null)

    Thread {
        val bitmap = runCatching {
            if (file != null && file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)
            } else {
                val connection = URL(resolvedSource).openConnection().apply {
                    connectTimeout = 5_000
                    readTimeout = 5_000
                }
                connection.getInputStream().use { input ->
                    BitmapFactory.decodeStream(input)
                }
            }
        }.getOrNull()

        post {
            if (tag == tagValue && bitmap != null) {
                setImageBitmap(bitmap)
                visibility = View.VISIBLE
            }
        }
    }.start()
}

private fun ImageView.loadRemoteCircleImage(rawUrl: String) {
    val resolvedUrl = rawUrl.toAbsoluteImageUrl()
    if (tag == resolvedUrl) return

    tag = resolvedUrl
    visibility = View.VISIBLE
    setImageDrawable(null)

    Thread {
        val bitmap = runCatching {
            val connection = URL(resolvedUrl).openConnection().apply {
                connectTimeout = 5_000
                readTimeout = 5_000
            }
            connection.getInputStream().use { input ->
                BitmapFactory.decodeStream(input)
            }
        }.getOrNull()

        post {
            if (tag == resolvedUrl && bitmap != null) {
                setImageBitmap(bitmap)
                visibility = View.VISIBLE
            }
        }
    }.start()
}

private fun String.toAbsoluteImageUrl(): String {
    if (isBlank()) return ""
    return if (startsWith("https://")) {
        this
    } else if (startsWith("http://")) {
        ""
    } else {
        "https://mad.labpro.hmif.dev${if (startsWith("/")) this else "/$this"}"
    }
}

private fun initialsOf(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "LP"
    }
}
