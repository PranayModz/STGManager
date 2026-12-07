package com.pranay.stgmanager.scheduler

import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.data.repository.SleepSettings
import java.time.LocalDate
import java.time.LocalTime
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object SmartScheduler {

    private val storageFormat =
        DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

    private fun overlaps(
        startA: LocalDateTime,
        endA: LocalDateTime,
        startB: LocalDateTime,
        endB: LocalDateTime
    ): Boolean {
        return startA.isBefore(endB) &&
            endA.isAfter(startB)
    }

    fun conflicts(
        date: LocalDate,
        startTime: String,
        duration: Int,
        tasks: List<TaskEntity>,
        sleep: SleepSettings,
        excludeId: Long = 0
    ): List<String> {

        if (duration !in 1..1440) {
            return listOf("Invalid task duration")
        }

        val start = date.atTime(
            LocalTime.parse(startTime)
        )

        val end = start.plusMinutes(duration.toLong())

        val warnings = mutableListOf<String>()

        // Check previous, current and next day
        // to handle tasks crossing midnight.

        for (offset in -1L..1L) {

            val checkDate = date.plusDays(offset)

            tasks.filter {
                !it.archived &&
                it.id != excludeId &&
                it.isScheduledOn(checkDate)
            }.forEach { task ->

                val existingStart = checkDate.atTime(
                    LocalTime.parse(task.startTime)
                )

                val existingEnd = existingStart.plusMinutes(
                    task.durationMinutes.toLong()
                )

                if (overlaps(
                    start, end,
                    existingStart, existingEnd
                )) {
                    warnings.add(
                        "Overlaps with ${task.title} ($checkDate)"
                    )
                }
            }

            if (sleep.enabled) {

                val bed = LocalTime.parse(sleep.sleepTime)
                val wake = LocalTime.parse(sleep.wakeTime)

                if (bed != wake) {

                    val sleepStart = checkDate.atTime(bed)

                    val wakeDate =
                        if (wake.isBefore(bed))
                            checkDate.plusDays(1)
                        else checkDate

                    val sleepEnd = wakeDate.atTime(wake)

                    if (overlaps(
                        start, end,
                        sleepStart, sleepEnd
                    )) {
                        warnings.add(
                            "Overlaps protected sleep hours"
                        )
                    }
                }
            }
        }

        return warnings.distinct()
    }

    fun occurrenceDates(
        firstDate: LocalDate,
        type: String,
        weekdays: Set<Int>
    ): List<LocalDate> {

        return when (type) {

            "Daily" -> (0L..6L).map {
                firstDate.plusDays(it)
            }

            "Weekly" -> (0L..6L).map {
                firstDate.plusDays(it)
            }.filter {
                it.dayOfWeek.value in weekdays
            }

            else -> listOf(firstDate)
        }
    }

    fun seriesConflicts(
        dates: List<LocalDate>,
        startTime: String,
        duration: Int,
        tasks: List<TaskEntity>,
        sleep: SleepSettings,
        excludeId: Long = 0
    ): List<String> {

        return dates.flatMap { date ->

            conflicts(
                date, startTime, duration,
                tasks, sleep, excludeId
            )
        }.distinct()
    }

    fun suggestTimes(
        dates: List<LocalDate>,
        duration: Int,
        tasks: List<TaskEntity>,
        sleep: SleepSettings,
        excludeId: Long = 0,
        preferredTime: String = "09:00",
        limit: Int = 3
    ): List<String> {

        if (dates.isEmpty() ||
            duration !in 1..1440 ||
            limit <= 0
        ) return emptyList()

        val preferred = LocalTime.parse(preferredTime)
        val preferredMinute =
            preferred.hour * 60 + preferred.minute

        val candidates = (0 until 1440 step 15)
            .sortedBy { minute ->
                kotlin.math.abs(minute - preferredMinute)
            }

        val results = mutableListOf<String>()

        for (minute in candidates) {

            val time = LocalTime.of(
                minute / 60,
                minute % 60
            ).format(storageFormat)

            if (seriesConflicts(
                dates,
                time,
                duration,
                tasks,
                sleep,
                excludeId
            ).isEmpty()) {

                results.add(time)

                if (results.size >= limit) break
            }
        }

        return results
    }
}
