package com.pranay.stgmanager.reminder

import com.pranay.stgmanager.data.workspace.Workspace

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.pranay.stgmanager.MainActivity
import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.utils.TimeUtils

object ReminderNotifications {

    private const val CHANNEL_ID = "stg_task_reminders_v4"

    fun createChannel(context: Context) {

        if (Build.VERSION.SDK_INT >= 26) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "Task Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {

                description = "STG Manager scheduled tasks"

                enableVibration(false)

                vibrationPattern = longArrayOf(
                    0, 500, 250, 500
                )

                setSound(null, null)
            }

            context.getSystemService(
                NotificationManager::class.java
            ).createNotificationChannel(channel)
        }
    }

    fun show(
        context: Context,
        task: TaskEntity,
        occurrence: String
    ): Boolean {

        if (!Workspace.isActive(context)) return false
        createChannel(context)

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return false

        val manager = context.getSystemService(
            NotificationManager::class.java
        )

        if (Build.VERSION.SDK_INT >= 24 &&
            !manager.areNotificationsEnabled()
        ) return false

        val openApp = Intent(
            context,
            MainActivity::class.java
        ).apply {

            data = Uri.parse(
                "stg://open-reminder/${task.id}${Workspace.suffix(context)}"
            )

            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP

            putExtra("task_id", task.id)
            Workspace.tag(this, context)
            putExtra("occurrence", occurrence)
        }

        val openPending = PendingIntent.getActivity(
            context,
            0,
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(
            context,
            ReminderReceiver::class.java
        ).apply {

            action = "com.pranay.stgmanager.DISMISS_ALARM"

            data = Uri.parse(
                "stg://dismiss/${task.id}${Workspace.suffix(context)}"
            )

            putExtra("task_id", task.id)
            Workspace.tag(this, context)
        }

        val dismissPending = PendingIntent.getBroadcast(
            context,
            0,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val text =
            TimeUtils.formatTime(task.startTime) +
            " | " +
            TimeUtils.formatDuration(task.durationMinutes)

        // STG_FULLSCREEN_V1

        val fullScreenIntent = Intent(
            context,
            AlarmActivity::class.java
        ).apply {

            data = Uri.parse(
                "stg://fullscreen/${task.id}/$occurrence${Workspace.suffix(context)}"
            )

            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP

            putExtra("task_id", task.id)
            Workspace.tag(this, context)
            putExtra("title", task.title)
            putExtra("priority", task.priority)
            putExtra("category", task.category)
            putExtra("duration", task.durationMinutes)
            putExtra("occurrence", occurrence)
        }

        val fullScreenPending = PendingIntent.getActivity(
            context,
            0,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val allowFullScreen =
            Build.VERSION.SDK_INT < 34 ||
                manager.canUseFullScreenIntent()

        val notification = NotificationCompat.Builder(
            context,
            CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(task.title)
            .setContentText(text)
            .setSubText("STG Manager")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(
                        "It's time for ${task.title}.\n" +
                        "$text\n" +
                        "Priority: ${task.priority}"
                    )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(fullScreenPending)
            .apply {
                if (allowFullScreen) {
                    setFullScreenIntent(
                        fullScreenPending,
                        true
                    )
                }
            }
            .setAutoCancel(false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Dismiss",
                dismissPending
            )
            .build()

        synchronized(Workspace) {
            if (!Workspace.isActive(context)) return false
            manager.notify(Workspace.notificationTag(context, task.id), 100, notification)
        }

        return true
    }

    fun dismiss(context: Context, taskId: Long) {

        context.getSystemService(
            NotificationManager::class.java
        ).cancel(Workspace.notificationTag(context, taskId), 100)
    }
}
