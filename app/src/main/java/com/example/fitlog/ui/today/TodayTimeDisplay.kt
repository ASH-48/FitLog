package com.example.fitlog.ui.today

import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import com.example.fitlog.domain.model.TimeFormatUtils
import com.example.fitlog.ui.common.formatPair
import com.example.fitlog.ui.common.formatUnitValue

/**
 * Суммарное время за день для карточки TIME: сохранённый в БД прогресс
 * плюс ещё не зачисленная дельта активного таймера.
 */
internal fun liveTimeDoneMillis(
    doneMillis: Long,
    approachElapsedMillis: Long,
    creditedMillis: Long,
    stopwatchRunning: Boolean
): Long {
    if (!stopwatchRunning) return doneMillis
    val activeDelta = (approachElapsedMillis - creditedMillis).coerceAtLeast(0L)
    return doneMillis + activeDelta
}

/**
 * Текст верхней строки прогресса карточки TIME: во время таймера — живой
 * счётчик MM:SS.cc и план, на паузе — стандартный формат упражнения.
 */
internal fun timeProgressText(
    doneMillis: Long,
    plannedMillis: Long?,
    timeFormat: TimeFormat,
    stopwatchRunning: Boolean
): String {
    if (!stopwatchRunning) {
        return formatPair(doneMillis, plannedMillis, ExerciseUnit.TIME, timeFormat)
    }
    val live = TimeFormatUtils.formatStopwatch(doneMillis)
    return if (plannedMillis != null) {
        "$live / ${formatUnitValue(plannedMillis, ExerciseUnit.TIME, timeFormat)}"
    } else {
        live
    }
}

/** Доля шкалы прогресса (0..1); null — если плана нет или он не положительный. */
internal fun progressFraction(doneMillis: Long, plannedMillis: Long?): Float? {
    if (plannedMillis == null || plannedMillis <= 0L) return null
    return (doneMillis.toFloat() / plannedMillis).coerceIn(0f, 1f)
}
