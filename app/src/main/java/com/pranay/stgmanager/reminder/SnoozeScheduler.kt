package com.pranay.stgmanager.reminder

import com.pranay.stgmanager.data.workspace.Workspace

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.pranay.stgmanager.MainActivity

object SnoozeScheduler {

    const val ACTION =
        "com.pranay.stgmanager.SNOOZE_ALARM"

    private fun prefs(context: Context) =
        context.getSharedPreferences(
            "stg_pending_snoozes",
            Context.MODE_PRIVATE
        )

    private fun manager(context: Context) =
        context.getSystemService(
            AlarmManager::class.java
        )

    private fun pending(
        context: Context,
        taskId: Long,
        occurrence: String = "",
        due: Long = 0L,
        flags: Int
    ): PendingIntent? {

        val intent = Intent(
            context,
            ReminderReceiver::class.java
        ).apply {

            action = ACTION

            data = Uri.parse(
                "stg://snooze/$taskId${Workspace.suffix(context)}"
            )

            putExtra("task_id", taskId)
            Workspace.tag(this, context)
            putExtra("occurrence", occurrence)
            putExtra("snooze_due", due)
        }

        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @Synchronized
    fun cancel(
        context: Context,
        taskId: Long
    ) {

        pending(
            context,
            taskId,
            flags = PendingIntent.FLAG_NO_CREATE
        )?.let {

            manager(context).cancel(it)
            it.cancel()
        }

        prefs(context).edit()
            .remove(taskId.toString())
            .commit()
    }

    private fun arm(
        context: Context,
        taskId: Long,
        occurrence: String,
        due: Long
    ) {

        if (!Workspace.isActive(context)) return
        val alarm = requireNotNull(
            pending(
                context,
                taskId,
                occurrence,
                due,
                PendingIntent.FLAG_UPDATE_CURRENT
            )
        )

        val trigger = maxOf(
            due,
            System.currentTimeMillis() + 1000L
        )

        val openIntent = Intent(
            context,
            MainActivity::class.java
        ).apply {

            data = Uri.parse(
                "stg://snooze-clock/$taskId${Workspace.suffix(context)}"
            )
        }

        val open = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        try {

            if (
                ReminderScheduler
                    .hasExactPermission(context)
            ) {

                manager(context).setAlarmClock(
                    AlarmManager.AlarmClockInfo(
                        trigger,
                        open
                    ),
                    alarm
                )

            } else {

                manager(context).setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    trigger,
                    alarm
                )
            }

        } catch (_: SecurityException) {

            manager(context).setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                trigger,
                alarm
            )
        }
    }

    @Synchronized
    fun schedule(
        context: Context,
        taskId: Long,
        occurrence: String,
        minutes: Int
    ) {

        check(Workspace.isActive(context)) { "Workspace is inactive." }
        require(minutes in listOf(5, 10, 15))

        java.time.LocalDateTime.parse(occurrence)

        cancel(context, taskId)

        val due =
            System.currentTimeMillis() +
                minutes * 60000L

        check(
            prefs(context).edit()
                .putString(
                    taskId.toString(),
                    "$occurrence|$due"
                )
                .commit()
        ) {
            "Unable to save snooze."
        }

        try {

            arm(
                context,
                taskId,
                occurrence,
                due
            )

        } catch (e: Exception) {

            cancel(context, taskId)
            throw e
        }
    }

    @Synchronized
    fun consume(
        context: Context,
        taskId: Long,
        occurrence: String,
        due: Long
    ): Boolean {

        val saved = prefs(context).getString(
            taskId.toString(),
            null
        )

        if (saved != "$occurrence|$due") {
            return false
        }

        return prefs(context).edit()
            .remove(taskId.toString())
            .commit()
    }

    @Synchronized
    fun restore(context: Context) {

        val now = System.currentTimeMillis()

        prefs(context).all.forEach { (key, value) ->

            val id = key.toLongOrNull()
                ?: return@forEach

            val parts = (value as? String)
                ?.split("|")
                ?: emptyList()

            val occurrence = parts.getOrNull(0)

            val due = parts.getOrNull(1)
                ?.toLongOrNull()

            if (
                occurrence == null ||
                due == null ||
                due < now - 900000L
            ) {

                cancel(context, id)

            } else {

                runCatching {

                    arm(
                        context,
                        id,
                        occurrence,
                        due
                    )

                }.onFailure {

                    android.util.Log.e(
                        "STGSnooze",
                        "Snooze restoration failed",
                        it
                    )
                }
            }
        }
    }
}
