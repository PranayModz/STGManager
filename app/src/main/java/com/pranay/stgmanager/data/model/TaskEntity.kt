package com.pranay.stgmanager.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val category: String = "Personal",
    val type: String = "Daily",
    val priority: String = "Medium",
    val startTime: String = "09:00",
    val durationMinutes: Int = 30,
    val scheduledDate: String = LocalDate.now().toString(),
    val weekdays: String = "1,2,3,4,5",
    val reminderEnabled: Boolean = false,
    val notes: String = "",
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun isScheduledOn(date: LocalDate): Boolean {
        if (archived) return false

        val firstDate = LocalDate.parse(scheduledDate)

        if (date.isBefore(firstDate)) return false

        return when (type) {
            "Daily" -> true
            "Weekly" -> weekdays.split(",")
                .contains(date.dayOfWeek.value.toString())
            "One-time" -> date == firstDate
            else -> false
        }
    }
}