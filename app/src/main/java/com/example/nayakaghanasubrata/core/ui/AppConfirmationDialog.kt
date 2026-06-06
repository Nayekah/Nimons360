package com.example.nayakaghanasubrata.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.unit.dp

@Composable
fun AppConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Cancel",
    isDestructive: Boolean = false,
    badgeLabel: String = if (isDestructive) "Confirm" else "Ready",
) {
    AppDialogScaffold(
        title = title,
        message = message,
        badgeLabel = badgeLabel,
        onDismiss = onDismiss,
    ) {
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .weight(1f)
                .height(50.dp),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)),
        ) {
            Text(dismissLabel)
        }
        Button(
            onClick = onConfirm,
            modifier = Modifier
                .weight(1f)
                .height(50.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isDestructive) MaterialTheme.colorScheme.error else Color(0xFF1565C0),
                contentColor = if (isDestructive) MaterialTheme.colorScheme.onError else Color.White,
            ),
        ) {
            Text(confirmLabel)
        }
    }
}

@Composable
fun AppInputDialog(
    title: String,
    message: String,
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    errorMessage: String? = null,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Cancel",
    badgeLabel: String = "Invitation",
) {
    AppDialogScaffold(
        title = title,
        message = message,
        badgeLabel = badgeLabel,
        onDismiss = onDismiss,
        body = {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                isError = errorMessage != null,
                colors = whiteTextFieldColors(),
            )
            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = errorMessage,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD32F2F),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
    ) {
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .weight(1f)
                .height(50.dp),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red, containerColor = Color.White),
        ) {
            Text(dismissLabel)
        }
        Button(
            onClick = onConfirm,
            modifier = Modifier
                .weight(1f)
                .height(50.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
        ) {
            Text(confirmLabel)
        }
    }
}
@Composable
fun AppStatusDialog(
    title: String,
    message: String,
    badgeLabel: String,
    footerText: String,
    dismissible: Boolean = false,
) {
    AppDialogScaffold(
        title = title,
        message = message,
        badgeLabel = badgeLabel,
        onDismiss = {},
        dismissible = dismissible,
        body = {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFF4F7FB),
            ) {
                Text(
                    text = footerText,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        actions = null,
    )
}

@Composable
private fun AppDialogScaffold(
    title: String,
    message: String,
    badgeLabel: String,
    onDismiss: () -> Unit,
    dismissible: Boolean = true,
    body: @Composable (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = {
            if (dismissible) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = dismissible,
            usePlatformDefaultWidth = true,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(0.92f),
                shape = RoundedCornerShape(28.dp),
                color = Color.White,
                tonalElevation = 8.dp,
                shadowElevation = 18.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF1565C0).copy(alpha = 0.10f),
                    ) {
                        Text(
                            text = badgeLabel,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF1565C0),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (body != null) {
                        Spacer(modifier = Modifier.height(18.dp))
                        body()
                    }
                    if (actions != null) {
                        Spacer(modifier = Modifier.height(22.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            actions()
                        }
                    }
                }
            }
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
