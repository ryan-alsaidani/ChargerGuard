package com.ryan.chargerguard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.BatteryManager

class PowerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!GuardState.isArmed(context)) return
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> {
                // The first connection starts monitoring. Reconnection never clears an alarm.
                if (!GuardState.isMonitoring(context) && !GuardState.isAlarm(context)) {
                    GuardState.beginMonitoring(context)
                }
                GuardService.start(context)
            }
            Intent.ACTION_POWER_DISCONNECTED -> {
                if (GuardState.isMonitoring(context)) {
                    GuardState.triggerAlarm(context)
                    GuardService.start(context)
                }
            }
        }
    }
}
