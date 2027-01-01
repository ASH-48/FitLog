package com.example.fitlog.ui.stats

import com.example.fitlog.domain.model.EntryRecord
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.ui.common.ShortDayDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Период для подвкладки «Статистика». */
enum class StatsPeriod(val label: String) {
    WEEK("Неделя"),
    MONTH("Месяц"),
    YEAR("Год"),
    ALL("Всё время")
}

private val RussianMonths = listOf(
    "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
    "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
)

/**
 * Выбранный календарный период статистики.
 *
 * [startEpochDay] — первый день периода включительно (null для «Всё время»),
 * [endEpochDay] — последний день с данными (не позже сегодняшнего дня),
 * [calendarEndEpochDay] — полный конец календарного периода (для подписи и
 * блокировки перехода в будущее).
 */
data class StatsPeriodRange(
    val period: StatsPeriod,
    val startEpochDay: Long?,
    val endEpochDay: Long,
    val calendarEndEpochDay: Long,
    val label: String,
    val canGoNext: Boolean,
    val showNavigation: Boolean
)

/** Первый день календарного периода, содержащего [today]; null — всё время. */
internal fun periodStartEpochDay(period: StatsPeriod, today: LocalDate): Long? =
    when (period) {
        StatsPeriod.WEEK -> today
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .toEpochDay()
        StatsPeriod.MONTH -> today.withDayOfMonth(1).toEpochDay()
        StatsPeriod.YEAR -> today.withDayOfYear(1).toEpochDay()
        StatsPeriod.ALL -> null
    }

/**
 * Диапазон и подпись периода для [anchor] (любой день выбранного периода).
 * Будущие дни текущего периода в данные не включаются — [endEpochDay]
 * ограничен [today], но подпись показывает полный календарный период.
 */
internal fun periodRange(
    period: StatsPeriod,
    anchor: LocalDate,
    today: LocalDate
): StatsPeriodRange {
    val weekStart = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val monthStart = anchor.withDayOfMonth(1)
    val yearStart = anchor.withDayOfYear(1)

    val startDate: LocalDate? = when (period) {
        StatsPeriod.WEEK -> weekStart
        StatsPeriod.MONTH -> monthStart
        StatsPeriod.YEAR -> yearStart
        StatsPeriod.ALL -> null
    }
    val calendarEndDate: LocalDate = when (period) {
        StatsPeriod.WEEK -> weekStart.plusDays(6)
        StatsPeriod.MONTH -> monthStart.plusMonths(1).minusDays(1)
        StatsPeriod.YEAR -> yearStart.plusYears(1).minusDays(1)
        StatsPeriod.ALL -> today
    }
    val visibleEndDate = if (calendarEndDate.isAfter(today)) today else calendarEndDate
    val label = when (period) {
        StatsPeriod.WEEK -> weekStart.format(ShortDayDateFormat) +
            " – " + calendarEndDate.format(ShortDayDateFormat)
        StatsPeriod.MONTH -> "${RussianMonths[monthStart.monthValue - 1]} ${monthStart.year}"
        StatsPeriod.YEAR -> yearStart.year.toString()
        StatsPeriod.ALL -> period.label
    }
    return StatsPeriodRange(
        period = period,
        startEpochDay = startDate?.toEpochDay(),
        endEpochDay = visibleEndDate.toEpochDay(),
        calendarEndEpochDay = calendarEndDate.toEpochDay(),
        label = label,
        canGoNext = period != StatsPeriod.ALL && calendarEndDate.isBefore(today),
        showNavigation = period != StatsPeriod.ALL
    )
}

/** Сдвиг якоря периода на шаг вперёд/назад (неделя/месяц/год). */
internal fun shiftPeriodAnchor(
    period: StatsPeriod,
    anchor: LocalDate,
    direction: Int
): LocalDate = when (period) {
    StatsPeriod.WEEK -> anchor.plusWeeks(direction.toLong())
    StatsPeriod.MONTH -> anchor.withDayOfMonth(1).plusMonths(direction.toLong())
    StatsPeriod.YEAR -> anchor.withDayOfYear(1).plusYears(direction.toLong())
    StatsPeriod.ALL -> anchor
}

/** Сводка активности одного дня. */
data class DayActivity(
    val dayEpochDay: Long,
    /** Записи с done > 0. */
    val activeEntryCount: Int,
    /** Упражнения, чей дневной план (по записям) выполнен. */
    val completedPlanCount: Int,
    /** Суммарное «сделано» по всем записям дня. */
    val totalDone: Long,
    /** Сумма долей выполнения плана (max 1.0 на упражнение). */
    val planCompletionRatioSum: Double
) {
    val planCompletionRatio: Double
        get() = if (completedPlanCount + activeEntryCount == 0) 0.0 else planCompletionRatioSum
}

/** Значение графика за один день. */
data class DayValue(
    val dayEpochDay: Long,
    val value: Long
)

/** Личный рекорд упражнения за период. */
data class ExerciseRecord(
    val exerciseId: Long,
    /** Лучшее значение за один день; 0 — данных нет. */
    val bestValue: Long,
    /** День рекорда; null — данных нет. */
    val bestDayEpochDay: Long?,
    /** Суммарный объём за период. */
    val total: Long
)

