package com.example.nayakaghanasubrata.core.session

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.runBlocking

class SessionManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val securePreferences by lazy {
        appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }

    init {
        runBlocking {
            ensureStoreReady()
        }
    }

    val tokenFlow: Flow<String?> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == TOKEN_KEY) {
                trySend(readString(TOKEN_KEY))
            }
        }

        trySend(readString(TOKEN_KEY))
        securePreferences.registerOnSharedPreferenceChangeListener(listener)

        awaitClose {
            securePreferences.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }.distinctUntilChanged()

    suspend fun getTokenOnce(): String? = readString(TOKEN_KEY)

    suspend fun saveToken(token: String) {
        securePreferences.edit {
            putString(TOKEN_KEY, token)
        }
    }

    suspend fun saveUserData(
        userId: String,
        name: String,
        email: String,
        nim: String
    ) {
        securePreferences.edit {
            putString(USER_ID_KEY, userId)
            putString(USER_NAME_KEY, name)
            putString(USER_EMAIL_KEY, email)
            putString(USER_NIM_KEY, nim)
        }
    }

    suspend fun getUserId(): String? = readString(USER_ID_KEY)

    suspend fun getUserName(): String? = readString(USER_NAME_KEY)

    suspend fun getUserEmail(): String? = readString(USER_EMAIL_KEY)

    suspend fun clearSession() {
        securePreferences.edit {
            remove(TOKEN_KEY)
            remove(USER_ID_KEY)
            remove(USER_NAME_KEY)
            remove(USER_EMAIL_KEY)
            remove(USER_NIM_KEY)
        }
    }

    private fun readString(key: String): String? = securePreferences.getString(key, null)

    private fun ensureStoreReady() {
        if (!securePreferences.contains(MIGRATION_COMPLETE_KEY)) {
            securePreferences.edit { putBoolean(MIGRATION_COMPLETE_KEY, true) }
        }
    }

    companion object {
        private const val TAG = "SessionManager"
        private const val PREFERENCES_NAME = "secure_session"
        private const val TOKEN_KEY = "token"
        private const val USER_ID_KEY = "user_id"
        private const val USER_NAME_KEY = "user_name"
        private const val USER_EMAIL_KEY = "user_email"
        private const val USER_NIM_KEY = "user_nim"
        private const val MIGRATION_COMPLETE_KEY = "migration_complete"
    }
}
