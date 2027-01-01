package com.example.fitlog.domain.export

import com.example.fitlog.domain.model.DayRecord
import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.EntryRecord
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import com.example.fitlog.domain.model.TimeFormatUtils
import com.example.fitlog.domain.model.normalizeAlias
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Генерирует текстовый отчёт в формате, который понимает NoteParser.
 */
object NoteTextExporter {

    private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    fun export(
        days: List<DayRecord>,
        entries: List<EntryRecord>,
        exercises: List<Exercise>,
        aliasesByExercise: Map<Long, List<String>>
    ): String {
        val exerciseById = exercises.associateBy { it.id }
        val entriesByDay = entries.groupBy { it.dayEpochDay }

        return buildString {
            days.sortedBy { it.epochDay }.forEach { day ->
                append(LocalDate.ofEpochDay(day.epochDay).format(DATE_FORMAT))
                when (day.status) {
                    DayStatus.CLOSED -> append(" ✅")
                    DayStatus.OPEN -> append(" ⭕")
                    DayStatus.NONE -> Unit
                }
                appendLine()

                entriesByDay[day.epochDay]
                    .orEmpty()
                    .sortedWith(
                        compareBy(
                            { exerciseById[it.exerciseId]?.sortOrder ?: Int.MAX_VALUE },
                            { it.id }
                        )
                    )
                    .forEach { entry ->
                        val exercise = entry.exerciseId?.let(exerciseById::get) ?: return@forEach
                        val unit = exercise.unit
                        val timeFormat = exercise.timeFormat
                        val token = (aliasesByExercise[exercise.id]?.firstOrNull() ?: exercise.name)
                            .normalizeAlias()
                            .ifEmpty { exercise.name.normalizeAlias() }

                        append(formatValue(entry.done ?: 0L, unit, timeFormat))
                        entry.planned?.let {
                            append('/').append(formatValue(it, unit, timeFormat))
                        }
                        append(' ').append(token)
                        entry.debtApplied.forEach {
                            append(" (").append(formatValue(it, unit, timeFormat)).append(')')
                        }
                        appendLine()
                    }

                day.note?.takeIf { it.isNotBlank() }?.let { appendLine(it) }
                appendLine()
            }
        }.trimEnd()
    }

    /**
     * Значение для отчёта: километры дробным числом через точку,
     * время — MM:SS / MM:SS.mmm, остальные — целым.
     */
    fun formatValue(
        value: Long,
        unit: ExerciseUnit,
        timeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS
    ): String = when (unit) {
        ExerciseUnit.KILOMETERS -> formatKilometers(value)
        ExerciseUnit.TIME -> TimeFormatUtils.formatTimeToken(value, timeFormat)
        else -> value.toString()
    }

    private fun formatKilometers(tenths: Long): String =
        if (tenths % 10L == 0L) {
            (tenths / 10L).toString()
        } else {
            (tenths / 10.0).toString()
        }
}
