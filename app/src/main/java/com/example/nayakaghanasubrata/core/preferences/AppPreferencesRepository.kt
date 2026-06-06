package com.example.nayakaghanasubrata.core.preferences

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class AppPreferencesRepository(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    val notificationEnabledFlow: Flow<Boolean> = booleanFlow(KEY_NOTIFICATION_ENABLED, true)
    val shareLocationEnabledFlow: Flow<Boolean> = booleanFlow(KEY_SHARE_LOCATION_ENABLED, true)
    val selectedCustomPinFlow: Flow<String?> = stringFlow(KEY_SELECTED_CUSTOM_PIN)
    val downloadedCustomPinsFlow: Flow<Set<String>> = stringSetFlow(KEY_DOWNLOADED_CUSTOM_PINS)

    fun isNotificationEnabled(): Boolean = preferences.getBoolean(KEY_NOTIFICATION_ENABLED, true)

    fun setNotificationEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_NOTIFICATION_ENABLED, enabled).apply()
    }

    fun isShareLocationEnabled(): Boolean = preferences.getBoolean(KEY_SHARE_LOCATION_ENABLED, true)

    fun setShareLocationEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_SHARE_LOCATION_ENABLED, enabled).apply()
    }

    fun getSelectedCustomPin(): String? = preferences.getString(KEY_SELECTED_CUSTOM_PIN, null)

    fun setSelectedCustomPin(pinId: String?) {
        preferences.edit().putString(KEY_SELECTED_CUSTOM_PIN, pinId).apply()
    }

    fun getDownloadedCustomPins(): Set<String> {
        return preferences.getStringSet(KEY_DOWNLOADED_CUSTOM_PINS, emptySet()).orEmpty()
    }

    fun markCustomPinDownloaded(pinId: String) {
        val updated = getDownloadedCustomPins().toMutableSet().apply { add(pinId) }
        preferences.edit().putStringSet(KEY_DOWNLOADED_CUSTOM_PINS, updated).apply()
    }

    private fun booleanFlow(key: String, defaultValue: Boolean): Flow<Boolean> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (changedKey == key) {
                trySend(preferences.getBoolean(key, defaultValue))
            }
        }
        trySend(preferences.getBoolean(key, defaultValue))
        preferences.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    private fun stringFlow(key: String): Flow<String?> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (changedKey == key) {
                trySend(preferences.getString(key, null))
            }
        }
        trySend(preferences.getString(key, null))
        preferences.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    private fun stringSetFlow(key: String): Flow<Set<String>> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (changedKey == key) {
                trySend(preferences.getStringSet(key, emptySet()).orEmpty())
            }
        }
        trySend(preferences.getStringSet(key, emptySet()).orEmpty())
        preferences.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    companion object {
        private const val PREFERENCES_NAME = "app_preferences"
        private const val KEY_NOTIFICATION_ENABLED = "notification_enabled"
        private const val KEY_SHARE_LOCATION_ENABLED = "share_location_enabled"
        private const val KEY_SELECTED_CUSTOM_PIN = "selected_custom_pin"
        private const val KEY_DOWNLOADED_CUSTOM_PINS = "downloaded_custom_pins"
    }
}
