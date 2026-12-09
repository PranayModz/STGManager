package com.pranay.stgmanager.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "focus_sessions")
data class FocusSession(
    @PrimaryKey
    val id: Int = 1,
    val taskId: Long,
    val date: String,
    val title: String,
    val category: String,
    val plannedMinutes: Int,
    val elapsedMillis: Long = 0,
    val runningSince: Long? = null
) {
    fun elapsed(now: Long = System.currentTimeMillis()): Long {
        return elapsedMillis +
            (runningSince?.let {
                (now - it).coerceAtLeast(0L)
            } ?: 0L)
    }
}
