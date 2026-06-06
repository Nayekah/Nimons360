package com.example.nayakaghanasubrata.core.session

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.Instant

private val Context.legacySessionDataStore by preferencesDataStore(name = "session")

class SessionManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val encryptedPreferences by lazy { createEncryptedPreferences() }

    init {
        runBlocking {
            migrateLegacySessionIfNeeded()
        }
    }

    val tokenFlow: Flow<String?> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == TOKEN_KEY) {
                trySend(readString(TOKEN_KEY))
            }
        }

        trySend(readString(TOKEN_KEY))
        encryptedPreferences.registerOnSharedPreferenceChangeListener(listener)

        awaitClose {
            encryptedPreferences.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }.distinctUntilChanged()

    suspend fun getTokenOnce(): String? = readString(TOKEN_KEY)

    suspend fun saveToken(token: String) {
        encryptedPreferences.edit {
            putString(TOKEN_KEY, token)
        }
    }

    suspend fun saveSession(token: String, expiresAt: String) {
        encryptedPreferences.edit {
            putString(TOKEN_KEY, token)
            putString(EXPIRES_AT_KEY, expiresAt)
        }
    }

    suspend fun saveTokenExpiresAt(expiresAt: String) {
        encryptedPreferences.edit {
            putString(EXPIRES_AT_KEY, expiresAt)
        }
    }

    suspend fun getTokenExpiresAtOnce(): String? = readString(EXPIRES_AT_KEY)

    suspend fun isSessionExpiredNow(bufferSeconds: Long = 30L): Boolean {
        val token = getTokenOnce()
        val expiresAt = getTokenExpiresAtOnce()

        if (token.isNullOrBlank() || expiresAt.isNullOrBlank()) {
            return true
        }

        return isExpired(expiresAt, bufferSeconds)
    }

    suspend fun getValidTokenOrNull(bufferSeconds: Long = 30L): String? {
        val token = getTokenOnce()
        val expiresAt = getTokenExpiresAtOnce()

        if (token.isNullOrBlank() || expiresAt.isNullOrBlank()) {
            return null
        }

        return if (isExpired(expiresAt, bufferSeconds)) null else token
    }

    suspend fun saveUserData(
        name: String,
        email: String,
        nim: String,
        profileImageUrl: String? = null,
    ) {
        encryptedPreferences.edit {
            putString(USER_NAME_KEY, name)
            putString(USER_EMAIL_KEY, email)
            putString(USER_NIM_KEY, nim)
            if (profileImageUrl.isNullOrBlank()) {
                remove(USER_PROFILE_IMAGE_URL_KEY)
            } else {
                putString(USER_PROFILE_IMAGE_URL_KEY, profileImageUrl)
            }
        }
    }

    suspend fun getUserName(): String? = readString(USER_NAME_KEY)

    suspend fun getUserEmail(): String? = readString(USER_EMAIL_KEY)

    suspend fun getUserProfileImageUrl(): String? = readString(USER_PROFILE_IMAGE_URL_KEY)

    suspend fun getUserProfileImageVersion(): String? = readString(USER_PROFILE_IMAGE_VERSION_KEY)

    suspend fun touchUserProfileImageVersion(): String {
        val version = System.currentTimeMillis().toString()
        encryptedPreferences.edit {
            putString(USER_PROFILE_IMAGE_VERSION_KEY, version)
        }
        return version
    }

    suspend fun clearSession() {
        encryptedPreferences.edit {
            remove(TOKEN_KEY)
            remove(EXPIRES_AT_KEY)
            remove(USER_NAME_KEY)
            remove(USER_EMAIL_KEY)
            remove(USER_NIM_KEY)
            remove(USER_PROFILE_IMAGE_URL_KEY)
            remove(USER_PROFILE_IMAGE_VERSION_KEY)
        }
    }

    private fun readString(key: String): String? = encryptedPreferences.getString(key, null)

    private fun isExpired(expiresAt: String, bufferSeconds: Long): Boolean {
        return runCatching {
            val expiresAtInstant = Instant.parse(expiresAt)
            val threshold = Instant.now().plusSeconds(bufferSeconds)
            !threshold.isBefore(expiresAtInstant)
        }.getOrDefault(true)
    }

    private suspend fun migrateLegacySessionIfNeeded() {
        if (encryptedPreferences.getBoolean(MIGRATION_COMPLETE_KEY, false)) {
            return
        }

        val legacyPreferences = appContext.legacySessionDataStore.data.first()
        val hasSecureSession = encryptedPreferences.contains(TOKEN_KEY) ||
            encryptedPreferences.contains(USER_NAME_KEY) ||
            encryptedPreferences.contains(USER_EMAIL_KEY) ||
            encryptedPreferences.contains(USER_NIM_KEY)

        if (!hasSecureSession) {
            encryptedPreferences.edit {
                legacyPreferences[LEGACY_TOKEN_KEY]?.let { putString(TOKEN_KEY, it) }
                legacyPreferences[LEGACY_USER_NAME_KEY]?.let { putString(USER_NAME_KEY, it) }
                legacyPreferences[LEGACY_USER_EMAIL_KEY]?.let { putString(USER_EMAIL_KEY, it) }
                legacyPreferences[LEGACY_USER_NIM_KEY]?.let { putString(USER_NIM_KEY, it) }
                putBoolean(MIGRATION_COMPLETE_KEY, true)
            }
        } else {
            encryptedPreferences.edit {
                putBoolean(MIGRATION_COMPLETE_KEY, true)
            }
        }

        if (legacyPreferences.asMap().isNotEmpty()) {
            appContext.legacySessionDataStore.edit { preferences: androidx.datastore.preferences.core.MutablePreferences ->
                preferences.remove(LEGACY_TOKEN_KEY)
                preferences.remove(LEGACY_USER_NAME_KEY)
                preferences.remove(LEGACY_USER_EMAIL_KEY)
                preferences.remove(LEGACY_USER_NIM_KEY)
            }
        }
    }

    private fun createEncryptedPreferences(): SharedPreferences {
        val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)

        return runCatching {
            buildEncryptedPreferences(masterKeyAlias)
        }.getOrElse { error ->
            // Backup restore or device keystore changes can leave old encrypted data unreadable.
            Log.w(TAG, "Encrypted session store unavailable, clearing persisted session", error)
            appContext.deleteSharedPreferences(PREFERENCES_NAME)
            buildEncryptedPreferences(masterKeyAlias)
        }
    }

    private fun buildEncryptedPreferences(masterKeyAlias: String): SharedPreferences {
        return EncryptedSharedPreferences.create(
            PREFERENCES_NAME,
            masterKeyAlias,
            appContext,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    companion object {
        private const val TAG = "SessionManager"
        private const val PREFERENCES_NAME = "secure_session"
        private const val TOKEN_KEY = "token"
        private const val EXPIRES_AT_KEY = "expires_at"
        private const val USER_NAME_KEY = "user_name"
        private const val USER_EMAIL_KEY = "user_email"
        private const val USER_NIM_KEY = "user_nim"
        private const val USER_PROFILE_IMAGE_URL_KEY = "user_profile_image_url"
        private const val USER_PROFILE_IMAGE_VERSION_KEY = "user_profile_image_version"
        private const val MIGRATION_COMPLETE_KEY = "migration_complete"

        private val LEGACY_TOKEN_KEY = stringPreferencesKey(TOKEN_KEY)
        private val LEGACY_USER_NAME_KEY = stringPreferencesKey(USER_NAME_KEY)
        private val LEGACY_USER_EMAIL_KEY = stringPreferencesKey(USER_EMAIL_KEY)
        private val LEGACY_USER_NIM_KEY = stringPreferencesKey(USER_NIM_KEY)
    }
}
