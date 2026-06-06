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
    emailError: String?,
    passwordError: String?,
    feedbackMessage: String?,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onLoginClick: () -> Unit,
) {
    AndroidViewBinding(ViewAuthBinding::inflate) {
        if (emailInput.text?.toString() != email) {
            emailInput.setText(email)
            emailInput.setSelection(email.length)
        }

        if (passwordInput.text?.toString() != password) {
            passwordInput.setText(password)
            passwordInput.setSelection(password.length)
        }

        if (emailInput.getTag(R.id.tag_auth_email_watcher) != true) {
            emailInput.doAfterTextChanged { onEmailChanged(it?.toString().orEmpty()) }
            emailInput.setTag(R.id.tag_auth_email_watcher, true)
        }

        if (passwordInput.getTag(R.id.tag_auth_password_watcher) != true) {
            passwordInput.doAfterTextChanged { onPasswordChanged(it?.toString().orEmpty()) }
            passwordInput.setTag(R.id.tag_auth_password_watcher, true)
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

        emailContainer.setBackgroundResource(
            if (emailError.isNullOrBlank()) R.drawable.bg_input_box else R.drawable.bg_input_box_error,
        )
        emailErrorText.visibility = if (emailError.isNullOrBlank()) View.GONE else View.VISIBLE
        emailErrorText.text = emailError.orEmpty()

        passwordContainer.setBackgroundResource(
            if (passwordError.isNullOrBlank()) R.drawable.bg_input_box else R.drawable.bg_input_box_error,
        )
        passwordErrorText.visibility = if (passwordError.isNullOrBlank()) View.GONE else View.VISIBLE
        passwordErrorText.text = passwordError.orEmpty()

        if (feedbackMessage.isNullOrBlank()) {
            feedbackText.visibility = View.GONE
        } else {
            feedbackText.visibility = View.VISIBLE
            feedbackText.text = feedbackMessage
        }
    }
}
