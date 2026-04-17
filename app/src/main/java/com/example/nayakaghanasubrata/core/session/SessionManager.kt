package com.example.nayakaghanasubrata.core.session

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "session")

class SessionManager(private val context: Context) {

    private val tokenKey = stringPreferencesKey("token")
    private val userNameKey = stringPreferencesKey("user_name")
    private val userEmailKey = stringPreferencesKey("user_email")
    private val userNimKey = stringPreferencesKey("user_nim")

    val tokenFlow: Flow<String?> = context.dataStore.data.map { prefs -> prefs[tokenKey] }

    suspend fun getTokenOnce(): String? = tokenFlow.first()

    suspend fun saveToken(token: String) {
        context.dataStore.edit { prefs ->
            prefs[tokenKey] = token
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
            prefs.remove(userNameKey)
            prefs.remove(userEmailKey)
            prefs.remove(userNimKey)
        }
    }
}
