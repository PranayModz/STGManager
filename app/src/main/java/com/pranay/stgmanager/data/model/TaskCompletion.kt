package com.pranay.stgmanager.data.model

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "task_completions",
    primaryKeys = ["taskId", "date"],
    indices = [Index("date")]
)
data class TaskCompletion(
    val taskId: Long,
    val date: String,
    val completedAt: Long = System.currentTimeMillis(),
    val durationMinutes: Int,
    val category: String,
    val actualFocusSeconds: Long? = null
)