package com.pranay.stgmanager.data.local

import androidx.room.*
import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.data.model.TaskCompletion
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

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