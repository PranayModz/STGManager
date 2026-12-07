package com.pranay.stgmanager.utils

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeUtils {

    private val displayFormatter =
        DateTimeFormatter.ofPattern(
            "hh:mm a",
            Locale.ENGLISH
        )

    fun formatTime(time: String): String {
        return runCatching {
            LocalTime.parse(time)
                .format(displayFormatter)
        }.getOrDefault(time)
    }

    fun formatDuration(minutes: Int): String {

        if (minutes <= 0) return "0 min"

        val hours = minutes / 60
        val remainingMinutes = minutes % 60

        val parts = mutableListOf<String>()

        if (hours > 0) {
            parts.add(
                "$hours ${if (hours == 1) "hr" else "hrs"}"
            )
        }

        if (remainingMinutes > 0) {
            parts.add("$remainingMinutes min")
        }

        return parts.joinToString(" ")
    }

    fun formatEndTime(
        startTime: String,
        durationMinutes: Int
    ): String {

        return runCatching {

            val start = LocalTime.parse(startTime)

            val end = start.plusMinutes(
                durationMinutes.toLong()
            )

            val overnight =
                start.toSecondOfDay().toLong() +
                durationMinutes.toLong() * 60 >= 86400

            end.format(displayFormatter) +
                if (overnight) " (next day)" else ""

        }.getOrDefault("--")
    }

    fun formatStreak(days: Int): String {
        return "$days ${if (days == 1) "day" else "days"}"
    }
}
