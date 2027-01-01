package com.example.fitlog.domain.model

/**
 * Точность отображения временных упражнений.
 *
 * Значения всегда хранятся в миллисекундах (Long).
 */
enum class TimeFormat(
    val title: String,
    /** Показывать ли формат в выпадающем списке настройки упражнения. */
    val shownInPicker: Boolean = true
) {
    /** HH:MM — часы и минуты, секунды отбрасываются при отображении. */
    HOURS_MINUTES("Часы : Мин (01:39)"),

    /** H:MM:SS — часы, минуты и секунды. */
    HOURS_MINUTES_SECONDS("Часы : Мин : Сек (1:39:00)"),

    /** MM:SS, при часе и больше — H:MM:SS. */
    MINUTES_SECONDS("Мин : Сек (01:45)"),

    /** MM:SS.mmm. */
    MINUTES_SECONDS_MILLIS("Мин : Сек . Мс (01:45.320)"),

    /** Старое сохранённое значение, эквивалентно [MINUTES_SECONDS_MILLIS]. */
    WITH_MILLIS("Мин : Сек . Мс (01:45.320)", shownInPicker = false);

    /** Формат с точностью до миллисекунд (включая устаревшее значение). */
    val hasMillis: Boolean
        get() = this == MINUTES_SECONDS_MILLIS || this == WITH_MILLIS

    companion object {
        /** Форматы для выпадающего списка настройки упражнения. */
        val pickerValues: List<TimeFormat>
            get() = entries.filter { it.shownInPicker }

        /** Приводит устаревшее сохранённое значение к актуальному варианту для UI. */
        fun forPicker(format: TimeFormat): TimeFormat =
            if (format == WITH_MILLIS) MINUTES_SECONDS_MILLIS else format
    }
}
