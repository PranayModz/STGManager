package com.pranay.stgmanager.data.local

import androidx.room.*
import com.pranay.stgmanager.data.model.TaskTimeChange
import com.pranay.stgmanager.data.model.FocusSession
import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.data.model.TaskCompletion
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    // STG_BACKUP_V1
    @Query("SELECT * FROM tasks ORDER BY id")
    suspend fun backupTasks(): List<TaskEntity>

    @Query("SELECT * FROM task_completions")
    suspend fun backupCompletions(): List<TaskCompletion>

    @Query("DELETE FROM task_time_changes")
    suspend fun backupClearTimes()

    @Query("DELETE FROM task_completions")
    suspend fun backupClearCompletions()

    @Query("DELETE FROM tasks")
    suspend fun backupClearTasks()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun backupInsertTasks(tasks: List<TaskEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun backupInsertCompletions(completions: List<TaskCompletion>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun backupInsertTimes(changes: List<TaskTimeChange>)
    @Query("SELECT * FROM task_time_changes")
    fun observeTimeChanges(): Flow<List<TaskTimeChange>>

    @Query("SELECT * FROM task_time_changes WHERE taskId = :taskId")
    suspend fun getTimeChanges(taskId: Long): List<TaskTimeChange>

    @Query("SELECT * FROM task_time_changes")
    suspend fun getAllTimeChanges(): List<TaskTimeChange>

    @Query("SELECT * FROM tasks WHERE archived = 0")
    suspend fun getActiveTasksNow(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveTimeChange(change: TaskTimeChange)

    @Query("DELETE FROM task_time_changes WHERE taskId = :taskId AND date >= :date")
    suspend fun clearFutureTimeChanges(taskId: Long, date: String)

    @Query("DELETE FROM task_time_changes WHERE taskId = :taskId")
    suspend fun clearTaskTimeChanges(taskId: Long)

    @Query("SELECT * FROM focus_sessions WHERE id = 1")
    fun observeFocusSession(): Flow<FocusSession?>

    @Query("SELECT * FROM focus_sessions WHERE id = 1")
    suspend fun getFocusSession(): FocusSession?

    @Query("SELECT * FROM tasks WHERE id = :taskId AND archived = 0")
    suspend fun getActiveTask(taskId: Long): TaskEntity?

    @Query("SELECT COUNT(*) FROM task_completions WHERE taskId = :taskId AND date = :date")
    suspend fun completionCount(taskId: Long, date: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFocusSession(session: FocusSession)

    @Update
    suspend fun updateFocusSession(session: FocusSession)

    @Query("DELETE FROM focus_sessions WHERE taskId = :taskId")
    suspend fun removeFocusSession(taskId: Long)

    @Query("DELETE FROM focus_sessions WHERE taskId = :taskId AND date = :date")
    suspend fun removeFocusOccurrence(taskId: Long, date: String)

    @Transaction
    suspend fun archiveWithSession(taskId: Long) {
        archive(taskId)
        clearTaskTimeChanges(taskId)
        removeFocusSession(taskId)
    }

    @Transaction
    suspend fun completeWithSession(completion: TaskCompletion) {
        complete(completion)
        removeFocusOccurrence(completion.taskId, completion.date)
    }


    @Query("SELECT * FROM tasks WHERE archived = 0 ORDER BY startTime ASC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Query("UPDATE tasks SET archived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("SELECT * FROM task_completions ORDER BY date DESC")
    fun observeCompletions(): Flow<List<TaskCompletion>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun complete(completion: TaskCompletion)

    @Query("DELETE FROM task_completions WHERE taskId = :taskId AND date = :date")
    suspend fun undoCompletion(taskId: Long, date: String)
}

