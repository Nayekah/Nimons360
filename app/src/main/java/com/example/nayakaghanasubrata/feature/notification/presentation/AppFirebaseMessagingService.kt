package com.example.nayakaghanasubrata.feature.notification.presentation

import android.util.Log
import com.example.nayakaghanasubrata.core.notification.AppNotificationHelper
import com.example.nayakaghanasubrata.core.preferences.AppPreferencesRepository
import com.example.nayakaghanasubrata.core.session.SessionManager
import com.example.nayakaghanasubrata.feature.notification.data.NotificationRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppFirebaseMessagingService : FirebaseMessagingService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        AppNotificationHelper.ensureChannels(this)
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val preferencesRepository = AppPreferencesRepository(applicationContext)
        if (!preferencesRepository.isNotificationEnabled()) {
            Log.d(TAG, "Skipping FCM token sync because notifications are disabled")
            return
        }

        val sessionManager = SessionManager(applicationContext)
        val repository = NotificationRepository(sessionManager)
        scope.launch {
            val validToken = sessionManager.getValidTokenOrNull()
            if (validToken.isNullOrBlank()) {
                Log.d(TAG, "Skipping FCM token sync because there is no active session")
                return@launch
            }
            runCatching { repository.subscribeToken(token) }
                .onFailure { Log.w(TAG, "Failed to sync new FCM token", it) }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val preferencesRepository = AppPreferencesRepository(applicationContext)
        if (!preferencesRepository.isNotificationEnabled()) {
            Log.d(TAG, "Ignoring FCM payload because notifications are disabled")
            return
        }

        val title = message.notification?.title ?: message.data["title"].orEmpty()
        val body = message.notification?.body ?: message.data["body"].orEmpty()
        AppNotificationHelper.showFamilyNotification(
            context = applicationContext,
            title = title,
            body = body,
        )
    }

    companion object {
        private const val TAG = "AppFirebaseMsgSvc"
    }
}
