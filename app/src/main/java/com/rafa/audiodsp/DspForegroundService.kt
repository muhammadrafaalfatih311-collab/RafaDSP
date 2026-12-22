package com.rafa.audiodsp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log

class DspForegroundService : Service() {

    override fun onCreate() {
        super.onCreate()
        val preferences = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val enabled = preferences.getBoolean(KEY_ENABLED, false)

        runCatching {
            DspRuntime.engine.initialize()
            DspRuntime.engine.setEnabled(enabled)
        }.onFailure {
            Log.e(TAG, "Failed to initialize DSP engine in onCreate", it)
        }

        runCatching {
            val profileManager = AudioDeviceProfileManager(this)
            profileManager.refreshActiveDevice()
            DspRuntime.engine.applyProfile(profileManager.load())
        }.onFailure {
            Log.w(TAG, "Failed to load audio device profile in onCreate", it)
        }

        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val preferences = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        when (intent?.action) {
            ACTION_TOGGLE -> {
                val nextEnabled = !DspRuntime.engine.isEnabled
                preferences.edit().putBoolean(KEY_ENABLED, nextEnabled).apply()
                runCatching {
                    DspRuntime.engine.initialize()
                    DspRuntime.engine.setEnabled(nextEnabled)
                }.onFailure {
                    Log.e(TAG, "Failed to toggle DSP engine", it)
                }
            }

            ACTION_STOP -> {
                preferences.edit().putBoolean(KEY_ENABLED, false).apply()
                runCatching {
                    DspRuntime.engine.setEnabled(false)
                }.onFailure {
                    Log.w(TAG, "Failed to disable DSP engine on stop", it)
                }
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }

            else -> {
                val savedEnabled = preferences.getBoolean(KEY_ENABLED, DspRuntime.engine.isEnabled)
                runCatching {
                    DspRuntime.engine.initialize()
                    if (DspRuntime.engine.isEnabled != savedEnabled) {
                        DspRuntime.engine.setEnabled(savedEnabled)
                    }
                }.onFailure {
                    Log.e(TAG, "Failed to sync DSP engine state", it)
                }
            }
        }

        val profileName = intent?.getStringExtra(EXTRA_PROFILE)?.takeIf { it.isNotBlank() }
            ?: preferences.getString(KEY_PROFILE, DEFAULT_PROFILE)
            ?: DEFAULT_PROFILE

        // Simpan profil terbaru jika dikirim melalui intent
        if (intent?.hasExtra(EXTRA_PROFILE) == true && profileName.isNotBlank()) {
            preferences.edit().putString(KEY_PROFILE, profileName).apply()
        }

        val notification = buildNotification(profileName)
        startForegroundCompat(notification)

        return START_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            if (manager != null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "RAFA AUDIO DSP",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Layanan aktif pemrosesan audio DSP"
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun buildNotification(profileName: String): Notification {
        val enabled = DspRuntime.engine.isEnabled
        val openIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val toggleIntent = actionIntent(ACTION_TOGGLE, REQ_TOGGLE)
        val stopIntent = actionIntent(ACTION_STOP, REQ_STOP)

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val toggleAction = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(
                    this,
                    if (enabled) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                ),
                if (enabled) "Disable DSP" else "Enable DSP",
                toggleIntent,
            ).build()
        } else {
            null
        }

        val stopAction = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Notification.Action.Builder(
                android.graphics.drawable.Icon.createWithResource(
                    this,
                    android.R.drawable.ic_menu_close_clear_cancel,
                ),
                "Stop",
                stopIntent,
            ).build()
        } else {
            null
        }

        builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("RAFA AUDIO DSP")
            .setContentText("$profileName · ${if (enabled) "DSP aktif" else "DSP nonaktif"}")
            .setContentIntent(openIntent)
            .setOngoing(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && toggleAction != null && stopAction != null) {
            builder.addAction(toggleAction)
            builder.addAction(stopAction)
        } else {
            @Suppress("DEPRECATION")
            builder.addAction(
                if (enabled) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (enabled) "Disable DSP" else "Enable DSP",
                toggleIntent,
            )
            @Suppress("DEPRECATION")
            builder.addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop",
                stopIntent,
            )
        }

        return builder.build()
    }

    private fun actionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, DspForegroundService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "DspForegroundService"
        private const val CHANNEL_ID = "rafa_dsp_service"
        private const val NOTIFICATION_ID = 101
        private const val PREFS = "audio_profiles"
        private const val KEY_ENABLED = "master_enabled"
        private const val KEY_PROFILE = "active_profile"
        private const val DEFAULT_PROFILE = "Output profile"

        private const val REQ_OPEN = 1
        private const val REQ_TOGGLE = 2
        private const val REQ_STOP = 3

        const val ACTION_TOGGLE = "com.rafa.audiodsp.TOGGLE"
        const val ACTION_STOP = "com.rafa.audiodsp.STOP"
        const val EXTRA_PROFILE = "profile_name"

        fun start(context: Context, profileName: String) {
            val safeProfile = profileName.takeIf { it.isNotBlank() } ?: DEFAULT_PROFILE
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_PROFILE, safeProfile)
                .apply()
            val intent = Intent(context, DspForegroundService::class.java)
                .putExtra(EXTRA_PROFILE, safeProfile)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure {
                Log.w(TAG, "Unable to start foreground service", it)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, DspForegroundService::class.java))
            }.onFailure {
                Log.w(TAG, "Unable to stop foreground service", it)
            }
        }
    }
}
