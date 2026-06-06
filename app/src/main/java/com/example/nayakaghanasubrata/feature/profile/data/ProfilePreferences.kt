package com.example.nayakaghanasubrata.feature.profile.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class ProfilePreferences(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    val notificationsEnabledFlow: Flow<Boolean> = booleanFlow(
        key = NOTIFICATIONS_ENABLED_KEY,
        defaultValue = true,
    )

    val shareLocationEnabledFlow: Flow<Boolean> = booleanFlow(
        key = SHARE_LOCATION_ENABLED_KEY,
        defaultValue = true,
    )

    fun areNotificationsEnabled(): Boolean =
        preferences.getBoolean(NOTIFICATIONS_ENABLED_KEY, true)

    fun isShareLocationEnabled(): Boolean =
        preferences.getBoolean(SHARE_LOCATION_ENABLED_KEY, true)

    fun setNotificationsEnabled(enabled: Boolean) {
        preferences.edit { putBoolean(NOTIFICATIONS_ENABLED_KEY, enabled) }
    }

    fun setShareLocationEnabled(enabled: Boolean) {
        preferences.edit { putBoolean(SHARE_LOCATION_ENABLED_KEY, enabled) }
    }

    private fun booleanFlow(key: String, defaultValue: Boolean): Flow<Boolean> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (changedKey == key) {
                trySend(preferences.getBoolean(key, defaultValue))
            }
        }

        trySend(preferences.getBoolean(key, defaultValue))
        preferences.registerOnSharedPreferenceChangeListener(listener)

        awaitClose {
            preferences.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }.distinctUntilChanged()

    companion object {
        private const val PREFERENCES_NAME = "profile_preferences"
        private const val NOTIFICATIONS_ENABLED_KEY = "notifications_enabled"
        private const val SHARE_LOCATION_ENABLED_KEY = "share_location_enabled"
    }
}
