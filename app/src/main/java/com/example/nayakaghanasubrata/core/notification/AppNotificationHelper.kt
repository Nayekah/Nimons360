package com.example.nayakaghanasubrata.core.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.nayakaghanasubrata.MainActivity
import com.example.nayakaghanasubrata.R

object AppNotificationHelper {

    const val CHANNEL_PRESENCE = "presence_sync"
    const val CHANNEL_CUSTOM_PIN = "custom_pin_download_v2"
    const val CHANNEL_FCM = "family_notifications"

    const val ID_PRESENCE = 2001
    const val ID_CUSTOM_PIN = 2002

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = context.getSystemService(NotificationManager::class.java)
        val channels = listOf(
            NotificationChannel(
                CHANNEL_PRESENCE,
                "Location sharing",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Background location sharing and websocket presence"
            },
            NotificationChannel(
                CHANNEL_CUSTOM_PIN,
                "Custom pin downloads",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Foreground downloads for custom map pins"
            },
            NotificationChannel(
                CHANNEL_FCM,
                "Family notifications",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Family broadcast and greeting notifications"
            },
        )
        manager.createNotificationChannels(channels)
    }

    fun buildPresenceNotification(context: Context, contentText: String): Notification {
        return NotificationCompat.Builder(context, CHANNEL_PRESENCE)
            .setSmallIcon(R.drawable.ic_my_location)
            .setContentTitle("Location sharing active")
            .setContentText(contentText)
            .setOngoing(true)
            .setContentIntent(buildLaunchPendingIntent(context))
            .build()
    }

    fun buildCustomPinResultNotification(
        context: Context,
        title: String,
        contentText: String,
    ): Notification {
        return NotificationCompat.Builder(context, CHANNEL_CUSTOM_PIN)
            .setSmallIcon(R.drawable.ic_family_pin_filled)
            .setContentTitle(title)
            .setContentText(contentText)
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(buildLaunchPendingIntent(context))
            .build()
    }

    fun buildCustomPinProgressNotification(
        context: Context,
        title: String,
        progress: Int,
        indeterminate: Boolean,
    ): Notification {
        return NotificationCompat.Builder(context, CHANNEL_CUSTOM_PIN)
            .setSmallIcon(R.drawable.ic_family_pin_outline)
            .setContentTitle(title)
            .setContentText(if (indeterminate) "Preparing download" else "Download progress: $progress%")
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, progress, indeterminate)
            .setContentIntent(buildLaunchPendingIntent(context))
            .build()
    }

    fun showFamilyNotification(context: Context, title: String, body: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL_FCM)
            .setSmallIcon(R.drawable.ic_family_pin_filled)
            .setContentTitle(title.ifBlank { "Family Notification" })
            .setContentText(body.ifBlank { "You received a new family message." })
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(buildLaunchPendingIntent(context))
            .build()

        NotificationManagerCompat.from(context).notify(body.hashCode(), notification)
    }

    private fun buildLaunchPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
