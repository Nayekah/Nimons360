package com.example.nayakaghanasubrata.feature.map.custompin

import android.app.Service
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.example.nayakaghanasubrata.core.notification.AppNotificationHelper
import com.example.nayakaghanasubrata.core.preferences.AppPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.FileOutputStream

class CustomPinDownloadService : LifecycleService() {

    private val preferencesRepository by lazy { AppPreferencesRepository(applicationContext) }
    private val httpClient by lazy { OkHttpClient() }

    override fun onCreate() {
        super.onCreate()
        AppNotificationHelper.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val pinId = intent?.getStringExtra(EXTRA_PIN_ID)
        val pinUrl = intent?.getStringExtra(EXTRA_PIN_URL)

        if (pinId.isNullOrBlank() || pinUrl.isNullOrBlank()) {
            stopSelf()
            return Service.START_NOT_STICKY
        }

        startForeground(
            AppNotificationHelper.ID_CUSTOM_PIN,
            AppNotificationHelper.buildCustomPinProgressNotification(
                context = this,
                title = "Downloading custom pin",
                progress = 0,
                indeterminate = true,
            ),
        )

        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { downloadPin(pinId, pinUrl) }
                .onSuccess {
                    showResultNotification(
                        title = "Custom pin downloaded",
                        contentText = "${pinId.toDisplayName()} is ready to use.",
                    )
                }
                .onFailure {
                    Log.e(TAG, "Failed to download custom pin $pinId", it)
                    showResultNotification(
                        title = "Custom pin download failed",
                        contentText = "Tap download again to retry ${pinId.toDisplayName()}.",
                    )
                }
            stopSelf()
        }
        return Service.START_NOT_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    private fun downloadPin(pinId: String, pinUrl: String) {
        val request = Request.Builder().url(pinUrl).build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("Download failed with code ${response.code}")
            }

            val body = response.body ?: error("Empty response body")
            val totalBytes = body.contentLength().takeIf { it > 0 } ?: -1L
            val targetFile = CustomPinCatalog.resolveFile(applicationContext, pinId)

            body.byteStream().use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            updateProgress(((downloaded * 100) / totalBytes).toInt())
                        }
                    }
                }
            }

            preferencesRepository.markCustomPinDownloaded(pinId)
            if (preferencesRepository.getSelectedCustomPin().isNullOrBlank()) {
                preferencesRepository.setSelectedCustomPin(pinId)
            }
        }
    }

    private fun updateProgress(progress: Int) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(
            AppNotificationHelper.ID_CUSTOM_PIN,
            AppNotificationHelper.buildCustomPinProgressNotification(
                context = this,
                title = "Downloading custom pin",
                progress = progress.coerceIn(0, 100),
                indeterminate = false,
            ),
        )
    }

    private fun showResultNotification(title: String, contentText: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }

        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(
            AppNotificationHelper.ID_CUSTOM_PIN,
            AppNotificationHelper.buildCustomPinResultNotification(
                context = this,
                title = title,
                contentText = contentText,
            ),
        )
    }

    private fun String.toDisplayName(): String {
        return CustomPinCatalog.fromId(this)?.title ?: replaceFirstChar { it.uppercase() }
    }

    companion object {
        const val EXTRA_PIN_ID = "extra_pin_id"
        const val EXTRA_PIN_URL = "extra_pin_url"
        private const val TAG = "CustomPinDownloadSvc"
    }
}
