package com.ryan.chargerguard

import android.content.*
import android.os.BatteryManager

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {

        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!GuardState.isArmed(context)) return

        val battery = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )

        val plugged = battery?.getIntExtra(
            BatteryManager.EXTRA_PLUGGED, 0
        ) ?: 0

        if (GuardState.isMonitoring(context) &&
            plugged == 0 &&
            !GuardState.isAlarm(context)) {

            GuardState.triggerAlarm(context)
        }

        try {
            GuardService.start(context)
        } catch (_: Exception) {
        }
    }
}
