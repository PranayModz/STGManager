package com.pranay.stgmanager.data.repository

import androidx.room.withTransaction
import com.pranay.stgmanager.data.local.STGDatabase
import com.pranay.stgmanager.data.model.FocusSession
import com.pranay.stgmanager.data.model.TaskCompletion
import java.time.LocalDate

class FocusRepository(
    private val database: STGDatabase
) {
    private val dao = database.taskDao()

    val session = dao.observeFocusSession()

    suspend fun start(taskId: Long) {

        database.withTransaction {

            check(dao.getFocusSession() == null) {
                "Finish or cancel the existing session first."
            }

            val task = requireNotNull(
                dao.getActiveTask(taskId)
            ) {
                "Task is no longer available."
            }

            val today = LocalDate.now()

            check(task.isScheduledOn(today)) {
                "Task is not scheduled for today."
            }

            check(
                dao.completionCount(
                    taskId,
                    today.toString()
                ) == 0
            ) {
                "Task is already completed."
            }

            dao.insertFocusSession(
                FocusSession(
                    taskId = task.id,
                    date = today.toString(),
                    title = task.title,
                    category = task.category,
                    plannedMinutes = task.durationMinutes,
                    runningSince = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun pause(taskId: Long) {

        database.withTransaction {

            val current = dao.getFocusSession()
                ?: return@withTransaction

            if (current.taskId != taskId ||
                current.runningSince == null
            ) return@withTransaction

            dao.updateFocusSession(
                current.copy(
                    elapsedMillis = current.elapsed(),
                    runningSince = null
                )
            )
        }
    }

    suspend fun resume(taskId: Long) {

        database.withTransaction {

            val current = dao.getFocusSession()
                ?: return@withTransaction

            if (current.taskId != taskId ||
                current.runningSince != null
            ) return@withTransaction

            dao.updateFocusSession(
                current.copy(
                    runningSince = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun cancel(taskId: Long) {

        database.withTransaction {
            dao.removeFocusSession(taskId)
        }
    }

    suspend fun finish(taskId: Long) {

        database.withTransaction {

            val current = dao.getFocusSession()
                ?: return@withTransaction

            if (current.taskId != taskId)
                return@withTransaction

            check(dao.getActiveTask(taskId) != null) {
                "Task no longer exists."
            }

            dao.complete(
                TaskCompletion(
                    taskId = current.taskId,
                    date = current.date,
                    durationMinutes = current.plannedMinutes,
                    category = current.category,
                    actualFocusSeconds = current.elapsed() / 1000
                )
            )

            dao.removeFocusSession(taskId)
        }
    }
}
