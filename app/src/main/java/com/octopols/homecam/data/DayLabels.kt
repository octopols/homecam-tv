package com.octopols.homecam.data

import java.util.Calendar
import java.util.Locale

/** `Today`, `Yesterday`, then `Mon 4 Aug`. */
fun dayLabel(daysAgo: Int): String = when (daysAgo) {
    0 -> "Today"
    1 -> "Yesterday"
    else -> {
        val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
        String.format(
            Locale.US,
            "%s %d %s",
            WEEKDAY_NAMES[day.get(Calendar.DAY_OF_WEEK) - 1],
            day.get(Calendar.DAY_OF_MONTH),
            MONTH_NAMES[day.get(Calendar.MONTH)],
        )
    }
}

private val WEEKDAY_NAMES = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

private val MONTH_NAMES = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
)
