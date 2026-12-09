package com.pranay.stgmanager.data.repository

import com.pranay.stgmanager.data.local.TaskDao
import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.data.model.TaskCompletion
import java.time.LocalDate

class TaskRepository(private val dao: TaskDao) {

    val tasks = dao.observeTasks()

    val completions = dao.observeCompletions()

    suspend fun save(task: TaskEntity): Long {

        return if (task.id == 0L) {

            dao.insert(task)

        } else {

            dao.update(task)
            task.id
        }
    }

    suspend fun delete(task: TaskEntity) {
        dao.archiveWithSession(task.id)
    }

    suspend fun complete(
        task: TaskEntity,
        date: LocalDate
    ) {

        if (!task.isScheduledOn(date)) return

        dao.completeWithSession(
            TaskCompletion(
                taskId = task.id,
                date = date.toString(),
                durationMinutes = task.durationMinutes,
                category = task.category
            )
        )
    }

    suspend fun undo(
        taskId: Long,
        date: LocalDate
    ) {
        dao.undoCompletion(
            taskId,
            date.toString()
        )
    }
}
