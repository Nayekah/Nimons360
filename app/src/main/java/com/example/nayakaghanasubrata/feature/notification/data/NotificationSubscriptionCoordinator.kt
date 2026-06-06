package com.example.nayakaghanasubrata.feature.notification.data

import android.content.Context
import android.util.Log
import com.example.nayakaghanasubrata.core.preferences.AppPreferencesRepository
import com.example.nayakaghanasubrata.core.session.SessionManager
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object NotificationSubscriptionCoordinator {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun sync(context: Context) {
        val appContext = context.applicationContext
        val preferencesRepository = AppPreferencesRepository(appContext)
        val sessionManager = SessionManager(appContext)
        val notificationRepository = NotificationRepository(sessionManager)

        scope.launch {
            val validToken = sessionManager.getValidTokenOrNull()
            if (validToken.isNullOrBlank()) {
                Log.d(TAG, "Skipping notification sync: no logged-in session")
                return@launch
            }

            if (!preferencesRepository.isNotificationEnabled()) {
                runCatching { notificationRepository.unsubscribeToken() }
                    .onFailure { Log.w(TAG, "Failed to unsubscribe device token", it) }
                return@launch
            }

            runCatching { FirebaseMessaging.getInstance() }
                .onFailure { Log.w(TAG, "Firebase Messaging unavailable", it) }
                .onSuccess { messaging ->
                    messaging.token
                        .addOnSuccessListener { token ->
                            scope.launch {
                                runCatching { notificationRepository.subscribeToken(token) }
                                    .onFailure { Log.w(TAG, "Failed to subscribe device token", it) }
                            }
                        }
                        .addOnFailureListener { error ->
                            Log.w(TAG, "Failed to fetch FCM token", error)
                        }
                }
        }
    }

    suspend fun unsubscribeBeforeLogout(context: Context) {
        val appContext = context.applicationContext
        val sessionManager = SessionManager(appContext)
        val notificationRepository = NotificationRepository(sessionManager)
        runCatching { notificationRepository.unsubscribeToken() }
            .onFailure { Log.w(TAG, "Failed to unsubscribe before logout", it) }
    }

    private const val TAG = "NotifSubCoordinator"
}
