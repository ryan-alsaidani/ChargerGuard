package com.ryan.chargerguard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.BatteryManager

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED || !GuardState.isArmed(context)) return
        // If monitoring had started before reboot and the phone now boots unplugged,
        // restore the alarm. The OS cannot guarantee execution on every device.
        if (GuardState.isMonitoring(context) && !isPluggedIn(context)) {
            GuardState.triggerAlarm(context)
        }
        GuardService.start(context)
    }

    private fun isPluggedIn(c: Context): Boolean {
        val battery = c.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        return status != 0
    }
}
