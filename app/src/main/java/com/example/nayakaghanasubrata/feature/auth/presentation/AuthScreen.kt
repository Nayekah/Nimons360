package com.example.nayakaghanasubrata.feature.auth.presentation

import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.viewinterop.AndroidViewBinding
import androidx.core.widget.doAfterTextChanged
import com.example.nayakaghanasubrata.R
import com.example.nayakaghanasubrata.databinding.ViewAuthBinding

@Composable
fun AuthScreen(
    loading: Boolean,
    email: String,
    password: String,
    feedbackMessage: String?,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onLoginClick: () -> Unit,
) {
    AndroidViewBinding(ViewAuthBinding::inflate) {
        val watcherTag = "text_watcher_bound"

        if (emailInput.text?.toString() != email) {
            emailInput.setText(email)
            emailInput.setSelection(email.length)
        }

        if (passwordInput.text?.toString() != password) {
            passwordInput.setText(password)
            passwordInput.setSelection(password.length)
        }

        if (emailInput.getTag() != watcherTag) {
            emailInput.doAfterTextChanged { onEmailChanged(it?.toString().orEmpty()) }
            emailInput.setTag(watcherTag)
        }

        if (passwordInput.getTag() != watcherTag) {
            passwordInput.doAfterTextChanged { onPasswordChanged(it?.toString().orEmpty()) }
            passwordInput.setTag(watcherTag)
        }

        var isPasswordVisible = passwordInput.transformationMethod is HideReturnsTransformationMethod
        fun applyPasswordVisibilityState() {
            passwordInput.transformationMethod = if (isPasswordVisible) {
                HideReturnsTransformationMethod.getInstance()
            } else {
                PasswordTransformationMethod.getInstance()
            }
            passwordToggle.setImageResource(
                if (isPasswordVisible) R.drawable.ic_visibility else R.drawable.ic_visibility_off,
            )
            passwordToggle.contentDescription = if (isPasswordVisible) {
                "Hide password"
            } else {
                "Show password"
            }
        }
        applyPasswordVisibilityState()

        passwordToggle.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            applyPasswordVisibilityState()
            passwordInput.setSelection(passwordInput.text?.length ?: 0)
        }

        signInButton.isEnabled = !loading
        signInButton.setOnClickListener { onLoginClick() }

        if (feedbackMessage.isNullOrBlank()) {
            feedbackText.visibility = View.GONE
        } else {
            feedbackText.visibility = View.VISIBLE
            feedbackText.text = feedbackMessage
        }
    }
}
