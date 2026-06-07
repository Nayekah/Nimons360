package com.example.nayakaghanasubrata.feature.auth.data

import android.content.Context
import androidx.core.content.edit

class LoginRateLimiter(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    fun currentState(): LoginRateLimitState {
        val now = System.currentTimeMillis()
        val lockedUntil = preferences.getLong(LOCKED_UNTIL_KEY, 0L)

        if (lockedUntil > now) {
            return LoginRateLimitState(
                isLocked = true,
                remainingMillis = lockedUntil - now,
                remainingAttempts = 0,
            )
        }

        if (lockedUntil > 0L) {
            reset()
        }

        val failedAttempts = preferences.getInt(FAILED_ATTEMPTS_KEY, 0)
        return LoginRateLimitState(
            isLocked = false,
            remainingMillis = 0L,
            remainingAttempts = (MAX_FAILED_ATTEMPTS - failedAttempts).coerceAtLeast(0),
        )
    }

    fun recordFailedAttempt(): LoginRateLimitState {
        val currentState = currentState()
        if (currentState.isLocked) {
            return currentState
        }

        val failedAttempts = preferences.getInt(FAILED_ATTEMPTS_KEY, 0) + 1
        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
            val lockedUntil = System.currentTimeMillis() + LOCKOUT_DURATION_MS
            preferences.edit {
                putInt(FAILED_ATTEMPTS_KEY, MAX_FAILED_ATTEMPTS)
                putLong(LOCKED_UNTIL_KEY, lockedUntil)
            }
            return LoginRateLimitState(
                isLocked = true,
                remainingMillis = LOCKOUT_DURATION_MS,
                remainingAttempts = 0,
            )
        }

        preferences.edit {
            putInt(FAILED_ATTEMPTS_KEY, failedAttempts)
            remove(LOCKED_UNTIL_KEY)
        }
        return LoginRateLimitState(
            isLocked = false,
            remainingMillis = 0L,
            remainingAttempts = MAX_FAILED_ATTEMPTS - failedAttempts,
        )
    }

    fun reset() {
        preferences.edit {
            remove(FAILED_ATTEMPTS_KEY)
            remove(LOCKED_UNTIL_KEY)
        }
    }

    companion object {
        private const val PREFERENCES_NAME = "login_rate_limit"
        private const val FAILED_ATTEMPTS_KEY = "failed_attempts"
        private const val LOCKED_UNTIL_KEY = "locked_until"
        private const val MAX_FAILED_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 20 * 60 * 1000L
    }
}

data class LoginRateLimitState(
    val isLocked: Boolean,
    val remainingMillis: Long,
    val remainingAttempts: Int,
)
