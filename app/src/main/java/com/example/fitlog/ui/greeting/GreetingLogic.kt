package com.example.fitlog.ui.greeting

enum class DayPart(val greeting: String) {
    MORNING("Доброе утро"),
    DAY("Добрый день"),
    EVENING("Добрый вечер"),
    NIGHT("Доброй ночи")
}

/** Часть суток по локальному часу: 05–11 утро, 12–17 день, 18–22 вечер, 23–04 ночь. */
fun dayPartForHour(hour: Int): DayPart {
    val normalized = ((hour % 24) + 24) % 24
    return when (normalized) {
        in 5..11 -> DayPart.MORNING
        in 12..17 -> DayPart.DAY
        in 18..22 -> DayPart.EVENING
        else -> DayPart.NIGHT
    }
}

/** «Добрый день, Имя!» или без восклицательного знака для подзаголовка шапки. */
fun greetingWithName(
    hour: Int,
    name: String,
    exclamation: Boolean = true
): String {
    val cleanName = name.trim()
    val base = dayPartForHour(hour).greeting
    val withName = if (cleanName.isEmpty()) base else "$base, $cleanName"
    return if (exclamation) "$withName!" else withName
}

/** Мотивирующая сводка дня под приветствием. */
fun dayPlanSummary(plannedCount: Int): String =
    if (plannedCount > 0) {
        "Сегодня по плану: $plannedCount упр."
    } else {
        "Сегодня день отдыха 🌿"
    }
