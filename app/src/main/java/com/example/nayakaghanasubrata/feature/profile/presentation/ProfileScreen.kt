package com.example.nayakaghanasubrata.feature.profile.presentation

import android.graphics.BitmapFactory
import android.view.View
import android.widget.ImageView
import androidx.compose.runtime.Composable
import androidx.compose.ui.viewinterop.AndroidViewBinding
import com.example.nayakaghanasubrata.databinding.ViewProfileBinding
import java.net.URL

@Composable
fun ProfileScreen(
    name: String,
    email: String,
    profileImageUrl: String?,
    notificationsEnabled: Boolean,
    shareLocationEnabled: Boolean,
    onEditClick: () -> Unit,
    onEditPhotoClick: () -> Unit,
    onNotificationsChanged: (Boolean) -> Unit,
    onShareLocationChanged: (Boolean) -> Unit,
    onAnalyticsClick: () -> Unit,
    onCustomizePinClick: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    AndroidViewBinding(ViewProfileBinding::inflate) {
        val safeName = name.ifBlank { "User" }
        val initial = safeName.firstOrNull()?.uppercaseChar()?.toString() ?: "?"

        profileNameText.text = safeName
        profileEmailText.text = email
        avatarText.text = initial
        avatarImage.loadProfileImage(profileImageUrl)

        editNameButton.setOnClickListener { onEditClick() }
        editProfilePhotoButton.setOnClickListener { onEditPhotoClick() }
        analyticsRow.setOnClickListener { onAnalyticsClick() }
        customPinRow.setOnClickListener { onCustomizePinClick() }
        signOutButton.setOnClickListener { onSignOutClick() }

        notificationSwitch.setOnCheckedChangeListener(null)
        shareLocationSwitch.setOnCheckedChangeListener(null)
        if (notificationSwitch.isChecked != notificationsEnabled) {
            notificationSwitch.isChecked = notificationsEnabled
        }
        if (shareLocationSwitch.isChecked != shareLocationEnabled) {
            shareLocationSwitch.isChecked = shareLocationEnabled
        }
        notificationSwitch.setOnCheckedChangeListener { _, isChecked ->
            onNotificationsChanged(isChecked)
        }
        shareLocationSwitch.setOnCheckedChangeListener { _, isChecked ->
            onShareLocationChanged(isChecked)
        }
    }
}

private fun ImageView.loadProfileImage(rawUrl: String?) {
    val resolvedUrl = rawUrl?.trim().orEmpty().toAbsoluteImageUrl()
    if (resolvedUrl.isBlank()) {
        tag = null
        visibility = View.GONE
        setImageDrawable(null)
        return
    }
    if (tag == resolvedUrl) {
        visibility = View.VISIBLE
        return
    }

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
            } else if (tag == resolvedUrl) {
                visibility = View.GONE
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
