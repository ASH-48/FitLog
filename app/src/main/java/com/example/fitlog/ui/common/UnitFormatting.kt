package com.example.fitlog.ui.common

import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import com.example.fitlog.domain.model.TimeFormatUtils
import kotlin.math.roundToLong

/** Число без единицы: время -> MM:SS / MM:SS.mmm, км -> "2.5", остальное как есть. */
fun formatUnitValue(
    value: Long,
    unit: ExerciseUnit,
    timeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS
): String = when (unit) {
    ExerciseUnit.REPS, ExerciseUnit.METERS -> value.toString()
    ExerciseUnit.TIME -> TimeFormatUtils.formatTime(value, timeFormat)
    ExerciseUnit.KILOMETERS -> formatKilometers(value)
}

/** Десятые доли км -> "3" или "2.5". */
fun formatKilometers(tenths: Long): String =
    if (tenths % 10L == 0L) {
        (tenths / 10L).toString()
    } else {
        (tenths / 10.0).toString()
    }

fun formatValueWithUnit(
    value: Long,
    unit: ExerciseUnit,
    timeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS
): String = when (unit) {
    ExerciseUnit.KILOMETERS -> "${formatKilometers(value)} км"
    ExerciseUnit.TIME -> TimeFormatUtils.formatTime(value, timeFormat)
    else -> "$value ${unit.shortLabel}"
}

/** "45 / 60 раз", "01:30 / 02:00", "2.5 / 5 км". */
fun formatPair(
    done: Long,
    planned: Long?,
    unit: ExerciseUnit,
    timeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS
): String = buildString {
    if (planned == null) {
        append(formatValueWithUnit(done, unit, timeFormat))
    } else if (unit == ExerciseUnit.TIME) {
        append(formatUnitValue(done, unit, timeFormat))
            .append(" / ")
            .append(formatUnitValue(planned, unit, timeFormat))
    } else {
        append(formatUnitValue(done, unit, timeFormat))
            .append(" / ")
            .append(formatUnitValue(planned, unit, timeFormat))
            .append(' ')
            .append(unit.shortLabel)
    }
}

/** "45 / 60 раз" + скобки: "80 / 40 раз (20) (20)". */
fun formatEntryValues(
    done: Long?,
    planned: Long?,
    debtApplied: List<Long>,
    unit: ExerciseUnit,
    timeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS
): String = buildString {
    append(formatPair(done ?: 0L, planned, unit, timeFormat))
    if (debtApplied.isNotEmpty()) {
        append(" (")
            .append(debtApplied.joinToString(") (") {
                formatUnitValue(it, unit, timeFormat)
            })
            .append(")")
    }
}

/** Ввод в единице упражнения -> целое значение в БД (км: 2.5 -> 25). */
fun parseUnitValue(text: String, unit: ExerciseUnit): Long? = when (unit) {
    ExerciseUnit.KILOMETERS ->
        text.trim().replace(',', '.').toDoubleOrNull()?.times(10)?.roundToLong()

    ExerciseUnit.TIME -> TimeFormatUtils.parseTimeTokenToMillis(text)

    else -> text.trim().toLongOrNull()
}

/** Значение из БД для предзаполнения поля ввода. */
fun formatUnitInput(value: Long, unit: ExerciseUnit): String = when (unit) {
    ExerciseUnit.KILOMETERS -> formatKilometers(value)
    ExerciseUnit.TIME -> TimeFormatUtils.formatTime(value, TimeFormat.MINUTES_SECONDS)
    else -> value.toString()
}

/** Для километров разрешаем точку/запятую, для остальных — только цифры. */
fun filterUnitInput(text: String, unit: ExerciseUnit): String =
    if (unit == ExerciseUnit.KILOMETERS) {
        text.filter { it.isDigit() || it == '.' || it == ',' }
    } else {
        text.filter(Char::isDigit)
    }
