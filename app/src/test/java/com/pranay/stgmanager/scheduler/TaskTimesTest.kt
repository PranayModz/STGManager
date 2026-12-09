package com.pranay.stgmanager.scheduler

import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.data.model.TaskTimeChange
import com.pranay.stgmanager.reminder.ReminderScheduler
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class TaskTimesTest {
    private val date = LocalDate.of(2026, 12, 9)
    private val task = TaskEntity(id = 1L, title = "Study", startTime = "18:00", scheduledDate = date.toString(), reminderEnabled = true)
    private val changes = listOf(TaskTimeChange(1L, date.toString(), "20:00"))

    @Test fun todayChangesButTomorrowDoesNot() {
        assertEquals("20:00", TaskTimes.time(task, date, changes))
        assertEquals("18:00", TaskTimes.time(task, date.plusDays(1), changes))
        assertEquals("18:00", TaskTimes.time(task.copy(id = 2L), date, changes))
    }

    @Test fun alarmUsesChangedTime() {
        assertEquals(date.atTime(20, 0), ReminderScheduler.nextOccurrence(task, date.atTime(19, 0), changes))
        assertEquals(date.plusDays(1).atTime(18, 0), ReminderScheduler.nextOccurrence(task, date.atTime(21, 0), changes))
    }

    @Test fun disabledAndOneTimeAlarmsDoNotRepeat() {
        assertNull(ReminderScheduler.nextOccurrence(task.copy(reminderEnabled = false), date.atTime(19, 0), changes))
        assertNull(ReminderScheduler.nextOccurrence(task.copy(type = "One-time"), date.atTime(21, 0), changes))
    }
}
