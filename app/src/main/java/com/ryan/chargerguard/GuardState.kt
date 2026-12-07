package com.ryan.chargerguard

import android.content.Context

object GuardState {
    private const val PREF = "guard_prefs"
    private const val ARMED = "armed"
    private const val MONITORING = "monitoring_started"
    private const val ALARM = "alarm_active"

    private fun p(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    var armed: Boolean
        get() = false
        set(_) {}

    fun isArmed(c: Context) = p(c).getBoolean(ARMED, false)
    fun isMonitoring(c: Context) = p(c).getBoolean(MONITORING, false)
    fun isAlarm(c: Context) = p(c).getBoolean(ALARM, false)

    fun arm(c: Context) { p(c).edit().putBoolean(ARMED, true).putBoolean(MONITORING, false).putBoolean(ALARM, false).apply() }
    fun beginMonitoring(c: Context) { p(c).edit().putBoolean(MONITORING, true).apply() }
    fun triggerAlarm(c: Context) { p(c).edit().putBoolean(ALARM, true).apply() }
    fun disarm(c: Context) { p(c).edit().putBoolean(ARMED, false).putBoolean(MONITORING, false).putBoolean(ALARM, false).apply() }
}
