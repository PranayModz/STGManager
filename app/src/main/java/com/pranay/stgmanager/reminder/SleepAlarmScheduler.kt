package com.pranay.stgmanager.reminder

import com.pranay.stgmanager.data.workspace.Workspace

import android.content.Context
import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.data.repository.SleepSettings
import java.time.LocalDate

object SleepAlarmScheduler {

    const val BEDTIME_ID = 9000000001L

    const val WAKEUP_ID = 9000000002L

    fun isSleepAlarm(id: Long): Boolean {

        return id == BEDTIME_ID ||
            id == WAKEUP_ID
    }

    fun createTask(
        id: Long,
        settings: SleepSettings
    ): TaskEntity {

        val bedtime = id == BEDTIME_ID

        return TaskEntity(

            id = id,

            title = if (bedtime)
                "Bedtime - Time to Sleep"
            else
                "Wake Up - Start Your Day",

            category = "Sleep & Wellness",

            type = "Daily",

            priority = "High",

            startTime = if (bedtime)
                settings.sleepTime
            else
                settings.wakeTime,

            durationMinutes = 1,

            scheduledDate = LocalDate.now().toString(),

            reminderEnabled = settings.enabled,

            notes = if (bedtime)
                "Rest well and recharge."
            else
                "A fresh start to a productive day.",

            archived = false
        )
    }

    fun scheduleAll(
        context: Context,
        settings: SleepSettings
    ) {

        ReminderScheduler.cancel(
            context,
            BEDTIME_ID
        )

        ReminderScheduler.cancel(
            context,
            WAKEUP_ID
        )

        if (!settings.enabled || !Workspace.isActive(context)) return

        ReminderScheduler.schedule(
            context,
            createTask(
                BEDTIME_ID,
                settings
            )
        )

        ReminderScheduler.schedule(
            context,
            createTask(
                WAKEUP_ID,
                settings
            )
        )

        android.util.Log.d(
            "STGReminder",
            "Sleep alarms scheduled: " +
            "${settings.sleepTime} / " +
            settings.wakeTime
        )
    }
}
