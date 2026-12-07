package com.pranay.stgmanager.scheduler

import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.data.repository.SleepSettings
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class SmartSchedulerTest {

    private val date = LocalDate.of(2026, 12, 6)

    private val sleep = SleepSettings(
        enabled = true,
        sleepTime = "23:00",
        wakeTime = "07:00"
    )

    private val workout = TaskEntity(
        id = 1,
        title = "Workout",
        startTime = "18:00",
        durationMinutes = 60,
        scheduledDate = date.toString()
    )

    @Test
    fun detectsTaskOverlap() {

        val result = SmartScheduler.conflicts(
            date, "18:30", 60,
            listOf(workout), sleep
        )

        assertTrue(result.isNotEmpty())
    }

    @Test
    fun allowsAdjacentTasks() {

        val result = SmartScheduler.conflicts(
            date, "19:00", 60,
            listOf(workout), sleep
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun protectsNightSleep() {

        val result = SmartScheduler.conflicts(
            date, "23:30", 60,
            emptyList(), sleep
        )

        assertTrue(result.isNotEmpty())
    }

    @Test
    fun protectsEarlyMorningSleep() {

        val result = SmartScheduler.conflicts(
            date, "05:00", 30,
            emptyList(), sleep
        )

        assertTrue(result.isNotEmpty())
    }

    @Test
    fun allowsTaskWhenSleepProtectionDisabled() {

        val result = SmartScheduler.conflicts(
            date, "05:00", 30,
            emptyList(),
            sleep.copy(enabled = false)
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun ignoresCurrentTaskWhileEditing() {

        val result = SmartScheduler.conflicts(
            date, "18:00", 60,
            listOf(workout), sleep,
            excludeId = workout.id
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun detectsOvernightTaskConflict() {

        val overnight = workout.copy(
            title = "Night Project",
            startTime = "23:30",
            durationMinutes = 120,
            scheduledDate = date.minusDays(1).toString()
        )

        val result = SmartScheduler.conflicts(
            date, "00:30", 30,
            listOf(overnight),
            sleep.copy(enabled = false)
        )

        assertTrue(result.isNotEmpty())
    }

    @Test
    fun suggestedSlotsAreConflictFree() {

        val dates = listOf(date)

        val suggestions = SmartScheduler.suggestTimes(
            dates = dates,
            duration = 60,
            tasks = listOf(workout),
            sleep = sleep,
            preferredTime = "18:00"
        )

        assertTrue(suggestions.isNotEmpty())

        suggestions.forEach { time ->

            assertTrue(
                SmartScheduler.conflicts(
                    date, time, 60,
                    listOf(workout), sleep
                ).isEmpty()
            )
        }
    }

    @Test
    fun weeklyRecurrenceUsesSelectedDays() {

        val dates = SmartScheduler.occurrenceDates(
            date,
            "Weekly",
            setOf(1, 3, 5)
        )

        assertEquals(3, dates.size)

        assertTrue(
            dates.all {
                it.dayOfWeek.value in setOf(1, 3, 5)
            }
        )
    }

    @Test
    fun dailyRecurrenceChecksSevenDays() {

        assertEquals(
            7,
            SmartScheduler.occurrenceDates(
                date, "Daily", emptySet()
            ).size
        )
    }

    @Test
    fun reportsNoSlotWhenDurationCannotFit() {

        val suggestions = SmartScheduler.suggestTimes(
            dates = listOf(date),
            duration = 1440,
            tasks = emptyList(),
            sleep = sleep
        )

        assertTrue(suggestions.isEmpty())
    }
}
