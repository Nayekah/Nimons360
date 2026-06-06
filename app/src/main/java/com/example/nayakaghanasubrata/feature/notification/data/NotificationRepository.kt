package com.example.nayakaghanasubrata.feature.notification.data

import android.util.Log
import com.example.nayakaghanasubrata.core.network.ApiClientFactory
import com.example.nayakaghanasubrata.core.network.SendFamilyNotificationRequest
import com.example.nayakaghanasubrata.core.network.SendGreetingRequest
import com.example.nayakaghanasubrata.core.network.SessionExpiredException
import com.example.nayakaghanasubrata.core.network.SubscribeDeviceTokenRequest
import com.example.nayakaghanasubrata.core.session.SessionManager
import retrofit2.HttpException

class NotificationRepository(private val sessionManager: SessionManager) {

    private val api = ApiClientFactory.createApiService(sessionManager)

    suspend fun subscribeToken(fcmToken: String): Boolean {
        return safeAuthedCall {
            api.subscribeDeviceToken(SubscribeDeviceTokenRequest(fcmToken)).data.subscribed == true
        }
    }

    suspend fun unsubscribeToken(): Boolean {
        return safeAuthedCall {
            api.unsubscribeDeviceToken().data.unsubscribed == true
        }
    }

    suspend fun sendFamilyNotification(familyId: Int, message: String): Boolean {
        return safeAuthedCall {
            api.sendFamilyNotification(
                SendFamilyNotificationRequest(
                    familyId = familyId,
                    message = message,
                ),
            ).data.sent == true
        }
    }

    suspend fun sendGreeting(familyId: Int, targetUserId: Int, message: String): Boolean {
        return safeAuthedCall {
            api.sendGreeting(
                SendGreetingRequest(
                    familyId = familyId,
                    targetUserId = targetUserId,
                    message = message,
                ),
            ).data.delivered == true
        }
    }

    private suspend fun <T> safeAuthedCall(block: suspend () -> T): T {
        try {
            return block()
        } catch (error: HttpException) {
            if (error.code() == 401) {
                Log.w(TAG, "Notification request unauthorized, clearing session")
                sessionManager.clearSession()
                throw SessionExpiredException()
            }
            throw error
        }
    }

    companion object {
        private const val TAG = "NotificationRepo"
    }
}
