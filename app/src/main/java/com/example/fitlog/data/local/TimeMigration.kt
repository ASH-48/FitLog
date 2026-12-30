package com.example.fitlog.data.local

import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat

/**
 * Чистые правила миграции старых единиц времени (MINUTES / SECONDS)
 * в миллисекунды и единицу TIME.
 */
object TimeMigration {

    const val SECONDS_TO_MILLIS = 1_000L
    const val MINUTES_TO_MILLIS = 60_000L

    /** Множитель для старых единиц; null — единица не временная. */
    fun multiplierFor(oldUnit: String): Long? = when (oldUnit) {
        "SECONDS" -> SECONDS_TO_MILLIS
        "MINUTES" -> MINUTES_TO_MILLIS
        else -> null
    }

    /** Точность отображения после перевода в TIME. */
    fun timeFormatFor(oldUnit: String): TimeFormat? = when (oldUnit) {
        "SECONDS" -> TimeFormat.WITH_MILLIS
        "MINUTES" -> TimeFormat.MINUTES_SECONDS
        else -> null
    }

    fun unitFor(oldUnit: String): ExerciseUnit = when (oldUnit) {
        "SECONDS", "MINUTES" -> ExerciseUnit.TIME
        else -> runCatching { ExerciseUnit.valueOf(oldUnit) }
            .getOrDefault(ExerciseUnit.REPS)
    }

    fun scaleValue(value: Long?, multiplier: Long): Long? =
        value?.times(multiplier)

    /** Масштабирует CSV из скобок долга: "10,20" -> "10000,20000". */
    fun scaleCsv(csv: String, multiplier: Long): String =
        csv.split(',')
            .mapNotNull { part -> part.trim().toLongOrNull() }
            .joinToString(",") { (it * multiplier).toString() }
}
