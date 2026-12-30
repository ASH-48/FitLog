package com.example.fitlog.domain.model

/**
 * Точность отображения временных упражнений.
 *
 * Значения всегда хранятся в миллисекундах (Long).
 */
enum class TimeFormat(val title: String) {
    /** MM:SS, при часе и больше — H:MM:SS. */
    MINUTES_SECONDS("Мин:Сек"),

    /** MM:SS.mmm. */
    WITH_MILLIS("Мин:Сек.Мс")
}
