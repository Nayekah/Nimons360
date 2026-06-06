package com.example.nayakaghanasubrata.feature.family.presentation

import android.content.Intent
import android.graphics.BitmapFactory
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.nayakaghanasubrata.R
import com.example.nayakaghanasubrata.core.network.FamilyDetailDto
import com.example.nayakaghanasubrata.core.network.FamilyMemberDto
import com.example.nayakaghanasubrata.core.ui.AppConfirmationDialog
import com.example.nayakaghanasubrata.core.ui.AppInputDialog
import java.net.URL
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyDetailScreen(
    family: FamilyDetailDto,
    joinDialogVisible: Boolean,
    leaveDialogVisible: Boolean,
    joinFamilyCodeInput: String,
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
    var manualMessageSheetVisible by rememberSaveable { mutableStateOf(false) }
    var manualMessage by rememberSaveable { mutableStateOf("") }
    var greetingMemberId by rememberSaveable { mutableStateOf<Int?>(null) }
    var greetingMemberName by rememberSaveable { mutableStateOf("") }
    var greetingMessage by rememberSaveable { mutableStateOf(defaultGreetingMessage()) }

    if (joinDialogVisible) {
        AppInputDialog(
            title = "Join ${family.name}",
            message = "Enter the 6-character code shared with you by someone in this family.",
            value = joinFamilyCodeInput,
            onValueChange = onJoinFamilyCodeChanged,
            label = "Family Code",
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

    if (manualMessageSheetVisible) {
        ModalBottomSheet(onDismissRequest = { manualMessageSheetVisible = false }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text("Send family broadcast", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = manualMessage,
                    onValueChange = { manualMessage = it.take(200) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Message") },
                    minLines = 3,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            onSendFamilyBroadcast(manualMessage)
                            manualMessageSheetVisible = false
                            manualMessage = ""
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
        ModalBottomSheet(onDismissRequest = { greetingMemberId = null }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text("Send greeting", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Send a quick message to $greetingMemberName.", color = Color(0xFF5C5870))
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
                    onValueChange = { greetingMessage = it.take(200) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Greeting message") },
                    minLines = 2,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            greetingMemberId?.let { onSendGreetingToMember(it, greetingMessage) }
                            greetingMemberId = null
                            greetingMessage = defaultGreetingMessage(greetingMemberName)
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
            .fillMaxSize()
            .background(Color(0xFFF4F3F8))
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp)
            .navigationBarsPadding(),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFFF8F7FA),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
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

        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            FamilyInfoPanel(
                family = family,
                onOpenJoinDialog = onOpenJoinDialog,
            )

            if (family.isMember) {
                Spacer(modifier = Modifier.height(20.dp))
                SectionLabel(
                    title = "Actions",
                    subtitle = "Reach your family quickly from here",
                )
                Spacer(modifier = Modifier.height(12.dp))
                ActionsPanel(
                    onSendMessage = { manualMessageSheetVisible = true },
                    onShareFamilyLink = {
                        val deepLink = "nimons360://family/${family.id}?code=${family.familyCode.orEmpty()}"
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Join ${family.name} on Nimons360.\n$deepLink",
                            )
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Family Link"))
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
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE5E1EC)),
            ) {
                Column {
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
                            HorizontalDivider(color = Color(0xFFF0ECF4))
                        }
                    }
                }
            }

            if (family.isMember) {
                Spacer(modifier = Modifier.height(18.dp))
                OutlinedButton(
                    onClick = onOpenLeaveDialog,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFFE4C7CC)),
                ) {
                    Text(
                        text = "Leave this family",
                        color = Color(0xFFB12B2B),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionsPanel(
    onSendMessage: () -> Unit,
    onShareFamilyLink: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE5E1EC)),
    ) {
        Column {
            ActionRow(
                title = "Send Message",
                subtitle = "Broadcast a message to your family members",
                onClick = onSendMessage,
            )
            HorizontalDivider(color = Color(0xFFF0ECF4))
            ActionRow(
                title = "Share Family Link",
                subtitle = "Open Android Sharesheet with your deep link",
                onClick = onShareFamilyLink,
            )
        }
    }
}

@Composable
private fun ActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        border = null,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 6.dp),
        ) {
            Text(text = title, color = Color(0xFF1E1D26), fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, color = Color(0xFF7A7689), style = MaterialTheme.typography.bodySmall)
        }
        Text(">", color = Color(0xFFB5AFBC), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FamilyInfoPanel(
    family: FamilyDetailDto,
    onOpenJoinDialog: () -> Unit,
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE5E1EC)),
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
                        color = Color(0xFF6A6777),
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
                    color = Color(0xFF666373),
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
    subtitle: String,
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF1E1D26),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF5C5870),
        )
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
                    color = Color(0xFF666373),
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
                    color = Color(0xFF666373),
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
                    contentDescription = "${member.fullName} profile photo"
                }
            },
            update = { imageView ->
                imageView.loadRemoteProfileImage(imageUrl)
            },
            modifier = Modifier.size(42.dp),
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
    return if (startsWith("http://") || startsWith("https://")) {
        this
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
