package com.pranay.stgmanager.data.repository

import com.pranay.stgmanager.data.workspace.Workspace

import android.content.Context
import androidx.room.withTransaction
import com.pranay.stgmanager.data.local.STGDatabase
import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.data.model.TaskTimeChange
import com.pranay.stgmanager.reminder.ReminderScheduler
import com.pranay.stgmanager.reminder.ReminderNotifications
import com.pranay.stgmanager.scheduler.SmartScheduler
import com.pranay.stgmanager.scheduler.TaskTimes
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class TaskTimeRepository(context: Context) {
    private val app = context.applicationContext
    private val db = STGDatabase.getDatabase(app)
    private val dao = db.taskDao()
    val changes = dao.observeTimeChanges()

    suspend fun task(id: Long) = dao.getActiveTask(id)

    suspend fun todayTime(task: TaskEntity): String =
        TaskTimes.time(task, LocalDate.now(), dao.getTimeChanges(task.id))

    data class Result(val saved: Boolean, val warnings: List<String> = emptyList(), val alarmWarning: String = "")

    suspend fun save(id: Long, time: String, onlyToday: Boolean, acceptConflict: Boolean): Result {
        val sleep = SchedulePreferences(app).settings.first()
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val parsed = LocalTime.parse(time)
        val storedTime = String.format(java.util.Locale.ROOT, "%02d:%02d", parsed.hour, parsed.minute)
        var updated: TaskEntity? = null
        val result = db.withTransaction {
            val task = requireNotNull(dao.getActiveTask(id)) { "Task is no longer available." }
            check(dao.getFocusSession()?.taskId != id) { "Finish or cancel your active task first." }
            val single = onlyToday && task.type != "One-time"
            val dates = if (single) {
                check(task.isScheduledOn(today)) { "This task is not planned for today." }
                check(dao.completionCount(id, today.toString()) == 0) { "Today's task is already completed." }
                check(today.atTime(parsed).isAfter(now)) { "Choose a later time today." }
                listOf(today)
            } else if (task.type == "One-time") {
                val date = LocalDate.parse(task.scheduledDate)
                check(dao.completionCount(id, date.toString()) == 0) { "This task is already completed." }
                check(date.atTime(parsed).isAfter(now)) { "Choose a future time." }
                listOf(date)
            } else {
                val first = maxOf(today, LocalDate.parse(task.scheduledDate))
                (0L..7L).map { first.plusDays(it) }.filter {
                    task.isScheduledOn(it) && it.atTime(parsed).isAfter(now) &&
                        dao.completionCount(id, it.toString()) == 0
                }
            }
            val all = dao.getActiveTasksNow()
            val changes = dao.getAllTimeChanges()
            val warnings = dates.flatMap { date ->
                val nearby = (-1L..1L).flatMap { offset ->
                    val day = date.plusDays(offset)
                    all.filter { other -> other.isScheduledOn(day) && !(other.id == id && day == date) }
                        .map { other ->
                            val otherTime = if (other.id == id && !single && !day.isBefore(today)) storedTime
                                else TaskTimes.time(other, day, changes)
                            other.copy(type = "One-time", scheduledDate = day.toString(), startTime = otherTime)
                        }
                }
                SmartScheduler.conflicts(date, storedTime, task.durationMinutes, nearby, sleep)
            }.distinct()
            if (warnings.isNotEmpty() && !acceptConflict) return@withTransaction Result(false, warnings)
            if (single) {
                dao.saveTimeChange(TaskTimeChange(id, today.toString(), storedTime))
                updated = task
            } else {
                val changed = task.copy(startTime = storedTime)
                dao.update(changed)
                dao.clearFutureTimeChanges(id, today.toString())
                updated = changed
            }
            Result(true)
        }
        if (!result.saved) return result
        val alarmWarning = try {
            ReminderScheduler.cancel(app, id)
            ReminderNotifications.dismiss(app, id)
            runCatching {
                app.startService(android.content.Intent(app, com.pranay.stgmanager.reminder.AlarmPlaybackService::class.java).apply {
                    action = "STG_STOP_PLAYBACK"
                    putExtra("task_id", id)
                    Workspace.tag(this, app)
                })
            }
            val task = requireNotNull(updated)
            if (task.reminderEnabled) {
                ReminderScheduler.scheduleTask(app, task)
                if (!ReminderScheduler.hasExactPermission(app)) "Time saved. Allow exact alarms for precise reminders." else ""
            } else ""
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            "Time saved, but the alarm could not be updated. Toggle Task Alarm off and on to retry."
        }
        return result.copy(alarmWarning = alarmWarning)
    }
}
