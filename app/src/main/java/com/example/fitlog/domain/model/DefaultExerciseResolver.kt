package com.example.fitlog.domain.model

import java.time.LocalDate

/**
 * Выбирает упражнение по умолчанию для записи без алиаса.
 *
 * Сравнивается полная дата через epochDay, а не только день и месяц:
 *  - defaultBefore = true  -> упражнение действует ВКЛЮЧИТЕЛЬНО до даты;
 *  - defaultBefore = false -> упражнение действует ПОСЛЕ даты.
 *
 * В Seed дата переключения — 2025-06-04: 04.06 ещё «Бицепс с гантелями»,
 * 05.06 уже «Отжимания».
 */
class DefaultExerciseResolver(private val exercises: List<Exercise>) {

    fun resolve(date: LocalDate): Exercise? {
        val epochDay = date.toEpochDay()
        return exercises.firstOrNull { exercise ->
            val from = exercise.defaultFromEpochDay ?: return@firstOrNull false
            when (exercise.defaultBefore) {
                true -> epochDay <= from
                false -> epochDay > from
                null -> false
            }
        }
    }
}
