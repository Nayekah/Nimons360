package com.example.nayakaghanasubrata.feature.family.presentation

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.nayakaghanasubrata.R
import com.example.nayakaghanasubrata.core.network.FamilyDetailDto
import com.example.nayakaghanasubrata.core.ui.AppConfirmationDialog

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
) {
    val iconRes = FamilyIconCatalog.fromUrl(family.iconUrl)?.drawableResId ?: R.drawable.family_icon_1

    if (joinDialogVisible) {
        AlertDialog(
            onDismissRequest = onDismissJoinDialog,
            title = { Text("Join ${family.name}") },
            text = {
                Column {
                    Text(
                        text = "Enter the 6-character code shared with you by someone in this family.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = joinFamilyCodeInput,
                        onValueChange = onJoinFamilyCodeChanged,
                        label = { Text("Family Code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = onJoinFamily) {
                    Text("Join family")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissJoinDialog) {
                    Text("Cancel")
                }
            },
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
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .navigationBarsPadding(),
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.2f),
                    shape = CircleShape,
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(iconRes),
                            contentDescription = family.name,
                            modifier = Modifier.size(42.dp),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
                Spacer(modifier = Modifier.size(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = family.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (family.isMember) "You're part of this family." else "Join to see everyone in full.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                    )
                }
            }
        }

        if (family.isMember && !family.familyCode.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Invite Code",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = family.familyCode,
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                    Text(
                        text = "Share it",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        } else if (!family.isMember) {
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF7FAFF)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                ) {
                    Text(
                        text = "A few details stay hidden until you join.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onOpenJoinDialog,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Join this family")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Ask someone in the family for the 6-character code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "People in this family",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(12.dp))

        family.members.forEach { member ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (family.isMember) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(member.fullName.firstOrNull()?.uppercaseChar()?.toString() ?: "?")
                            }
                        }
                    } else {
                        Surface(
                            color = Color(0xFFE8EDF7),
                            shape = CircleShape,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = member.fullName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                    color = Color(0xFF7E8BA0),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.size(12.dp))
                    if (family.isMember) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.fullName,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = member.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.fullName,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.blur(8.dp),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = member.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.blur(8.dp),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (family.isMember) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onOpenLeaveDialog,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Leave this family")
            }
        }
    }
}
