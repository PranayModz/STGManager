package com.pranay.stgmanager.viewmodel

import android.content.Context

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

class TaskViewModel @JvmOverloads constructor(application: Application, workspace: Context = application) :
    AndroidViewModel(application) {

    private val appContext =
        workspace.applicationContext

    private val operationLock = Mutex()

    private val repository = TaskRepository(
        STGDatabase.getDatabase(appContext).taskDao()
    )

    val timeChanges = STGDatabase.getDatabase(appContext).taskDao()
        .observeTimeChanges().stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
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

    // STG_FOCUS_ENGINE_V1

    private val focusRepository =
        com.pranay.stgmanager.data.repository.FocusRepository(
            STGDatabase.getDatabase(appContext)
        )

    val focusSession = focusRepository.session.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    private val _focusMessage = MutableStateFlow("")

    val focusMessage = _focusMessage.asStateFlow()

    private fun focusAction(action: suspend () -> Unit) {

        viewModelScope.launch {

            operationLock.withLock {

                try {

                    _focusMessage.value = ""

                    action()

                } catch (e: Exception) {

                    if (e is kotlinx.coroutines.CancellationException)
                        throw e

                    _focusMessage.value =
                        e.message ?: "Unable to update focus session."

                    Log.e("STGFocus", "Focus action failed", e)
                }
            }
        }
    }

    fun startFocus(taskId: Long) = focusAction {
        focusRepository.start(taskId)
    }

    fun pauseFocus(taskId: Long) = focusAction {
        focusRepository.pause(taskId)
    }

    fun resumeFocus(taskId: Long) = focusAction {
        focusRepository.resume(taskId)
    }

    fun cancelFocus(taskId: Long) = focusAction {
        focusRepository.cancel(taskId)
    }

    fun finishFocus(taskId: Long) = focusAction {

        focusRepository.finish(taskId)

        ReminderNotifications.dismiss(
            appContext,
            taskId
        )
    }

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
                            ReminderScheduler.scheduleTask(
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

                        ReminderScheduler.scheduleTask(
                            appContext,
                            task
                        )
                    }
                }
            }
        }
    }
}
