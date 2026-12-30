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
        done: Int,
        planned: Int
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

    private fun badgeFor(entries: List<EntryRecord>, selectedDate: LocalDate, exerciseId: Long = 1): Int {
        val debt = CalculateDebtUseCase()(
            entries = entries.map { it.toDebtEntry() },
            until = selectedDate
        )
        val dayEntries = entries.filter {
            it.dayEpochDay == selectedDate.toEpochDay() && it.exerciseId == exerciseId
        }
        val applied = debt.appliedByDay[selectedDate.toEpochDay()]?.get(exerciseId) ?: 0
        val before = todayDebtBeforeDate(
            debtAtEndOfSelectedDate = debt.byExercise[exerciseId] ?: 0,
            appliedOnSelectedDate = applied,
            deficitOnSelectedDate = dayDeficit(dayEntries)
        )
        return todayDisplayDebt(before, applied)
    }

    @Test
    fun `no debt before today means no badge even with today's shortfall`() {
        assertEquals(0, todayDisplayDebt(debtBeforeSelectedDate = 0, todayApplied = 0))
    }

    @Test
    fun `old debt is shown as-is when nothing repaid today`() {
        assertEquals(30, todayDisplayDebt(debtBeforeSelectedDate = 30, todayApplied = 0))
    }

    @Test
    fun `today repayment reduces displayed old debt`() {
        assertEquals(20, todayDisplayDebt(debtBeforeSelectedDate = 30, todayApplied = 10))
    }

    @Test
    fun `displayed debt never goes below zero`() {
        assertEquals(0, todayDisplayDebt(debtBeforeSelectedDate = 5, todayApplied = 50))
    }

    @Test
    fun `overcompleted today without brackets reduces old debt badge`() {
        val day1 = LocalDate.of(2026, 1, 5)
        val day2 = day1.plusDays(1)
        val entries = listOf(
            record(1, day1, done = 0, planned = 50),
            record(2, day2, done = 70, planned = 40)
        )

        assertEquals(20, badgeFor(entries, day2))
    }

    @Test
    fun `full overcompletion clears old debt badge`() {
        val day1 = LocalDate.of(2026, 1, 5)
        val day2 = day1.plusDays(1)
        val entries = listOf(
            record(1, day1, done = 0, planned = 30),
            record(2, day2, done = 100, planned = 40)
        )

        assertEquals(0, badgeFor(entries, day2))
    }

    @Test
    fun `today shortfall is still excluded from badge`() {
        val day1 = LocalDate.of(2026, 1, 5)
        val day2 = day1.plusDays(1)
        val entries = listOf(
            record(1, day1, done = 0, planned = 30),
            record(2, day2, done = 0, planned = 10)
        )

        assertEquals(30, badgeFor(entries, day2))
    }
}
