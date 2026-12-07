package com.ryan.chargerguard

import android.app.*
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class GuardService : Service() {
    private var tone: ToneGenerator? = null
    private val handler = Handler(Looper.getMainLooper())
    private val repeatTone = object : Runnable {
        override fun run() {
            if (GuardState.isAlarm(this@GuardService)) {
                if (tone == null) tone = ToneGenerator(AudioManager.STREAM_ALARM, 100)
                tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 55_000)
                handler.postDelayed(this, 54_000)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("ChargerGuard")
            .setContentText(if (GuardState.isAlarm(this)) "الإنذار نشط — افتح التطبيق لإيقافه" else "الحماية مفعّلة")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()
        startForeground(NOTIFICATION_ID, notification)

        if (GuardState.isAlarm(this)) startAlarm() else stopAlarm()
        if (!GuardState.isArmed(this)) {
            if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true)
            stopSelf()
        }
        return START_STICKY
    }

    private fun startAlarm() {
        if (tone == null) tone = ToneGenerator(AudioManager.STREAM_ALARM, 100)
        handler.removeCallbacks(repeatTone)
        repeatTone.run()
    }

    private fun stopAlarm() {
        handler.removeCallbacks(repeatTone)
        tone?.stopTone()
        tone?.release()
        tone = null
    }

    override fun onDestroy() {
        stopAlarm()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, "حماية الشاحن", NotificationManager.IMPORTANCE_HIGH)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL = "charger_guard"
        private const val NOTIFICATION_ID = 41
        fun start(c: Context) {
            val i = Intent(c, GuardService::class.java)
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
        }
        fun stop(c: Context) { c.stopService(Intent(c, GuardService::class.java)) }
    }
}
