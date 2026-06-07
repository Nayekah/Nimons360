package com.example.nayakaghanasubrata.feature.family.presentation

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.example.nayakaghanasubrata.R
import com.example.nayakaghanasubrata.core.network.FamilyDetailDto
import com.example.nayakaghanasubrata.core.network.FamilyMemberDto
import com.example.nayakaghanasubrata.core.ui.AppConfirmationDialog
import com.example.nayakaghanasubrata.core.ui.AppInputDialog
import com.example.nayakaghanasubrata.core.ui.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyDetailScreen(
    family: FamilyDetailDto,
    joinDialogVisible: Boolean,
    leaveDialogVisible: Boolean,
    joinFamilyCodeInput: String,
    joinFamilyCodeError: String?,
    onJoinFamilyCodeChanged: (String) -> Unit,
    onOpenJoinDialog: () -> Unit,
    onDismissJoinDialog: () -> Unit,
    onJoinFamily: () -> Unit,
    onOpenLeaveDialog: () -> Unit,
    onDismissLeaveDialog: () -> Unit,
    onLeaveFamily: () -> Unit,
    onSendFamilyBroadcast: (String) -> Unit,
    onSendGreetingToMember: (Int, String) -> Unit,
) {
    val iconRes = FamilyIconCatalog.fromUrl(family.iconUrl)?.drawableResId ?: R.drawable.family_icon_1
    val context = LocalContext.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var showQrSheet by remember { mutableStateOf(false) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var manualMessageSheetVisible by rememberSaveable { mutableStateOf(false) }
    var manualMessage by rememberSaveable { mutableStateOf("") }
    var manualMessageError by rememberSaveable { mutableStateOf<String?>(null) }
    var greetingMemberId by rememberSaveable { mutableStateOf<Int?>(null) }
    var greetingMemberName by rememberSaveable { mutableStateOf("") }
    var greetingMessage by rememberSaveable { mutableStateOf(defaultGreetingMessage()) }
    var greetingMessageError by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val contentHorizontalPadding = if (isLandscape) 12.dp else 20.dp

    if (joinDialogVisible) {
        AppInputDialog(
            title = "Join ${family.name}",
            message = "Enter the 6-character code shared with you by someone in this family.",
            value = joinFamilyCodeInput,
            onValueChange = onJoinFamilyCodeChanged,
            label = "Family Code",
            errorMessage = joinFamilyCodeError,
            confirmLabel = "Join family",
            onConfirm = onJoinFamily,
            onDismiss = onDismissJoinDialog,
            badgeLabel = "Join family",
        )
    }

    if (leaveDialogVisible) {
        AppConfirmationDialog(
            title = "Leave ${family.name}?",
            message = "You'll stop seeing updates from this family until you join again.",
            confirmLabel = "Leave family",
            onConfirm = onLeaveFamily,
            onDismiss = onDismissLeaveDialog,
            isDestructive = true,
            badgeLabel = "Membership",
        )
    }

    if (showQrSheet && qrBitmap != null) {
        val bitmap = qrBitmap!!
        QrCodeSheet(
            bitmap = bitmap,
            familyName = family.name,
            onShare = {
                scope.launch(Dispatchers.Default) {
                    val dir = File(context.cacheDir, "shared_qr").apply { mkdirs() }
                    val file = File(dir, "nimons360_qr.png")
                    FileOutputStream(file).use { stream ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                    }
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    withContext(Dispatchers.Main) {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share QR Code"))
                    }
                }
            },
            onDismiss = { showQrSheet = false; qrBitmap = null },
        )
    }

    if (manualMessageSheetVisible) {
        ModalBottomSheet(
            onDismissRequest = { manualMessageSheetVisible = false },
            containerColor = Color.White,
            contentColor = Color(0xFF172033),
            dragHandle = null,
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text("Send family broadcast", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = manualMessage,
                    onValueChange = {
                        manualMessage = it.take(200)
                        manualMessageError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Message") },
                    isError = manualMessageError != null,
                    minLines = 3,
                    colors = whiteTextFieldColors(),
                )
                if (manualMessageError != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = manualMessageError.orEmpty(),
                        color = Color(0xFFD32F2F),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            val trimmed = manualMessage.trim()
                            if (trimmed.length !in 3..200) {
                                manualMessageError = "Message must be 3 to 200 characters."
                            } else {
                                onSendFamilyBroadcast(trimmed)
                                manualMessageSheetVisible = false
                                manualMessage = ""
                                manualMessageError = null
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Send")
                    }
                    OutlinedButton(
                        onClick = { manualMessageSheetVisible = false },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Cancel")
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (greetingMemberId != null) {
        ModalBottomSheet(
            onDismissRequest = { greetingMemberId = null },
            containerColor = Color.White,
            contentColor = Color(0xFF172033),
            dragHandle = null,
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text("Send greeting", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Send a quick message to $greetingMemberName.", color = Color(0xFF667085))
                Spacer(modifier = Modifier.height(12.dp))
                listOf(
                    "Good Morning, ${firstNameOf(greetingMemberName)}!",
                    "Good Afternoon, ${firstNameOf(greetingMemberName)}!",
                    "Good Night, ${firstNameOf(greetingMemberName)}!",
                ).forEach { quickMessage ->
                    OutlinedButton(
                        onClick = { greetingMessage = quickMessage },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(quickMessage)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = greetingMessage,
                    onValueChange = {
                        greetingMessage = it.take(200)
                        greetingMessageError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Greeting message") },
                    isError = greetingMessageError != null,
                    minLines = 2,
                    colors = whiteTextFieldColors(),
                )
                if (greetingMessageError != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = greetingMessageError.orEmpty(),
                        color = Color(0xFFD32F2F),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            val trimmed = greetingMessage.trim()
                            if (trimmed.length !in 3..200) {
                                greetingMessageError = "Greeting must be 3 to 200 characters."
                            } else {
                                greetingMemberId?.let { onSendGreetingToMember(it, trimmed) }
                                greetingMemberId = null
                                greetingMessage = defaultGreetingMessage(greetingMemberName)
                                greetingMessageError = null
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Send")
                    }
                    OutlinedButton(
                        onClick = { greetingMemberId = null },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Cancel")
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    Column(
        modifier = Modifier
            .background(Color(0xFFF6F9FC))
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFFF6F9FC),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = contentHorizontalPadding,
                        vertical = 24.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .background(Color(0xFFEAF1FB), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(iconRes),
                        contentDescription = "${family.name} icon",
                        modifier = Modifier.size(40.dp),
                        contentScale = ContentScale.Fit,
                    )
                }
                Spacer(modifier = Modifier.size(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = family.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1E1D26),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (family.isMember) {
                            "You're part of this family."
                        } else {
                            "Join to unlock the full member list and family code."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF575565),
                    )
                }
            }
        }

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = contentHorizontalPadding,
                        vertical = 18.dp,
                    ),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FamilyInfoPanel(
                        family = family,
                        onOpenJoinDialog = onOpenJoinDialog,
                    )
                    if (family.isMember) {
                        Spacer(modifier = Modifier.height(16.dp))
                        FamilyActionRow(
                            onSendMessageClick = { manualMessageSheetVisible = true },
                            onShareFamilyLink = { shareFamilyLink(context, family.id, family.familyCode ?: "") },
                            onShareQrClick = {
                                scope.launch {
                                    val bitmap = withContext(Dispatchers.Default) {
                                        val deepLink = "nimons360://family/${family.id}?code=${family.familyCode ?: ""}"
                                        QrCodeGenerator.generate(deepLink)
                                    }
                                    qrBitmap = bitmap
                                    showQrSheet = true
                                }
                            },
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    SectionLabel(
                        title = "People in this family",
                        subtitle = if (family.isMember) {
                            "Everyone in the group, in one place"
                        } else {
                            "Some details stay hidden until you join"
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    ) {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        ) {
                            family.members.forEachIndexed { index, member ->
                                MemberRow(
                                    member = member,
                                    revealDetails = family.isMember,
                                    onSendGreeting = {
                                        greetingMemberId = member.id
                                        greetingMemberName = member.fullName
                                        greetingMessage = defaultGreetingMessage(member.fullName)
                                    },
                                )
                                if (index != family.members.lastIndex) {
                                    HorizontalDivider(color = Color(0xFFE2E8F0))
                                }
                            }
                        }
                    }
                    if (family.isMember) {
                        Spacer(modifier = Modifier.height(18.dp))
                        LeaveFamilyButton(onClick = onOpenLeaveDialog)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(
                    horizontal = contentHorizontalPadding,
                    vertical = 18.dp,
                )
            ) {
                FamilyInfoPanel(
                    family = family,
                    onOpenJoinDialog = onOpenJoinDialog,
                )

                if (family.isMember) {
                    Spacer(modifier = Modifier.height(16.dp))
                    FamilyActionRow(
                        onSendMessageClick = { manualMessageSheetVisible = true },
                        onShareFamilyLink = { shareFamilyLink(context, family.id, family.familyCode ?: "") },
                        onShareQrClick = {
                            scope.launch {
                                val bitmap = withContext(Dispatchers.Default) {
                                    val deepLink = "nimons360://family/${family.id}?code=${family.familyCode ?: ""}"
                                    QrCodeGenerator.generate(deepLink)
                                }
                                qrBitmap = bitmap
                                showQrSheet = true
                            }
                        },
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))
                SectionLabel(
                    title = "People in this family",
                    subtitle = if (family.isMember) {
                        "Everyone in the group, in one place"
                    } else {
                        "Some details stay hidden until you join"
                    },
                )
                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                ) {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        family.members.forEachIndexed { index, member ->
                            MemberRow(
                                member = member,
                                revealDetails = family.isMember,
                                onSendGreeting = {
                                    greetingMemberId = member.id
                                    greetingMemberName = member.fullName
                                    greetingMessage = defaultGreetingMessage(member.fullName)
                                },
                            )
                            if (index != family.members.lastIndex) {
                                HorizontalDivider(color = Color(0xFFE2E8F0))
                            }
                        }
                    }
                }

                if (family.isMember) {
                    Spacer(modifier = Modifier.height(18.dp))
                    LeaveFamilyButton(onClick = onOpenLeaveDialog)
                }
            }
        }
    }
}

@Composable
private fun FamilyActionRow(
    onSendMessageClick: () -> Unit,
    onShareFamilyLink: () -> Unit,
    onShareQrClick: () -> Unit,
) {
    SectionLabel(
        title = "Actions",
    )
    Spacer(modifier = Modifier.height(12.dp))
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
            ActionListItem(
                label = "Send Message",
                iconRes = R.drawable.ic_send,
                onClick = onSendMessageClick,
            )
            HorizontalDivider(color = Color(0xFFE2E8F0), modifier = Modifier.padding(horizontal = 14.dp))
            ActionListItem(
                label = "Share Link",
                iconRes = R.drawable.ic_share,
                onClick = onShareFamilyLink,
            )
            HorizontalDivider(color = Color(0xFFE2E8F0), modifier = Modifier.padding(horizontal = 14.dp))
            ActionListItem(
                label = "QR Code",
                iconRes = R.drawable.ic_qrcode,
                onClick = onShareQrClick,
            )
        }
    }
}

@Composable
private fun ActionListItem(
    label: String,
    iconRes: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = Color(0xFF1A5FA8),
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.size(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = Color(0xFF1E1D26),
            modifier = Modifier.weight(1f),
        )
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = Color(0xFF98A2B3),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun LeaveFamilyButton(onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFF1B8B8)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_delete_trash),
                contentDescription = null,
                tint = Color(0xFFD94A4A),
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.size(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Leave this family",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFD94A4A),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "You can rejoin later with an invite code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF667085),
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = Color(0xFFD94A4A).copy(alpha = 0.68f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun shareFamilyLink(context: android.content.Context, familyId: Int, familyCode: String) {
    val vanilla = "nimons360://family/$familyId?code=$familyCode"
    val clickable = "https://fariz36.github.io/redirect-mobdev.github.io/?familyId=$familyId&code=$familyCode"
    val shareText = "Join my family on Nimons360!\nCode: $familyCode\n\nPaste to browser: $vanilla\nOr click: $clickable"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "Share Family Link"))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QrCodeSheet(
    bitmap: Bitmap,
    familyName: String,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        contentColor = Color(0xFF172033),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "QR code for $familyName",
                modifier = Modifier
                    .size(280.dp)
                    .background(Color.White, RoundedCornerShape(16.dp))
                    .padding(8.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = familyName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF1E1D26),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onShare,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_share),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text("Share QR as image", color = Color.White)
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun whiteTextFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    disabledContainerColor = Color.White,
    errorContainerColor = Color.White,
    focusedIndicatorColor = Color(0xFF1565C0),
    unfocusedIndicatorColor = Color(0xFFCBD5E1),
    focusedLabelColor = Color(0xFF1565C0),
    unfocusedLabelColor = Color(0xFF667085),
)

@Composable
private fun FamilyInfoPanel(
    family: FamilyDetailDto,
    onOpenJoinDialog: () -> Unit,
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    SectionLabel(
        title = "Invite your family",
        subtitle = "Use this code to join"
    )
    Spacer(modifier = Modifier.height(12.dp))

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
    ) {
        if (family.isMember && !family.familyCode.isNullOrBlank()) {
            val familyCode = family.familyCode

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Invite Code",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF667085),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = family.familyCode,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1E1D26),
                    )
                }
                IconButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(familyCode))
                        Toast.makeText(context, "Invite code copied", Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_copy),
                        contentDescription = "Copy invite code",
                        tint = Color(0xFF1A5FA8),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Text(
                    text = "Want to join this family?",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF1E1D26),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Ask a member for the 6-character code, then join from here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF667085),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onOpenJoinDialog,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1565C0),
                    ),
                ) {
                    Text("Join this family")
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(
    title: String,
    subtitle: String = "",
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF1E1D26),
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF667085),
            )
        }
    }
}

