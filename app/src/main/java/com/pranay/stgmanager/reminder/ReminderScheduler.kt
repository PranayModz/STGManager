package com.pranay.stgmanager.reminder

import com.pranay.stgmanager.data.workspace.Workspace

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.pranay.stgmanager.data.local.STGDatabase
import com.pranay.stgmanager.data.model.TaskTimeChange
import com.pranay.stgmanager.scheduler.TaskTimes
import com.pranay.stgmanager.data.model.TaskEntity
import java.time.LocalDateTime
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {

    private fun manager(context: Context): AlarmManager {
        return context.getSystemService(
            AlarmManager::class.java
        )
    }

    fun hasExactPermission(context: Context): Boolean {

        return if (Build.VERSION.SDK_INT >= 31) {
            manager(context).canScheduleExactAlarms()
        } else true
    }

    fun nextOccurrence(
        task: TaskEntity,
        now: LocalDateTime = LocalDateTime.now(),
        changes: List<TaskTimeChange> = emptyList()
    ): LocalDateTime? {

        if (task.archived || !task.reminderEnabled) {
            return null
        }

        val firstDate = LocalDate.parse(
            task.scheduledDate
        )



        val startingDate = maxOf(
            now.toLocalDate(),
            firstDate
        )

        for (offset in 0L..7L) {

            val date = startingDate.plusDays(offset)

            if (!task.isScheduledOn(date)) continue

            val candidate = date.atTime(LocalTime.parse(TaskTimes.time(task, date, changes)))

            if (candidate.isAfter(now)) {
                return candidate
            }
        }

        return null
    }

    private fun pendingIntent(
        context: Context,
        taskId: Long,
        occurrence: String = "",
        flags: Int
    ): PendingIntent? {

        val intent = Intent(
            context,
            ReminderReceiver::class.java
        ).apply {

            action = "com.pranay.stgmanager.TASK_ALARM"

            data = Uri.parse(
                "stg://reminder/$taskId${Workspace.suffix(context)}"
            )

            putExtra("task_id", taskId)
            Workspace.tag(this, context)
            putExtra("occurrence", occurrence)
        }

        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE
        )
    }

    // STG_SNOOZE_CANCEL_V1

    fun cancel(context: Context, taskId: Long) {

        cancelRegular(context, taskId)

        SnoozeScheduler.cancel(context, taskId)
    }

    private fun cancelRegular(context: Context, taskId: Long) {

        pendingIntent(
            context,
            taskId,
            flags = PendingIntent.FLAG_NO_CREATE
        )?.let {

            manager(context).cancel(it)
            it.cancel()
        }
    }

    suspend fun scheduleTask(context: Context, task: TaskEntity): Boolean {
        val dao = STGDatabase.getDatabase(context).taskDao()
        val latest = dao.getActiveTask(task.id)
        if (latest == null) {
            cancel(context, task.id)
            return false
        }
        return schedule(context, latest, changes = dao.getTimeChanges(task.id))
    }

    fun schedule(
        context: Context,
        task: TaskEntity,
        now: LocalDateTime = LocalDateTime.now(),
        changes: List<TaskTimeChange> = emptyList()
    ): Boolean {

        if (!Workspace.isActive(context)) return false
        cancelRegular(context, task.id)

        val next = nextOccurrence(task, now, changes)
            ?: return false

        val millis = next
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val pending = pendingIntent(
            context,
            task.id,
            next.toString(),
            PendingIntent.FLAG_UPDATE_CURRENT
        ) ?: return false

        val alarmManager = manager(context)

        try {

            if (hasExactPermission(context)) {

                val showIntent = Intent(
                    context,
                    com.pranay.stgmanager.MainActivity::class.java
                ).apply {

                    data = Uri.parse(
                        "stg://clock/${task.id}${Workspace.suffix(context)}"
                    )
                }

                val showPending = PendingIntent.getActivity(
                    context,
                    0,
                    showIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or
                        PendingIntent.FLAG_IMMUTABLE
                )

                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(
                        millis,
                        showPending
                    ),
                    pending
                )

            } else {

                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    millis,
                    pending
                )
            }

        } catch (_: SecurityException) {

            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                millis,
                pending
            )
        }

        return true
    }
}
