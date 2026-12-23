package com.example.fitlog.domain.model

/** Что показывать на «Сегодня». */
enum class TodayFilterMode {
    /** Только упражнения с планом, долгом или введённым прогрессом. */
    BY_PLAN,

    /** Все активные упражнения. */
    ALL
}

/** Порядок карточек на «Сегодня». */
enum class ExerciseOrderMode {
    /** Ручной порядок sortOrder (с перетаскиванием). */
    MANUAL,

    /** По имени А–Я. */
    NAME
}

/** Куда девать выполненные упражнения (done >= planned и долг закрыт). */
enum class CompletedEntriesMode {
    KEEP,
    MOVE_DOWN,
    HIDE
}
