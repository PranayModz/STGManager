package com.pranay.stgmanager.reminder

import com.pranay.stgmanager.data.workspace.Workspace

import android.content.BroadcastReceiver
import android.content.Context
import com.pranay.stgmanager.data.local.STGDatabase
import android.content.Intent
import android.util.Log
import com.pranay.stgmanager.data.repository.TaskRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

class ReminderRestoreReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {

        val appContext = Workspace.activeContext(context) ?: return
        val pending = goAsync()

        CoroutineScope(Dispatchers.IO).launch {

            try {

                // STG_RESTORE_SLEEP_ALARMS

                val sleepSettings =
                    com.pranay.stgmanager.data.repository.SchedulePreferences(
                        appContext
                    ).settings.first()

                SleepAlarmScheduler.scheduleAll(
                    appContext,
                    sleepSettings
                )

val repository =
                    TaskRepository(STGDatabase.getDatabase(appContext).taskDao())

                repository.tasks.first()
                    .forEach { task ->

                        ReminderScheduler.scheduleTask(
                            appContext,
                            task
                        )
                    }

            // STG_RESTORE_SNOOZE_V1

                SnoozeScheduler.restore(appContext)

            } catch (e: Exception) {

                Log.e(
                    "STGReminder",
                    "Alarm restoration failed",
                    e
                )

            } finally {

                pending.finish()
            }
        }
    }
}
