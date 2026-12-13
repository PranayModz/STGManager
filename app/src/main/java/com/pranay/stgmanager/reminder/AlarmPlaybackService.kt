package com.pranay.stgmanager.reminder

import com.pranay.stgmanager.data.workspace.Workspace

import android.app.Service
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.pranay.stgmanager.MainActivity

class AlarmPlaybackService : Service() {

    private lateinit var player: AlarmAudioPlayer

    private var activeTaskId = -1L
    private var activeWorkspace = ""

    private val handler = Handler(Looper.getMainLooper())

    private val timeout = Runnable {
        stopSelf()
    }

    override fun onCreate() {

        super.onCreate()

        player = AlarmAudioPlayer(this)
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    private fun vibrator(): Vibrator {

        return if (Build.VERSION.SDK_INT >= 31) {

            getSystemService(
                VibratorManager::class.java
            ).defaultVibrator

        } else {

            @Suppress("DEPRECATION")
            getSystemService(
                Context.VIBRATOR_SERVICE
            ) as Vibrator
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent == null) {

            stopSelf()
            return START_NOT_STICKY
        }

        val scopedContext = Workspace.fromIntent(this, intent) ?: run {
            if (activeTaskId == -1L) stopSelf()
            return START_NOT_STICKY
        }
        val key = Workspace.token(scopedContext)
        val id = intent.getLongExtra(
            "task_id", -1L
        )

        if (intent.action == "STG_STOP_PLAYBACK") {

            if ((activeTaskId == id && activeWorkspace == key) || activeTaskId == -1L) {
                stopSelf()
            }

            return START_NOT_STICKY
        }

        activeTaskId = id
        activeWorkspace = key

        val title = intent.getStringExtra(
            "title"
        ) ?: "Task Reminder"

        val manager = getSystemService(
            NotificationManager::class.java
        )

        if (Build.VERSION.SDK_INT >= 26) {

            val channel = NotificationChannel(
                "stg_alarm_playback_v1",
                "Active Alarm Playback",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {

                setSound(null, null)
                enableVibration(false)
            }

            manager.createNotificationChannel(channel)
        }

        val stopIntent = Intent(
            this,
            AlarmPlaybackService::class.java
        ).apply {

            action = "STG_STOP_PLAYBACK"

            data = Uri.parse(
                "stg://stop-playback/$id${Workspace.suffix(scopedContext)}"
            )

            putExtra("task_id", id)
            Workspace.tag(this, scopedContext)
        }

        val stopPending = PendingIntent.getService(
            this,
            0,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val openIntent = Intent(
            this,
            MainActivity::class.java
        )

        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            this,
            "stg_alarm_playback_v1"
        )
            .setSmallIcon(
                android.R.drawable.ic_lock_idle_alarm
            )
            .setContentTitle(title)
            .setContentText("Your scheduled task is ready")
            .setCategory(
                NotificationCompat.CATEGORY_ALARM
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openPending)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop Alarm",
                stopPending
            )
            .build()

        startForeground(8021, notification)

        val settings =
            AlarmSoundPreferences(scopedContext).load()

        player.stop()

        vibrator().cancel()

        handler.removeCallbacks(timeout)

        if (settings.mode != "silent") {

            player.play(
                settings = settings,
                loop = true,

                onError = {

                    if (settings.mode == "custom") {

                        player.play(
                            settings.copy(mode = "default"),
                            loop = true
                        )
                    }
                }
            )
        }

        if (
            settings.vibration &&
            vibrator().hasVibrator()
        ) {

            val pattern = longArrayOf(
                0, 600, 400, 600, 1200
            )

            if (Build.VERSION.SDK_INT >= 26) {

                vibrator().vibrate(
                    VibrationEffect.createWaveform(
                        pattern,
                        0
                    )
                )

            } else {

                @Suppress("DEPRECATION")
                vibrator().vibrate(pattern, 0)
            }
        }

        // Safety timeout: maximum two minutes.

        handler.postDelayed(
            timeout,
            120000L
        )

        return START_NOT_STICKY
    }

    override fun onDestroy() {

        handler.removeCallbacks(timeout)

        player.stop()

        vibrator().cancel()

        stopForeground(STOP_FOREGROUND_REMOVE)

        super.onDestroy()
    }
}
