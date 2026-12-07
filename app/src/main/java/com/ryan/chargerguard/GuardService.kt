package com.ryan.chargerguard

import android.app.*
import android.content.*
import android.media.*
import android.os.*

class GuardService : Service() {

    private var player: MediaPlayer? = null
    private var tone: ToneGenerator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var receiverRegistered = false

    private val handler = Handler(Looper.getMainLooper())

    private val fallbackAlarm = object : Runnable {
        override fun run() {
            if (GuardState.isAlarm(this@GuardService) &&
                player == null && tone != null) {
                tone?.startTone(
                    ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD,
                    55000
                )
                handler.postDelayed(this, 54000)
            }
        }
    }

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {

            if (!GuardState.isArmed(this@GuardService)) return

            when (intent.action) {

                Intent.ACTION_POWER_CONNECTED -> {
                    if (!GuardState.isMonitoring(context) &&
                        !GuardState.isAlarm(context)) {

                        GuardState.beginMonitoring(context)
                    }

                    updateNotification()
                }

                Intent.ACTION_POWER_DISCONNECTED -> {
                    if (GuardState.isMonitoring(context) &&
                        !GuardState.isAlarm(context)) {

                        GuardState.triggerAlarm(context)
                        startAlarm()
                        updateNotification()
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        registerPowerEvents()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (!GuardState.isArmed(this)) {
            stopAlarm()
            releaseWakeLock()
            stopForeground(true)
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        acquireWakeLock()

        // Recover a missed disconnect after service restart.
        if (GuardState.isMonitoring(this) &&
            !isChargerConnected() &&
            !GuardState.isAlarm(this)) {

            GuardState.triggerAlarm(this)
        }

        if (GuardState.isAlarm(this)) {
            startAlarm()
        }

        updateNotification()

        return START_STICKY
    }

    private fun registerPowerEvents() {

        if (receiverRegistered) return

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }

        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(
                powerReceiver,
                filter,
                Context.RECEIVER_NOT_EXPORTED
            )
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(powerReceiver, filter)
        }

        receiverRegistered = true
    }

    private fun isChargerConnected(): Boolean {
        val battery = registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )

        val plugged = battery?.getIntExtra(
            BatteryManager.EXTRA_PLUGGED, 0
        ) ?: 0

        return plugged != 0
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return

        val pm = getSystemService(POWER_SERVICE) as PowerManager

        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "ChargerGuard:Monitoring"
        ).apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
        wakeLock = null
    }

    private fun startAlarm() {

        if (player?.isPlaying == true) return

        // Raise MEDIA volume to the device maximum.
        try {
            val audio = getSystemService(AUDIO_SERVICE) as AudioManager

            val maximum = audio.getStreamMaxVolume(
                AudioManager.STREAM_MUSIC
            )

            audio.setStreamVolume(
                AudioManager.STREAM_MUSIC,
                maximum,
                0
            )
        } catch (_: Exception) {
        }

        try {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()

            player = MediaPlayer.create(
                this,
                R.raw.sound,
                attributes,
                0
            )

            if (player != null) {
                player?.isLooping = true
                player?.setVolume(1f, 1f)
                player?.start()
            } else {
                startFallback()
            }

        } catch (_: Exception) {
            player?.release()
            player = null
            startFallback()
        }
    }

    private fun startFallback() {
        try {
            tone = ToneGenerator(
                AudioManager.STREAM_MUSIC,
                100
            )
            handler.removeCallbacks(fallbackAlarm)
            fallbackAlarm.run()
        } catch (_: Exception) {
        }
    }

    private fun stopAlarm() {
        handler.removeCallbacks(fallbackAlarm)

        try {
            player?.stop()
        } catch (_: Exception) {
        }

        player?.release()
        player = null

        tone?.stopTone()
        tone?.release()
        tone = null
    }

    private fun buildNotification(): Notification {

        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL)
        } else {
            Notification.Builder(this)
        }

        return builder
            .setContentTitle("ChargerGuard")
            .setContentText(
                if (GuardState.isAlarm(this))
                    "⚠ الإنذار نشط"
                else
                    "الحماية تراقب الشاحن"
            )
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification() {
        val notification = buildNotification()

        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL,
                "ChargerGuard Protection",
                NotificationManager.IMPORTANCE_HIGH
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        stopAlarm()
        releaseWakeLock()

        if (receiverRegistered) {
            try {
                unregisterReceiver(powerReceiver)
            } catch (_: Exception) {
            }
        }

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL = "charger_guard"
        private const val NOTIFICATION_ID = 41

        fun start(context: Context) {
            val intent = Intent(context, GuardService::class.java)

            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(
                Intent(context, GuardService::class.java)
            )
        }
    }
}