private data class DayExerciseTotals(
    val done: Long,
    val planned: Long?
)

/** Сводная активность по дням: только записи с упражнением и done/planned. */
internal fun dayActivities(entries: List<EntryRecord>): Map<Long, DayActivity> {
    return entries
        .groupBy { it.dayEpochDay }
        .mapValues { (_, dayEntries) ->
            val byExercise = dayEntries
                .filter { it.exerciseId != null }
                .groupBy { it.exerciseId!! }
                .mapValues { (_, exerciseEntries) ->
                    DayExerciseTotals(
                        done = exerciseEntries.sumOf { it.done ?: 0L },
                        planned = exerciseEntries.mapNotNull { it.planned }
                            .takeIf { it.isNotEmpty() }
                            ?.sum()
                    )
                }
            var completed = 0
            var ratioSum = 0.0
            byExercise.values.forEach { totals ->
                val planned = totals.planned
                if (planned != null && planned > 0L) {
                    val ratio = (totals.done.toDouble() / planned.toDouble()).coerceAtMost(1.0)
                    ratioSum += ratio
                    if (totals.done >= planned) completed += 1
                }
            }
            DayActivity(
                dayEpochDay = 0L, // заполняется ниже
                activeEntryCount = dayEntries.count { (it.done ?: 0L) > 0L },
                completedPlanCount = completed,
                totalDone = dayEntries.sumOf { it.done ?: 0L },
                planCompletionRatioSum = ratioSum
            )
        }
        .mapKeys { (day, _) -> day }
        .mapValues { (day, activity) -> activity.copy(dayEpochDay = day) }
}

/**
 * Самый спортивный день: максимум выполненных планов, затем доля выполнения
 * плана, затем число активных записей, затем суммарный объём.
 */
internal fun bestDay(activities: Collection<DayActivity>): DayActivity? =
    activities
        .filter { it.activeEntryCount > 0 || it.completedPlanCount > 0 }
        .maxWithOrNull(
            compareBy(
                { it.completedPlanCount },
                { it.planCompletionRatioSum },
                { it.activeEntryCount },
                { it.totalDone }
            )
        )

/** Дни с хотя бы одной записью done > 0. */
internal fun activeDaySet(entries: List<EntryRecord>): Set<Long> =
    entries.filter { (it.done ?: 0L) > 0L }.map { it.dayEpochDay }.toSet()

/**
 * Текущая серия дней подряд с тренировками. Если сегодня активности ещё нет,
 * серия считается со вчерашнего дня (в середине дня серия не обнуляется).
 */
internal fun currentStreakDays(activeDays: Set<Long>, todayEpochDay: Long): Int {
    var cursor = todayEpochDay
    if (cursor !in activeDays) {
        cursor -= 1
        if (cursor !in activeDays) return 0
    }
    var streak = 0
    while (cursor in activeDays) {
        streak += 1
        cursor -= 1
    }
    return streak
}

/**
 * Значения по дням для графика. exerciseId == null — «активность по дням»:
 * количество записей с done > 0. Дни без данных заполняются нулями,
 * чтобы ось X была непрерывной.
 */
internal fun dayValuesForExercise(
    entries: List<EntryRecord>,
    exerciseId: Long?,
    startEpochDay: Long?,
    endEpochDay: Long
): List<DayValue> {
    if (startEpochDay != null && startEpochDay > endEpochDay) return emptyList()
    val firstDay = startEpochDay
        ?: entries.filter { it.dayEpochDay <= endEpochDay }.minOfOrNull { it.dayEpochDay }
        ?: endEpochDay
    if (firstDay > endEpochDay) return emptyList()
    val grouped = entries
        .filter { it.dayEpochDay in firstDay..endEpochDay }
        .groupBy { it.dayEpochDay }
    return (firstDay..endEpochDay).map { day ->
        val dayEntries = grouped[day].orEmpty()
        val value = if (exerciseId == null) {
            dayEntries.count { (it.done ?: 0L) > 0L }.toLong()
        } else {
            dayEntries
                .filter { it.exerciseId == exerciseId }
                .sumOf { it.done ?: 0L }
        }
        DayValue(dayEpochDay = day, value = value)
    }
}

/** Личные рекорды по активным упражнениям за период (порядок упражнений сохраняется). */
internal fun exerciseRecords(
    entries: List<EntryRecord>,
    exercises: List<Exercise>
): List<ExerciseRecord> {
    val relevant = entries.filter { (it.done ?: 0L) > 0L && it.exerciseId != null }
    return exercises.map { exercise ->
        val dayTotals = relevant
            .filter { it.exerciseId == exercise.id }
            .groupBy { it.dayEpochDay }
            .mapValues { (_, dayEntries) -> dayEntries.sumOf { it.done ?: 0L } }
        val best = dayTotals.maxByOrNull { it.value }
        ExerciseRecord(
            exerciseId = exercise.id,
            bestValue = best?.value ?: 0L,
            bestDayEpochDay = best?.key,
            total = dayTotals.values.sum()
        )
    }
}