@Composable
private fun MemberRow(
    member: FamilyMemberDto,
    revealDetails: Boolean,
    onSendGreeting: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MemberAvatar(member = member, revealDetails = revealDetails)
        Column(modifier = Modifier.weight(1f)) {
            if (revealDetails) {
                Text(
                    text = member.fullName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF1E1D26),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = member.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF667085),
                )
            } else {
                Text(
                    text = member.fullName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF1E1D26),
                    modifier = Modifier.blur(8.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = member.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF667085),
                    modifier = Modifier.blur(8.dp),
                )
            }
        }
        if (revealDetails && member.id != null) {
            OutlinedButton(onClick = onSendGreeting) {
                Text("Greet")
            }
        }
    }
}

@Composable
private fun MemberAvatar(
    member: FamilyMemberDto,
    revealDetails: Boolean,
) {
    val imageUrl = member.profileImageUrl?.trim().orEmpty()
    if (imageUrl.isNotBlank()) {
        AndroidView(
            factory = { context ->
                ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    contentDescription = "${member.fullName} profile photo"
                }
            },
            update = { imageView ->
                imageView.loadRemoteProfileImage(imageUrl)
            },
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape),
        )
    } else {
        Surface(
            color = if (revealDetails) Color(0xFFEAF1FB) else Color(0xFFE9E6F0),
            shape = CircleShape,
            modifier = Modifier.size(42.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = member.fullName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    color = Color(0xFF4F678A),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private fun ImageView.loadRemoteProfileImage(rawUrl: String) {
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
            }
        }
    }.start()
}

private fun String.toAbsoluteImageUrl(): String {
    if (isBlank()) return ""
    return if (startsWith("https://")) {
        if (startsWith("https://mad.labpro.hmif.dev")) this else ""
    } else if (startsWith("http://")) {
        ""
    } else {
        "https://mad.labpro.hmif.dev${if (startsWith("/")) this else "/$this"}"
    }
}

private fun defaultGreetingMessage(fullName: String = "there"): String {
    val firstName = firstNameOf(fullName)
    return when {
        LocalTime.now().hour < 12 -> "Good Morning, $firstName!"
        LocalTime.now().hour < 18 -> "Good Afternoon, $firstName!"
        else -> "Good Night, $firstName!"
    }
}

private fun firstNameOf(fullName: String): String {
    return fullName.split(" ").firstOrNull().orEmpty().ifBlank { "there" }
}
