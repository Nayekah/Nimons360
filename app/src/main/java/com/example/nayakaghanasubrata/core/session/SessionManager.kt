package com.example.nayakaghanasubrata.core.session

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.format.DateTimeParseException

private val Context.dataStore by preferencesDataStore(name = "session")

class SessionManager(private val context: Context) {

    private val tokenKey = stringPreferencesKey("token")
    private val userNameKey = stringPreferencesKey("user_name")
    private val userEmailKey = stringPreferencesKey("user_email")
    private val userNimKey = stringPreferencesKey("user_nim")

    private val tokenExpiresAtKey = stringPreferencesKey("expires_at")

    val tokenFlow: Flow<String?> = context.dataStore.data.map { prefs -> prefs[tokenKey] }

    suspend fun getTokenOnce(): String? = tokenFlow.first()

    suspend fun saveToken(token: String) {
        context.dataStore.edit { prefs ->
            prefs[tokenKey] = token
        }
    }

    suspend fun saveTokenExpiresAt(expiresAt: String) {
        context.dataStore.edit { prefs ->
            prefs[tokenExpiresAtKey] = expiresAt
        }
    }

    suspend fun getTokenExpiresAtOnce(): String? {
        return context.dataStore.data.map { it[tokenExpiresAtKey] }.first()
    }

    suspend fun isSessionExpiredNow(bufferSeconds: Long = 30L): Boolean {
        val token = getTokenOnce()
        val expiresAt = getTokenExpiresAtOnce()

        if (token.isNullOrBlank() || expiresAt.isNullOrBlank()) {
            return true
        }

        return isExpired(expiresAt = expiresAt, bufferSeconds = bufferSeconds)
    }

    suspend fun getValidTokenOrNull(bufferSeconds: Long = 30L): String? {
        val token = getTokenOnce()
        val expiresAt = getTokenExpiresAtOnce()

        if (token.isNullOrBlank() || expiresAt.isNullOrBlank()) {
            return null
        }

        return if (isExpired(expiresAt = expiresAt, bufferSeconds = bufferSeconds)) {
            null
        } else {
            token
        }
    }

    suspend fun saveUserData(
        name: String,
        email: String,
        nim: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[userNameKey] = name
            prefs[userEmailKey] = email
            prefs[userNimKey] = nim
        }
    }

    suspend fun getUserName(): String? {
        return context.dataStore.data.map { it[userNameKey] }.first()
    }

    suspend fun getUserEmail(): String? {
        return context.dataStore.data.map { it[userEmailKey] }.first()
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(tokenKey)
            prefs.remove(tokenExpiresAtKey)
            prefs.remove(userNameKey)
            prefs.remove(userEmailKey)
            prefs.remove(userNimKey)
        }
    }

    private fun isExpired(expiresAt: String, bufferSeconds: Long): Boolean {
        return try {
            val expiresAtInstant = Instant.parse(expiresAt)
            val threshold = Instant.now().plusSeconds(bufferSeconds)
            !threshold.isBefore(expiresAtInstant)
        } catch (_: DateTimeParseException) {
            true
        }
    }
}
