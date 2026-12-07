package com.pranay.stgmanager.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pranay.stgmanager.data.local.STGDatabase
import com.pranay.stgmanager.data.repository.TaskRepository
import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.reminder.ReminderScheduler
import com.pranay.stgmanager.reminder.ReminderNotifications
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

class TaskViewModel(application: Application) :
    AndroidViewModel(application) {

    private val appContext =
        application.applicationContext

    private val operationLock = Mutex()

    private val repository = TaskRepository(
        STGDatabase.getDatabase(application).taskDao()
    )

    val tasks = repository.tasks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val completions = repository.completions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun saveTask(task: TaskEntity) {

        viewModelScope.launch {

            operationLock.withLock {

                val savedId = repository.save(task)

                val savedTask = task.copy(
                    id = savedId
                )

                try {

                    ReminderScheduler.cancel(
                        appContext,
                        savedId
                    )

                    ReminderNotifications.dismiss(
                        appContext,
                        savedId
                    )

                    if (
                        savedTask.reminderEnabled &&
                        !savedTask.archived
                    ) {

                        val scheduled =
                            ReminderScheduler.schedule(
                                appContext,
                                savedTask
                            )

                        Log.d(
                            "STGReminder",
                            "Task ${savedTask.title}, " +
                            "ID: $savedId, " +
                            "Scheduled: $scheduled"
                        )
                    }

                } catch (e: Exception) {

                    Log.e(
                        "STGReminder",
                        "Unable to schedule reminder",
                        e
                    )
                }
            }
        }
    }

    fun deleteTask(task: TaskEntity) {

        viewModelScope.launch {

            operationLock.withLock {

                repository.delete(task)

                ReminderScheduler.cancel(
                    appContext,
                    task.id
                )

                ReminderNotifications.dismiss(
                    appContext,
                    task.id
                )
            }
        }
    }

    fun setCompleted(
        task: TaskEntity,
        completed: Boolean,
        date: LocalDate = LocalDate.now()
    ) {

        viewModelScope.launch {

            operationLock.withLock {

                if (completed) {

                    repository.complete(task, date)

                    ReminderNotifications.dismiss(
                        appContext,
                        task.id
                    )

                } else {

                    repository.undo(
                        task.id,
                        date
                    )

                    if (task.reminderEnabled) {

                        ReminderScheduler.schedule(
                            appContext,
                            task
                        )
                    }
                }
            }
        }
    }
}
