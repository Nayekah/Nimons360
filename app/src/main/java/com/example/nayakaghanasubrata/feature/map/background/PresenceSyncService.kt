package com.example.nayakaghanasubrata.feature.map.background

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.os.IBinder
import android.util.Log
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.example.nayakaghanasubrata.BuildConfig
import com.example.nayakaghanasubrata.core.battery.BatteryStatus
import com.example.nayakaghanasubrata.core.battery.BatteryStatusMonitor
import com.example.nayakaghanasubrata.core.network.NetworkMonitor
import com.example.nayakaghanasubrata.core.notification.AppNotificationHelper
import com.example.nayakaghanasubrata.core.preferences.AppPreferencesRepository
import com.example.nayakaghanasubrata.core.session.SessionManager
import com.example.nayakaghanasubrata.core.websocket.WebSocketManager
import com.example.nayakaghanasubrata.core.websocket.WsUpdatePresencePayload
import com.example.nayakaghanasubrata.feature.map.data.local.LocationHistoryRepository
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private const val TAG = "PresenceSyncService"
private const val PRESENCE_INTERVAL_MS = 1000L

class PresenceSyncService : LifecycleService() {

    private val sessionManager by lazy { SessionManager(applicationContext) }
    private val preferencesRepository by lazy { AppPreferencesRepository(applicationContext) }
    private val batteryStatusMonitor by lazy { BatteryStatusMonitor(applicationContext) }
    private val networkMonitor by lazy { NetworkMonitor(applicationContext) }
    private val locationHistoryRepository by lazy { LocationHistoryRepository(applicationContext) }
    private val webSocketManager by lazy { WebSocketManager.getInstance() }
    private val fusedLocationClient by lazy { LocationServices.getFusedLocationProviderClient(this) }

    private var batteryStatus = BatteryStatus()
    private var internetStatus = "mobile"
    private var currentUserName = "Me"
    private var currentUserProfileImageUrl: String? = null
    private var currentUserProfileImageVersion: String? = null
    private var currentToken: String? = null
    private var batteryJob: Job? = null
    private var networkJob: Job? = null
    private var preferenceJob: Job? = null
    private var locationCallback: LocationCallback? = null

    override fun onCreate() {
        super.onCreate()
        AppNotificationHelper.ensureChannels(this)
        startForeground(
            AppNotificationHelper.ID_PRESENCE,
            AppNotificationHelper.buildPresenceNotification(
                this,
                "Waiting for location updates",
            ),
        )
    }

    override fun onStartCommand(intent: android.content.Intent?, flags: Int, startId: Int): Int {
        lifecycleScope.launch {
            currentUserName = sessionManager.getUserName().orEmpty().ifBlank { "Me" }
            currentUserProfileImageUrl = sessionManager.getUserProfileImageUrl()
            currentUserProfileImageVersion = sessionManager.getUserProfileImageVersion()
            currentToken = sessionManager.getValidTokenOrNull()

            if (currentToken.isNullOrBlank()) {
                Log.w(TAG, "Stopping presence service: missing valid token")
                stopSelf()
                return@launch
            }

            observeBattery()
            observeNetwork()
            observePreferences()
            ensureSocketConnected()
            startLocationUpdates()
        }
        return Service.START_STICKY
    }

    override fun onBind(intent: android.content.Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    private fun observeBattery() {
        if (batteryJob != null) return
        batteryJob = lifecycleScope.launch {
            batteryStatusMonitor.observe().collectLatest { status ->
                batteryStatus = status
            }
        }
    }

    private fun observeNetwork() {
        if (networkJob != null) return
        networkJob = lifecycleScope.launch {
            networkMonitor.status.collectLatest { status ->
                internetStatus = when (status.type) {
                    com.example.nayakaghanasubrata.core.network.ConnectionType.WIFI -> "wifi"
                    else -> "mobile"
                }
            }
        }
    }

    private fun observePreferences() {
        if (preferenceJob != null) return
        preferenceJob = lifecycleScope.launch {
            preferencesRepository.shareLocationEnabledFlow.collectLatest { enabled ->
                if (!enabled) {
                    Log.d(TAG, "Stopping presence service: location sharing disabled")
                    stopSelf()
                }
            }
        }
    }

    private fun ensureSocketConnected() {
        val token = currentToken ?: return
        webSocketManager.connect(token)
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (locationCallback != null) return

        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            PRESENCE_INTERVAL_MS,
        ).setMinUpdateIntervalMillis(PRESENCE_INTERVAL_MS)
            .setWaitForAccurateLocation(false)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val location = result.lastLocation ?: return
                val token = currentToken ?: return

                lifecycleScope.launch {
                    try {
                        locationHistoryRepository.recordLocation(
                            latitude = location.latitude,
                            longitude = location.longitude,
                            recordedAtMillis = location.time.takeIf { it > 0 } ?: System.currentTimeMillis(),
                        )
                        if (!preferencesRepository.isShareLocationEnabled()) {
                            return@launch
                        }
                        currentUserName = sessionManager.getUserName().orEmpty().ifBlank { "Me" }
                        currentUserProfileImageUrl = sessionManager.getUserProfileImageUrl()
                        currentUserProfileImageVersion = sessionManager.getUserProfileImageVersion()
                        webSocketManager.connect(token)
                        webSocketManager.sendPresence(
                            WsUpdatePresencePayload(
                                name = currentUserName,
                                latitude = location.latitude,
                                longitude = location.longitude,
                                rotation = 0f,
                                batteryLevel = batteryStatus.levelPercent,
                                isCharging = batteryStatus.isCharging,
                                internetStatus = internetStatus,
                                metadata = currentUserProfileImageVersion
                                    ?.takeIf { it.isNotBlank() }
                                    ?.let { mapOf("profileImageVersion" to it) }
                                    ?: emptyMap(),
                            ),
                        )
                        updateForegroundNotification(location.latitude, location.longitude)
                    } catch (error: Exception) {
                        if (BuildConfig.DEBUG) Log.e(TAG, "Failed to publish background presence: ${error.javaClass.simpleName}")
                        else Log.e(TAG, "Failed to publish background presence")
                    }
                }
            }
        }

        locationCallback = callback
        fusedLocationClient.requestLocationUpdates(request, callback, mainLooper)
    }

    private fun updateForegroundNotification(latitude: Double, longitude: Double) {
        val text = "Sharing %.5f, %.5f".format(latitude, longitude)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(
            AppNotificationHelper.ID_PRESENCE,
            AppNotificationHelper.buildPresenceNotification(this, text),
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        batteryJob?.cancel()
        networkJob?.cancel()
        preferenceJob?.cancel()
        locationCallback?.let { fusedLocationClient.removeLocationUpdates(it) }
        locationCallback = null
        webSocketManager.disconnect()
    }
}
