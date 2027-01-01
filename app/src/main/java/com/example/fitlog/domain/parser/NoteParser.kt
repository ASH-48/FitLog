package com.example.fitlog.domain.parser

import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.ExerciseCatalog
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import com.example.fitlog.domain.model.TimeFormatUtils
import com.example.fitlog.domain.model.normalizeAlias
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Построчный парсер тренировочного дневника.
 *
 * Поддерживает:
 *  - даты `DD.MM` и `DD.MM.YYYY` (для дат без года год выводится
 *    последовательно; первая дата без явного [startYear] получает ближайший
 *    к [today] год, затем год растёт при переходе месяца назад, например
 *    `31.12` -> `01.01`);
 *  - даты без месяца `01` -> берётся месяц предыдущей даты, день помечается ambiguousDate;
 *  - диапазоны `10-15.06 сборы`;
 *  - записи `A/B`, `/B`, `A`, `(10)`, `(20)(20)`, алиасы упражнений;
 *  - маркеры дня `✅` / `⭕`;
 *  - строки-заметки без цифр.
 *
 * Парсер чистый: не знает ни о Room, ни об Android.
 */
class NoteParser(
    private val catalog: ExerciseCatalog,
    private val startYear: Int? = null,
    private val today: LocalDate = LocalDate.now()
) {
    private val days = linkedMapOf<LocalDate, MutableDay>()
    private val unrecognized = mutableListOf<UnrecognizedLine>()
    private var currentDate: LocalDate? = null
    private var lastDate: LocalDate? = null

    fun parse(text: String): ParseResult {
        days.clear()
        unrecognized.clear()
        currentDate = null
        lastDate = null

        for (rawLine in text.lineSequence()) {
            val line = normalize(rawLine)
            if (line.isEmpty()) continue
            if (isStopLine(line)) break
            if (isServiceLine(line)) continue

            when {
                parseRange(line) -> Unit
                parseFullDate(line) -> Unit
                parseDayOnlyDate(line) -> Unit
                parseStatusOnly(line) -> Unit
                else -> parseEntryOrNote(line)
            }
        }

        return ParseResult(
            days = days.values.map { it.toParsed() }.sortedBy { it.date },
            unrecognizedLines = unrecognized.toList()
        )
    }

    // ---------------------------------------------------------------- dates

    private fun parseFullDate(line: String): Boolean {
        val match = FULL_DATE.matchEntire(line) ?: return false
        val day = match.groupValues[1].toInt()
        val month = match.groupValues[2].toInt()
        val explicitYear = match.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()
        val status = statusOf(match.groupValues[4])

        val date = if (explicitYear != null) {
            dateOrNull(explicitYear, month, day)
        } else {
            resolveFullDate(day, month)
        }
        if (date == null) {
            val label = if (explicitYear != null) {
                "$day.$month.$explicitYear"
            } else {
                "$day.$month"
            }
            unrecognized += UnrecognizedLine(line, "Некорректная дата: $label", currentDate)
            return true
        }

        val mutableDay = day(date)
        if (status != DayStatus.NONE) mutableDay.status = status
        currentDate = date
        lastDate = date
        return true
    }

    private fun parseDayOnlyDate(line: String): Boolean {
        val match = DAY_ONLY.matchEntire(line) ?: return false
        val token = match.groupValues[1]
        // "01", "03" - дата; "20", "60" - обычное число (запись упражнения).
        if (token.length != 2 || !token.startsWith("0")) return false

        val previous = lastDate ?: currentDate
        if (previous == null) {
            unrecognized += UnrecognizedLine(line, "Дата без месяца, но нет предыдущей даты", null)
            return true
        }

        val yearMonth = YearMonth.from(previous)
        val dayOfMonth = token.toInt()
        if (dayOfMonth !in 1..yearMonth.lengthOfMonth()) {
            unrecognized += UnrecognizedLine(line, "Некорректное число месяца: $token", previous)
            return true
        }

        val date = yearMonth.atDay(dayOfMonth)
        val mutableDay = day(date)
        mutableDay.ambiguous = true
        val status = statusOf(match.groupValues[2])
        if (status != DayStatus.NONE) mutableDay.status = status
        currentDate = date
        lastDate = date
        return true
    }

    private fun parseRange(line: String): Boolean {
        val match = RANGE.matchEntire(line) ?: return false
        val startDay = match.groupValues[1].toInt()
        val endDay = match.groupValues[2].toInt()
        val month = match.groupValues[3].toInt()
        val tail = match.groupValues[4]

        val start = resolveFullDate(startDay, month) ?: run {
            unrecognized += UnrecognizedLine(line, "Некорректная дата диапазона", currentDate)
            return true
        }

        val startMonth = YearMonth.from(start)
        val endMonth = if (endDay >= startDay) startMonth else startMonth.plusMonths(1)
        var end = endMonth.atDay(endDay.coerceIn(1, endMonth.lengthOfMonth()))
        if (end.isBefore(start)) end = start

        val status = statusOf(tail)
        val note = tail
            .replace("✅", " ")
            .replace("⭕", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifEmpty { null }

        var cursor = start
        while (!cursor.isAfter(end)) {
            val mutableDay = day(cursor)
            if (note != null) mutableDay.notes += note
            if (status != DayStatus.NONE) mutableDay.status = status
            cursor = cursor.plusDays(1)
        }

        currentDate = end
        lastDate = end
        return true
    }

    private fun resolveFullDate(day: Int, month: Int): LocalDate? {
        if (month !in 1..12) return null
        val previous = lastDate
        if (previous == null) return resolveFirstDate(day, month)
        val year = if (month < previous.monthValue) previous.year + 1 else previous.year
        return dateOrNull(year, month, day)
    }

    /**
     * Год первой даты без месяца: явный [startYear], если задан, иначе
     * ближайший к [today] год (важно на стыке лет: 31.12 в январе — прошлый год).
     */
    private fun resolveFirstDate(day: Int, month: Int): LocalDate? {
        val forcedYear = startYear
        if (forcedYear != null) return dateOrNull(forcedYear, month, day)

        return listOf(today.year - 1, today.year, today.year + 1)
            .mapNotNull { dateOrNull(it, month, day) }
            .minWithOrNull(
                compareBy<LocalDate> { abs(ChronoUnit.DAYS.between(today, it)) }
                    .thenBy { it.year }
            )
    }

    private fun dateOrNull(year: Int, month: Int, day: Int): LocalDate? {
        val yearMonth = YearMonth.of(year, month)
        if (day !in 1..yearMonth.lengthOfMonth()) return null
        return yearMonth.atDay(day)
    }

    // -------------------------------------------------------------- statuses

    private fun parseStatusOnly(line: String): Boolean {
        val isStatusLine = line.isNotEmpty() && line.all { it == '✅' || it == '⭕' || it.isWhitespace() }
        if (!isStatusLine) return false

        val date = currentDate
        if (date == null) {
            unrecognized += UnrecognizedLine(line, "Маркер дня без даты", null)
            return true
        }
        val status = statusOf(line)
        if (status != DayStatus.NONE) day(date).status = status
        return true
    }

    private fun statusOf(text: String): DayStatus = when {
        text.contains('✅') -> DayStatus.CLOSED
        text.contains('⭕') -> DayStatus.OPEN
        else -> DayStatus.NONE
    }

    // --------------------------------------------------------------- entries

    private fun parseEntryOrNote(line: String) {
        val entry = parseEntry(line)
        if (entry != null) {
            val date = currentDate
            if (date == null) {
                unrecognized += UnrecognizedLine(line, "Запись без даты", null)
            } else {
                day(date).entries += entry
            }
            return
        }

        val hasDigits = line.any { it.isDigit() }
        val date = currentDate
        if (!hasDigits) {
            if (date != null) {
                day(date).notes += line
            } else {
                unrecognized += UnrecognizedLine(line, "Заметка без даты", null)
            }
        } else {
            unrecognized += UnrecognizedLine(line, "Не удалось разобрать строку", date)
        }
    }

    private fun parseEntry(line: String): ParsedEntry? {
        val status = statusOf(line)
        var rest = line
            .replace("✅", " ")
            .replace("⭕", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (rest.isEmpty()) return null

        val debtAppliedRaw = BRACKETS.findAll(rest).map { it.groupValues[1] }.toList()
        rest = BRACKETS.replace(rest, " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val ab = AB.find(rest)
        val doneRaw: String
        val plannedRaw: String?
        val remainder: String
        if (ab != null) {
            val left = ab.groupValues[1]
            val right = ab.groupValues[2]
            if (left.isEmpty() && right.isEmpty()) return null
            doneRaw = left
            plannedRaw = right.takeIf { it.isNotEmpty() }
            remainder = rest.substring(ab.range.last + 1).trim()
        } else {
            val single = SINGLE.find(rest) ?: return null
            doneRaw = single.groupValues[1]
            plannedRaw = null
            remainder = rest.substring(single.range.last + 1).trim()
        }

        // После чисел допустим только алиас упражнения (буквы и пробелы).
        if (remainder.any { !it.isLetter() && !it.isWhitespace() }) return null
        val alias = remainder.normalizeAlias()

        val date = currentDate ?: return null
        val exerciseId: Long? = if (alias.isEmpty()) {
            catalog.defaultExerciseFor(date)
        } else {
            catalog.resolveAlias(alias)
        }
        if (exerciseId == null) return null

        val exercise = catalog.exercisesById[exerciseId]
        val unit = exercise?.unit ?: ExerciseUnit.REPS
        val timeFormat = exercise?.timeFormat ?: TimeFormat.MINUTES_SECONDS

        val done = if (doneRaw.isBlank()) {
            0
        } else {
            parseUnitNumber(doneRaw, unit, timeFormat) ?: return null
        }
        val planned = plannedRaw?.let { parseUnitNumber(it, unit, timeFormat) ?: return null }
        val debtApplied = debtAppliedRaw.map {
            parseUnitNumber(it, unit, timeFormat) ?: return null
        }

        if (status != DayStatus.NONE) day(date).status = status

        return ParsedEntry(
            rawLine = line,
            exerciseId = exerciseId,
            exerciseName = exercise?.name,
            exerciseUnit = exercise?.unit,
            exerciseTimeFormat = timeFormat,
            done = done,
            planned = planned,
            debtApplied = debtApplied,
            usedDefaultExercise = alias.isEmpty()
        )
    }

    /**
     * Число из заметки -> значение в БД (Long).
     * Километры хранятся десятыми долями, поэтому "2.5" -> 25.
     * Время хранится в миллисекундах: "01:30" -> 90000, "90" -> 90000 (секунды);
     * для HOURS_MINUTES "01:30" — это часы:минуты.
     * Для остальных единиц дробное число недопустимо.
     */
    private fun parseUnitNumber(
        text: String,
        unit: ExerciseUnit,
        timeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS
    ): Long? {
        if (text.isBlank()) return null
        return when (unit) {
            ExerciseUnit.KILOMETERS ->
                text.replace(',', '.').toDoubleOrNull()?.times(10)?.roundToLong()

            ExerciseUnit.TIME -> TimeFormatUtils.parseTimeTokenToMillis(text, timeFormat)

            else -> {
                if (text.contains('.') || text.contains(',')) return null
                text.toLongOrNull()
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    private fun day(date: LocalDate): MutableDay =
        days.getOrPut(date) { MutableDay(date) }

    private fun normalize(line: String): String =
        line
            .replace('\u200E', ' ')
            .replace('\u200F', ' ')
            .replace('\uFEFF', ' ')
            .replace('\u00A0', ' ')
            .replace('\u202F', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun isStopLine(line: String): Boolean =
        line.startsWith("[Thinking]")

    private fun isServiceLine(line: String): Boolean =
        line == "---" ||
            line.equals("Тренировки", ignoreCase = true) ||
            line.startsWith("Created:", ignoreCase = true) ||
            line.startsWith("Updated:", ignoreCase = true)

    private class MutableDay(val date: LocalDate) {
        var status: DayStatus = DayStatus.NONE
        var ambiguous: Boolean = false
        val notes = mutableListOf<String>()
        val entries = mutableListOf<ParsedEntry>()

        fun toParsed(): ParsedDay = ParsedDay(
            date = date,
            status = status,
            note = notes.joinToString("; ").ifBlank { null },
            ambiguousDate = ambiguous,
            entries = entries.toList()
        )
    }

    companion object {
        /** Актуальный год для новых заметок (без жёсткой привязки к 2025). */
        val DEFAULT_START_YEAR: Int get() = LocalDate.now().year

        private val FULL_DATE = Regex("""^(\d{1,2})\.(\d{1,2})(?:\.(\d{4}))?(?:\s*(✅|⭕))?$""")
        private val DAY_ONLY = Regex("""^(\d{1,2})(?:\s*(✅|⭕))?$""")
        private val RANGE = Regex("""^(\d{1,2})\s*-\s*(\d{1,2})\.(\d{1,2})(?:\s+(.*))?$""")
        private const val NUMBER =
            """\d+(?::\d{1,2}){1,2}(?:[.,]\d{1,3})?|\d+(?:[.,]\d+)?"""
        private val AB = Regex("""^($NUMBER)?\s*/\s*($NUMBER)?""")
        private val SINGLE = Regex("""^($NUMBER)""")
        private val BRACKETS = Regex("""\(($NUMBER)\)""")
    }
}
