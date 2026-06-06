package com.example.nayakaghanasubrata.feature.map.background

import android.Manifest
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.nayakaghanasubrata.core.preferences.AppPreferencesRepository
import com.example.nayakaghanasubrata.core.session.SessionManager

object PresenceSyncCoordinator {

    suspend fun sync(context: Context) {
        val appContext = context.applicationContext
        val sessionManager = SessionManager(appContext)
        val preferencesRepository = AppPreferencesRepository(appContext)

        val hasToken = !sessionManager.getValidTokenOrNull().isNullOrBlank()
        val shareEnabled = preferencesRepository.isShareLocationEnabled()
        val hasLocationPermission =
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED

        val serviceIntent = Intent(appContext, PresenceSyncService::class.java)
        if (hasToken && shareEnabled && hasLocationPermission) {
            ContextCompat.startForegroundService(appContext, serviceIntent)
        } else {
            appContext.stopService(serviceIntent)
        }
    }
}
