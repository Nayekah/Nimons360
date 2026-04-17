package com.example.nayakaghanasubrata.feature.profile.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.viewinterop.AndroidViewBinding
import com.example.nayakaghanasubrata.databinding.ViewProfileBinding

@Composable
fun ProfileScreen(
    name: String,
    email: String,
    onEditClick: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    AndroidViewBinding(ViewProfileBinding::inflate) {
        val safeName = name.ifBlank { "User" }
        val initial = safeName.firstOrNull()?.uppercaseChar()?.toString() ?: "?"

        profileNameText.text = safeName
        profileEmailText.text = email
        avatarText.text = initial

        editProfileButton.setOnClickListener { onEditClick() }
        signOutButton.setOnClickListener { onSignOutClick() }
    }
}
