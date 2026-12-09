package com.pranay.stgmanager.data.model

import androidx.room.Entity

@Entity(tableName = "task_time_changes", primaryKeys = ["taskId", "date"])
data class TaskTimeChange(
    val taskId: Long,
    val date: String,
    val newTime: String
)
