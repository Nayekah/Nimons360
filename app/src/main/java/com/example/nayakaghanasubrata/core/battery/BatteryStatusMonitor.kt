package com.example.nayakaghanasubrata.core.battery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

data class BatteryStatus(
    val levelPercent: Int = 0,
    val isCharging: Boolean = false,
)

class BatteryStatusMonitor(private val context: Context) {

    fun observe(): Flow<BatteryStatus> = callbackFlow {
        val appContext = context.applicationContext
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                trySend(intent.toBatteryStatus())
            }
        }

        val stickyIntent = appContext.registerReceiver(receiver, filter)
        trySend(stickyIntent.toBatteryStatus())

        awaitClose { appContext.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    private fun Intent?.toBatteryStatus(): BatteryStatus {
        val level = this?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = this?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        val chargeStatus = this?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = chargeStatus == BatteryManager.BATTERY_STATUS_CHARGING ||
            chargeStatus == BatteryManager.BATTERY_STATUS_FULL
        return BatteryStatus(levelPercent = percent, isCharging = isCharging)
    }
}
