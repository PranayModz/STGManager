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
import java.time.LocalDateTime

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {

        val scopedContext = Workspace.fromIntent(context, intent) ?: return
        val id = intent.getLongExtra("task_id", -1L)

        if (id < 0L) return

        if (
            intent.action ==
            "com.pranay.stgmanager.DISMISS_ALARM"
        ) {

            ReminderNotifications.dismiss(scopedContext, id)

            val stopIntent = Intent(
                context,
                AlarmPlaybackService::class.java
            ).apply {

                action = "STG_STOP_PLAYBACK"
                putExtra("task_id", id)
                Workspace.tag(this, scopedContext)
            }

            runCatching {
                context.startService(stopIntent)
            }
            return
        }

        val pending = goAsync()
        val appContext = scopedContext

        CoroutineScope(Dispatchers.IO).launch {

            try {

                // STG_SNOOZE_RECEIVER_V1

                val isSnooze =
                    intent.action == SnoozeScheduler.ACTION

                if (isSnooze) {

                    val originalOccurrence =
                        intent.getStringExtra("occurrence")
                            ?: return@launch

                    val due =
                        intent.getLongExtra(
                            "snooze_due",
                            -1L
                        )

                    if (
                        !SnoozeScheduler.consume(
                            appContext,
                            id,
                            originalOccurrence,
                            due
                        )
                    ) return@launch
                }

                // STG_SLEEP_RECEIVER_V1

                if (SleepAlarmScheduler.isSleepAlarm(id)) {

                    val sleepSettings =
                        com.pranay.stgmanager.data.repository.SchedulePreferences(
                            appContext
                        ).settings.first()

                    if (sleepSettings.enabled) {

                        val sleepTask =
                            SleepAlarmScheduler.createTask(
                                id,
                                sleepSettings
                            )

                        val occurrence = LocalDateTime.parse(
                            intent.getStringExtra("occurrence")
                        )

                        if (
                            java.time.LocalTime.parse(
                                sleepTask.startTime
                            ) == occurrence.toLocalTime()
                        ) {

                            val shown =
                                ReminderNotifications.show(
                                    appContext,
                                    sleepTask,
                                    occurrence.toString()
                                )

                            val sound =
                                AlarmSoundPreferences(appContext).load()

                            if (
                                shown &&
                                (sound.mode != "silent" ||
                                sound.vibration)
                            ) {

                                val playback = Intent(
                                    appContext,
                                    AlarmPlaybackService::class.java
                                ).apply {

                                    putExtra(
                                        "task_id",
                                        sleepTask.id
                                    )

                                    putExtra(
                                        "title",
                                        sleepTask.title
                                    )
                                    Workspace.tag(this, appContext)
                                }

                                runCatching {

                                    androidx.core.content.ContextCompat
                                        .startForegroundService(
                                            appContext,
                                            playback
                                        )
                                }.onFailure {

                                    Log.e(
                                        "STGReminder",
                                        "Sleep alarm playback failed",
                                        it
                                    )
                                }
                            }
                        }

                        ReminderScheduler.schedule(
                            appContext,
                            sleepTask
                        )
                    }

                    return@launch
                }

val repository = TaskRepository(STGDatabase.getDatabase(appContext).taskDao())

                val task = repository.tasks
                    .first()
                    .find { it.id == id }

                if (task != null &&
                    !task.archived &&
                    task.reminderEnabled
                ) {

                    val occurrence = LocalDateTime.parse(
                        intent.getStringExtra("occurrence")
                    )

                    val effectiveTime = com.pranay.stgmanager.scheduler.TaskTimes.time(
                        task, occurrence.toLocalDate(),
                        STGDatabase.getDatabase(appContext).taskDao().getTimeChanges(id)
                    )
                    val valid =
                        task.isScheduledOn(
                            occurrence.toLocalDate()
                        ) &&
                        java.time.LocalTime.parse(effectiveTime) == occurrence.toLocalTime()

                    val completed = repository.completions
                        .first()
                        .any {
                            it.taskId == id &&
                            it.date ==
                                occurrence.toLocalDate().toString()
                        }

                    if (valid && !completed) {

                        // STG_CUSTOM_PLAYBACK_V1

                        val sound =
                            AlarmSoundPreferences(appContext).load()

                        val shown = ReminderNotifications.show(appContext, task.copy(startTime = effectiveTime), occurrence.toString())

                        if (
                            shown &&
                            (sound.mode != "silent" || sound.vibration)
                        ) {

                            val playback = Intent(
                                appContext,
                                AlarmPlaybackService::class.java
                            ).apply {

                                putExtra("task_id", task.id)
                                putExtra("title", task.title)
                                Workspace.tag(this, appContext)
                            }

                            try {

                                androidx.core.content.ContextCompat
                                    .startForegroundService(
                                        appContext,
                                        playback
                                    )

                            } catch (e: Exception) {

                                Log.e(
                                    "STGReminder",
                                    "Alarm playback unavailable",
                                    e
                                )
                            }
                        }
                    }

                    if (!isSnooze) {

                        ReminderScheduler.scheduleTask(appContext, task)
                    }
                }

            } catch (e: Exception) {

                Log.e("STGReminder", "Reminder failed", e)

            } finally {

                pending.finish()
            }
        }
    }
}
