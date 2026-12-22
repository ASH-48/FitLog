package com.example.fitlog.ui.common

import java.time.format.DateTimeFormatter

val DayDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
val ShortDayDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM")

fun formatDuration(minutes: Long): String {
    val hours = minutes / 60
    val restMinutes = minutes % 60
    return when {
        hours > 0 && restMinutes > 0 -> "$hours ч $restMinutes мин"
        hours > 0 -> "$hours ч"
        else -> "$restMinutes мин"
    }
}
