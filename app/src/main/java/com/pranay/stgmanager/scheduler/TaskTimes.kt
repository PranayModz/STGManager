package com.pranay.stgmanager.scheduler

import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.data.model.TaskTimeChange
import java.time.LocalDate

object TaskTimes {
    fun time(task: TaskEntity, date: LocalDate, changes: List<TaskTimeChange>): String =
        changes.firstOrNull { it.taskId == task.id && it.date == date.toString() }
            ?.newTime ?: task.startTime
}
