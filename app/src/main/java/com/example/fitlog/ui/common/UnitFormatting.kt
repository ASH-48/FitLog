package com.example.fitlog.ui.common

import com.example.fitlog.domain.model.ExerciseUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/** Число без единицы: секунды -> "1 мин 30 сек", км -> "2.5". */
fun formatUnitValue(value: Int, unit: ExerciseUnit): String = when (unit) {
    ExerciseUnit.REPS, ExerciseUnit.MINUTES, ExerciseUnit.METERS -> value.toString()
    ExerciseUnit.SECONDS -> formatSeconds(value)
    ExerciseUnit.KILOMETERS -> formatKilometers(value)
}

fun formatSeconds(value: Int): String {
    val sign = if (value < 0) "−" else ""
    val absValue = abs(value)
    if (absValue < 60) return "$sign$absValue сек"
    val minutes = absValue / 60
    val seconds = absValue % 60
    return if (seconds == 0) {
        "$sign$minutes мин"
    } else {
        "$sign$minutes мин $seconds сек"
    }
}

/** Десятые доли км -> "3" или "2.5". */
fun formatKilometers(tenths: Int): String =
    if (tenths % 10 == 0) {
        (tenths / 10).toString()
    } else {
        (tenths / 10.0).toString()
    }

fun formatValueWithUnit(value: Int, unit: ExerciseUnit): String = when (unit) {
    ExerciseUnit.KILOMETERS -> "${formatKilometers(value)} км"
    ExerciseUnit.SECONDS -> formatSeconds(value)
    else -> "$value ${unit.shortLabel}"
}

/** "45 / 60 раз", "1 мин 30 сек / 2 мин", "2.5 / 5 км". */
fun formatPair(done: Int, planned: Int?, unit: ExerciseUnit): String = buildString {
    if (planned == null) {
        append(formatValueWithUnit(done, unit))
    } else if (unit == ExerciseUnit.SECONDS) {
        append(formatSeconds(done)).append(" / ").append(formatSeconds(planned))
    } else {
        append(formatUnitValue(done, unit))
            .append(" / ")
            .append(formatUnitValue(planned, unit))
            .append(' ')
            .append(unit.shortLabel)
    }
}

/** "45 / 60 раз" + скобки: "80 / 40 раз (20) (20)". */
fun formatEntryValues(
    done: Int?,
    planned: Int?,
    debtApplied: List<Int>,
    unit: ExerciseUnit
): String = buildString {
    append(formatPair(done ?: 0, planned, unit))
    if (debtApplied.isNotEmpty()) {
        append(" (")
            .append(debtApplied.joinToString(") (") { formatUnitValue(it, unit) })
            .append(")")
    }
}

/** Ввод в единице упражнения -> целое значение в БД (км: 2.5 -> 25). */
fun parseUnitValue(text: String, unit: ExerciseUnit): Int? = when (unit) {
    ExerciseUnit.KILOMETERS ->
        text.trim().replace(',', '.').toDoubleOrNull()?.times(10)?.roundToInt()

    else -> text.trim().toIntOrNull()
}

/** Значение из БД для предзаполнения поля ввода. */
fun formatUnitInput(value: Int, unit: ExerciseUnit): String = when (unit) {
    ExerciseUnit.KILOMETERS -> formatKilometers(value)
    else -> value.toString()
}

/** Для километров разрешаем точку/запятую, для остальных — только цифры. */
fun filterUnitInput(text: String, unit: ExerciseUnit): String =
    if (unit == ExerciseUnit.KILOMETERS) {
        text.filter { it.isDigit() || it == '.' || it == ',' }
    } else {
        text.filter(Char::isDigit)
    }
