package com.example.fitlog.domain.model

/**
 * Единица измерения упражнения.
 *
 * Значения в БД всегда целые:
 *  - REPS/MINUTES/SECONDS — как есть;
 *  - KILOMETERS — десятые доли километра (25 = 2.5 км).
 */
enum class ExerciseUnit(val title: String, val shortLabel: String) {
    REPS("Повторы", "раз"),
    MINUTES("Минуты", "мин"),
    SECONDS("Секунды", "сек"),
    KILOMETERS("Километры", "км"),
    METERS("Метры", "м")
}
