package com.example.nayakaghanasubrata.core.session

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.format.DateTimeParseException

private val Context.dataStore by preferencesDataStore(name = "session")

class SessionManager(private val context: Context) {

    private val appContext = context.applicationContext

    private val securePrefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            appContext,
            SECURE_PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private val userNameKey = stringPreferencesKey("user_name")
    private val userEmailKey = stringPreferencesKey("user_email")
    private val userNimKey = stringPreferencesKey("user_nim")

    val tokenFlow: Flow<String?> = callbackFlow {
        trySend(getSecureToken())

        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SECURE_TOKEN_KEY) {
                trySend(getSecureToken())
            }
        }

        securePrefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { securePrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    suspend fun getTokenOnce(): String? {
        return getSecureToken()
    }

    suspend fun saveToken(token: String) {
        securePrefs.edit().putString(SECURE_TOKEN_KEY, token).apply()
    }

    suspend fun saveTokenExpiresAt(expiresAt: String) {
        securePrefs.edit().putString(SECURE_EXPIRES_AT_KEY, expiresAt).apply()
    }

    suspend fun getTokenExpiresAtOnce(): String? {
        return getSecureExpiresAt()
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
        securePrefs.edit()
            .remove(SECURE_TOKEN_KEY)
            .remove(SECURE_EXPIRES_AT_KEY)
            .apply()

        context.dataStore.edit { prefs ->
            prefs.remove(userNameKey)
            prefs.remove(userEmailKey)
            prefs.remove(userNimKey)
        }
    }

    private fun getSecureToken(): String? = securePrefs.getString(SECURE_TOKEN_KEY, null)

    private fun getSecureExpiresAt(): String? = securePrefs.getString(SECURE_EXPIRES_AT_KEY, null)

    private fun isExpired(expiresAt: String, bufferSeconds: Long): Boolean {
        return try {
            val expiresAtInstant = Instant.parse(expiresAt)
            val threshold = Instant.now().plusSeconds(bufferSeconds)
            !threshold.isBefore(expiresAtInstant)
        } catch (_: DateTimeParseException) {
            true
        }
    }

    companion object {
        private const val SECURE_PREFS_FILE = "secure_session"
        private const val SECURE_TOKEN_KEY = "token"
        private const val SECURE_EXPIRES_AT_KEY = "expires_at"
    }
}
