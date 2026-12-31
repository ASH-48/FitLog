package com.example.fitlog.domain.usecase

import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.DebtMode
import com.example.fitlog.domain.model.EntryRecord
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Минимальные данные записи, нужные для расчёта долга. */
data class DebtEntry(
    val id: Long,
    val dayEpochDay: Long,
    val exerciseId: Long?,
    val done: Long?,
    val planned: Long?,
    val debtApplied: List<Long> = emptyList(),
    val rawLine: String = ""
)

fun EntryRecord.toDebtEntry(): DebtEntry = DebtEntry(
    id = id,
    dayEpochDay = dayEpochDay,
    exerciseId = exerciseId,
    done = done,
    planned = planned,
    debtApplied = debtApplied,
    rawLine = rawLine
)

enum class DebtEventKind { DEFICIT, REPAYMENT }

/** Одно событие истории долга: начисление дефицита или его погашение. */
data class DebtEvent(
    val dayEpochDay: Long,
    val entryId: Long,
    val kind: DebtEventKind,
    val amount: Long,
    val debtAfter: Long,
    val rawLine: String,
    val closedDayEpochDays: List<Long> = emptyList()
)

data class DebtResult(
    val byExercise: Map<Long, Long> = emptyMap(),
    /** Авто-статусы только для дней, где был невыполненный план. */
    val autoDayStatuses: Map<Long, DayStatus> = emptyMap(),
    val history: Map<Long, List<DebtEvent>> = emptyMap(),
    /** Фактически погашено за день: dayEpochDay -> exerciseId -> сумма. */
    val appliedByDay: Map<Long, Map<Long, Long>> = emptyMap()
) {
    val total: Long get() = byExercise.values.sum()
}

/**
 * Считает долг отдельно по каждому упражнению в хронологическом порядке (FIFO).
 *
 * Если на день был план (planned > 0):
 *  - done == null                     -> долг не меняется;
 *  - done < planned                   -> в очередь дефицитов дня добавляется (planned - done);
 *  - done > planned                   -> excess = done - planned, погашение долга.
 *
 * Если плана не было (planned == null или planned <= 0), но есть прогресс
 * (done != null && done > 0):
 *  - вся выполненная работа считается свободным излишком: excess = done;
 *  - он гасит текущий накопленный долг по FIFO.
 *
 * Для любого излишка:
 *  requested = sum(debtApplied) при явных скобках, иначе весь excess,
 *  applied = min(requested, excess, текущий долг).
 *  applied списывается из САМЫХ СТАРЫХ дефицитов очереди.
 *  Остаток excess безвозвратно сгорает (в запас на будущее не уходит).
 *
 * После прогона истории по каждому дню с дефицитом:
 *  - все дефициты дня погашены -> CLOSED (✅);
 *  - остался хотя бы один непогашенный -> OPEN (⭕).
 *
 * В режиме [DebtMode.WEEKLY] каждая календарная неделя (Пн–Вс) считается
 * отдельным сегментом с нуля: долги прошлых недель сгорают в понедельник,
 * а [byExercise] содержит долг недели, в которую попадает [until].
 */
class CalculateDebtUseCase {

    operator fun invoke(
        entries: List<DebtEntry>,
        mode: DebtMode = DebtMode.ALL_TIME,
        until: LocalDate? = null
    ): DebtResult {
        val sorted = entries
            .filter { entry ->
                entry.exerciseId != null &&
                    !(
                        (entry.done == null || entry.done <= 0L) &&
                            (entry.planned == null || entry.planned <= 0L)
                        )
            }
            .sortedWith(compareBy({ it.dayEpochDay }, { it.id }))

        val limit = until?.toEpochDay() ?: Long.MAX_VALUE
        val limited = sorted.filter { it.dayEpochDay <= limit }

        return when (mode) {
            DebtMode.ALL_TIME -> runSegment(limited)
            DebtMode.WEEKLY -> runWeekly(limited, until ?: LocalDate.now())
        }
    }

    private fun runWeekly(entries: List<DebtEntry>, until: LocalDate): DebtResult {
        val currentWeekStart = weekStart(until)
        val groups = entries.groupBy { weekStart(LocalDate.ofEpochDay(it.dayEpochDay)) }

        val statuses = mutableMapOf<Long, DayStatus>()
        val history = mutableMapOf<Long, MutableList<DebtEvent>>()
        val appliedByDay = mutableMapOf<Long, MutableMap<Long, Long>>()
        var currentWeekDebts: Map<Long, Long> = emptyMap()

        groups.toSortedMap().forEach { (weekStart, weekEntries) ->
            val segment = runSegment(weekEntries)
            statuses.putAll(segment.autoDayStatuses)
            segment.history.forEach { (exerciseId, events) ->
                history.getOrPut(exerciseId) { mutableListOf() } += events
            }
            segment.appliedByDay.forEach { (day, applied) ->
                val target = appliedByDay.getOrPut(day) { mutableMapOf() }
                applied.forEach { (exerciseId, amount) ->
                    target[exerciseId] = (target[exerciseId] ?: 0L) + amount
                }
            }
            if (weekStart == currentWeekStart) {
                currentWeekDebts = segment.byExercise
            }
        }

        return DebtResult(
            byExercise = currentWeekDebts,
            autoDayStatuses = statuses,
            history = history.mapValues { (_, events) -> events.toList() },
            appliedByDay = appliedByDay.mapValues { (_, applied) -> applied.toMap() }
        )
    }

