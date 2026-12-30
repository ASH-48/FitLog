package com.example.fitlog.ui.today

import com.example.fitlog.domain.model.EntryRecord
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.usecase.CalculateDebtUseCase
import com.example.fitlog.domain.usecase.toDebtEntry
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TodayDisplayDebtTest {

    private fun record(
        id: Long,
        day: LocalDate,
        done: Long,
        planned: Long
    ) = EntryRecord(
        id = id,
        dayEpochDay = day.toEpochDay(),
        exerciseId = 1,
        exerciseName = "Отжимания",
        exerciseUnit = ExerciseUnit.REPS,
        rawLine = "$done/$planned",
        done = done,
        planned = planned,
        debtApplied = emptyList(),
        note = null,
        needsReview = false
    )

    private fun badgeFor(entries: List<EntryRecord>, selectedDate: LocalDate, exerciseId: Long = 1): Long {
        val debt = CalculateDebtUseCase()(
            entries = entries.map { it.toDebtEntry() },
            until = selectedDate
        )
        val dayEntries = entries.filter {
            it.dayEpochDay == selectedDate.toEpochDay() && it.exerciseId == exerciseId
        }
        val applied = debt.appliedByDay[selectedDate.toEpochDay()]?.get(exerciseId) ?: 0L
        val before = todayDebtBeforeDate(
            debtAtEndOfSelectedDate = debt.byExercise[exerciseId] ?: 0L,
            appliedOnSelectedDate = applied,
            deficitOnSelectedDate = dayDeficit(dayEntries)
        )
        return todayDisplayDebt(before, applied)
    }

    @Test
    fun `no debt before today means no badge even with today's shortfall`() {
        assertEquals(0L, todayDisplayDebt(debtBeforeSelectedDate = 0L, todayApplied = 0L))
    }

    @Test
    fun `old debt is shown as-is when nothing repaid today`() {
        assertEquals(30L, todayDisplayDebt(debtBeforeSelectedDate = 30L, todayApplied = 0L))
    }

    @Test
    fun `today repayment reduces displayed old debt`() {
        assertEquals(20L, todayDisplayDebt(debtBeforeSelectedDate = 30L, todayApplied = 10L))
    }

    @Test
    fun `displayed debt never goes below zero`() {
        assertEquals(0L, todayDisplayDebt(debtBeforeSelectedDate = 5L, todayApplied = 50L))
    }

    @Test
    fun `overcompleted today without brackets reduces old debt badge`() {
        val day1 = LocalDate.of(2026, 1, 5)
        val day2 = day1.plusDays(1)
        val entries = listOf(
            record(1, day1, done = 0, planned = 50),
            record(2, day2, done = 70, planned = 40)
        )

        assertEquals(20L, badgeFor(entries, day2))
    }

    @Test
    fun `full overcompletion clears old debt badge`() {
        val day1 = LocalDate.of(2026, 1, 5)
        val day2 = day1.plusDays(1)
        val entries = listOf(
            record(1, day1, done = 0, planned = 30),
            record(2, day2, done = 100, planned = 40)
        )

        assertEquals(0L, badgeFor(entries, day2))
    }

    @Test
    fun `today shortfall is still excluded from badge`() {
        val day1 = LocalDate.of(2026, 1, 5)
        val day2 = day1.plusDays(1)
        val entries = listOf(
            record(1, day1, done = 0, planned = 30),
            record(2, day2, done = 0, planned = 10)
        )

        assertEquals(30L, badgeFor(entries, day2))
    }
}
