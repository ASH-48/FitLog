package com.example.fitlog.domain.model

/**
 * Единица измерения упражнения.
 *
 * Значения в БД всегда целые (Long):
 *  - REPS / METERS — как есть;
 *  - TIME — миллисекунды;
 *  - KILOMETERS — десятые доли километра (25 = 2.5 км).
 */
enum class ExerciseUnit(val title: String, val shortLabel: String) {
    REPS("Повторы", "раз"),
    TIME("Время", "время"),
    KILOMETERS("Километры", "км"),
    METERS("Метры", "м")
}
