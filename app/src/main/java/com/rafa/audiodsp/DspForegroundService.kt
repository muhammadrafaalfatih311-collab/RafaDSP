package com.rafa.audiodsp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder

class DspForegroundService : Service() {
    override fun onCreate() {
        super.onCreate()
        val preferences = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val enabled = preferences.getBoolean(KEY_ENABLED, false)
        DspRuntime.engine.initialize()
        DspRuntime.engine.setEnabled(enabled)
        runCatching {
            val profileManager = AudioDeviceProfileManager(this)
            profileManager.refreshActiveDevice()
            DspRuntime.engine.applyProfile(profileManager.load())
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "RAFA AUDIO DSP", NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> {
                DspRuntime.engine.setEnabled(!DspRuntime.engine.isEnabled)
                getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putBoolean(KEY_ENABLED, DspRuntime.engine.isEnabled).apply()
            }
            ACTION_STOP -> {
                DspRuntime.engine.setEnabled(false)
                getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putBoolean(KEY_ENABLED, false).apply()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        val profileName = intent?.getStringExtra(EXTRA_PROFILE)
            ?: getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PROFILE, "Output profile")
            ?: "Output profile"
        val notification = buildNotification(profileName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_STICKY
    }

    private fun buildNotification(profileName: String): Notification {
        val enabled = DspRuntime.engine.isEnabled
        val openIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val toggleIntent = actionIntent(ACTION_TOGGLE, 2)
        val stopIntent = actionIntent(ACTION_STOP, 3)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("RAFA AUDIO DSP")
            .setContentText("$profileName · ${if (enabled) "DSP aktif" else "DSP nonaktif"}")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_play, if (enabled) "Disable DSP" else "Enable DSP", toggleIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .build()
    }

    private fun actionIntent(action: String, requestCode: Int) = PendingIntent.getService(
        this,
        requestCode,
        Intent(this, DspForegroundService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "rafa_dsp_service"
        private const val NOTIFICATION_ID = 101
        private const val PREFS = "audio_profiles"
        private const val KEY_ENABLED = "master_enabled"
        const val ACTION_TOGGLE = "com.rafa.audiodsp.TOGGLE"
        const val ACTION_STOP = "com.rafa.audiodsp.STOP"
        const val EXTRA_PROFILE = "profile_name"
        private const val KEY_PROFILE = "active_profile"

        fun start(context: Context, profileName: String) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_PROFILE, profileName).apply()
            val intent = Intent(context, DspForegroundService::class.java)
                .putExtra(EXTRA_PROFILE, profileName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DspForegroundService::class.java))
        }
    }
}