    private fun runSegment(entries: List<DebtEntry>): DebtResult {
        val queues = mutableMapOf<Long, ArrayDeque<DeficitNode>>()
        val allDeficits = mutableMapOf<Long, MutableList<DeficitNode>>()
        val history = mutableMapOf<Long, MutableList<DebtEvent>>()
        val appliedByDay = mutableMapOf<Long, MutableMap<Long, Long>>()
        val runningDebt = mutableMapOf<Long, Long>()

        fun repay(
            entry: DebtEntry,
            exerciseId: Long,
            queue: ArrayDeque<DeficitNode>,
            currentDebt: Long,
            excess: Long
        ): Long {
            // Явные скобки из блокнота ограничивают погашение,
            // обычный ввод в приложении (скобок нет) гасит долг автоматически.
            val requested = if (entry.debtApplied.isNotEmpty()) {
                entry.debtApplied.sum()
            } else {
                excess
            }
            var toApply = minOf(requested, excess, currentDebt)
            val appliedTotal = toApply
            val closedDays = mutableListOf<Long>()

            while (toApply > 0L && queue.isNotEmpty()) {
                val oldest = queue.first()
                val applied = minOf(toApply, oldest.outstanding)
                oldest.repaid += applied
                toApply -= applied
                if (oldest.isClosed) {
                    closedDays += oldest.dayEpochDay
                    queue.removeFirst()
                }
            }

            if (appliedTotal <= 0L) return currentDebt
            val debtAfter = currentDebt - appliedTotal
            val dayApplied = appliedByDay.getOrPut(entry.dayEpochDay) { mutableMapOf() }
            dayApplied[exerciseId] = (dayApplied[exerciseId] ?: 0L) + appliedTotal
            history.getOrPut(exerciseId) { mutableListOf() } += DebtEvent(
                dayEpochDay = entry.dayEpochDay,
                entryId = entry.id,
                kind = DebtEventKind.REPAYMENT,
                amount = appliedTotal,
                debtAfter = debtAfter,
                rawLine = entry.rawLine,
                closedDayEpochDays = closedDays.distinct()
            )
            return debtAfter
        }

        for (entry in entries) {
            val exerciseId = entry.exerciseId ?: continue
            val done = entry.done
            val planned = entry.planned
            val queue = queues.getOrPut(exerciseId) { ArrayDeque() }
            var debt = runningDebt.getOrDefault(exerciseId, 0L)

            if (planned != null && planned > 0L) {
                // Без явного «сделано» запись с планом долг не меняет.
                if (done != null) {
                    when {
                        done < planned -> {
                            val node = DeficitNode(
                                entryId = entry.id,
                                dayEpochDay = entry.dayEpochDay,
                                amount = planned - done
                            )
                            queue.addLast(node)
                            allDeficits.getOrPut(exerciseId) { mutableListOf() } += node
                            debt += node.amount
                            history.getOrPut(exerciseId) { mutableListOf() } += DebtEvent(
                                dayEpochDay = entry.dayEpochDay,
                                entryId = entry.id,
                                kind = DebtEventKind.DEFICIT,
                                amount = node.amount,
                                debtAfter = debt,
                                rawLine = entry.rawLine
                            )
                        }

                        done > planned -> {
                            debt = repay(
                                entry = entry,
                                exerciseId = exerciseId,
                                queue = queue,
                                currentDebt = debt,
                                excess = done - planned
                            )
                        }
                    }
                }
            } else if (done != null && done > 0L) {
                // День без плана: вся выполненная работа — свободный излишек.
                debt = repay(
                    entry = entry,
                    exerciseId = exerciseId,
                    queue = queue,
                    currentDebt = debt,
                    excess = done
                )
            }

            runningDebt[exerciseId] = debt
        }

        val byExercise = queues.mapValues { (_, queue) ->
            queue.sumOf { it.outstanding }
        }

        val dayHasOutstanding = mutableMapOf<Long, Boolean>()
        allDeficits.values.flatten().forEach { node ->
            dayHasOutstanding[node.dayEpochDay] =
                dayHasOutstanding.getOrDefault(node.dayEpochDay, false) || !node.isClosed
        }
        val autoStatuses = dayHasOutstanding.mapValues { (_, hasOutstanding) ->
            if (hasOutstanding) DayStatus.OPEN else DayStatus.CLOSED
        }

        return DebtResult(
            byExercise = byExercise,
            autoDayStatuses = autoStatuses,
            history = history.mapValues { (_, events) -> events.toList() },
            appliedByDay = appliedByDay.mapValues { (_, applied) -> applied.toMap() }
        )
    }

    /** Локальный понедельник недели, к которой относится дата (в т.ч. на стыке лет). */
    private fun weekStart(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    private class DeficitNode(
        val entryId: Long,
        val dayEpochDay: Long,
        val amount: Long,
        var repaid: Long = 0L
    ) {
        val outstanding: Long get() = amount - repaid
        val isClosed: Boolean get() = repaid >= amount
    }
}
