package com.example.fitlog.domain.parser

import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import java.time.LocalDate

/** Результат разбора текста заметки. */
data class ParseResult(
    val days: List<ParsedDay> = emptyList(),
    val unrecognizedLines: List<UnrecognizedLine> = emptyList()
) {
    val entryCount: Int get() = days.sumOf { it.entries.size }

    val isEmpty: Boolean get() = days.isEmpty() && unrecognizedLines.isEmpty()
}

/** Разобранный день. */
data class ParsedDay(
    val date: LocalDate,
    val status: DayStatus = DayStatus.NONE,
    val note: String? = null,
    val ambiguousDate: Boolean = false,
    val entries: List<ParsedEntry> = emptyList()
)

/** Разобранная запись упражнения. */
data class ParsedEntry(
    val rawLine: String,
    val exerciseId: Long?,
    val exerciseName: String?,
    val exerciseUnit: ExerciseUnit? = null,
    val exerciseTimeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS,
    val done: Long?,
    val planned: Long?,
    val debtApplied: List<Long> = emptyList(),
    val usedDefaultExercise: Boolean = false
)

/** Строка, которую не удалось разобрать. Не теряется, показывается на предпросмотре. */
data class UnrecognizedLine(
    val rawLine: String,
    val reason: String,
    val nearDate: LocalDate? = null
)
