package com.example.fitlog.ui.stats

import com.example.fitlog.domain.model.EntryRecord
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.ExerciseUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatsLogicTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 31)
    private val todayEpochDay = today.toEpochDay()

    private fun entry(
        dayEpochDay: Long,
        exerciseId: Long,
        done: Long?,
        planned: Long? = null
    ) = EntryRecord(
        id = 0L,
        dayEpochDay = dayEpochDay,
        exerciseId = exerciseId,
        exerciseName = null,
        exerciseUnit = null,
        rawLine = "",
        done = done,
        planned = planned,
        debtApplied = emptyList(),
        note = null,
        needsReview = false
    )

    @Test
    fun `period start computes first day for each period`() {
        // 31.12.2026 — четверг, понедельник той же недели 28.12.2026.
        assertEquals(
            LocalDate.of(2026, 12, 28).toEpochDay(),
            periodStartEpochDay(StatsPeriod.WEEK, today)
        )
        assertEquals(
            today.withDayOfMonth(1).toEpochDay(),
            periodStartEpochDay(StatsPeriod.MONTH, today)
        )
        assertEquals(
            today.withDayOfYear(1).toEpochDay(),
            periodStartEpochDay(StatsPeriod.YEAR, today)
        )
        assertNull(periodStartEpochDay(StatsPeriod.ALL, today))
    }

    @Test
    fun `week range is monday to sunday and label uses calendar week`() {
        // Пятница 01.01.2027 попадает в неделю 28.12.2026 – 03.01.2027.
        val friday = LocalDate.of(2027, 1, 1)
        val range = periodRange(StatsPeriod.WEEK, friday, friday)
        assertEquals(LocalDate.of(2026, 12, 28).toEpochDay(), range.startEpochDay)
        // Данные — только до сегодня, подпись — вся календарная неделя.
        assertEquals(friday.toEpochDay(), range.endEpochDay)
        assertEquals(LocalDate.of(2027, 1, 3).toEpochDay(), range.calendarEndEpochDay)
        assertEquals("28.12 – 03.01", range.label)
        assertEquals(false, range.canGoNext)
        assertTrue(range.showNavigation)
    }

    @Test
    fun `previous week can navigate forward`() {
        val friday = LocalDate.of(2027, 1, 1)
        val prevAnchor = shiftPeriodAnchor(StatsPeriod.WEEK, friday, -1)
        val range = periodRange(StatsPeriod.WEEK, prevAnchor, friday)
        assertEquals("21.12 – 27.12", range.label)
        assertEquals(LocalDate.of(2026, 12, 27).toEpochDay(), range.endEpochDay)
        assertTrue(range.canGoNext)
    }

    @Test
    fun `month range label and navigation`() {
        val today = LocalDate.of(2027, 1, 15)
        val current = periodRange(StatsPeriod.MONTH, today, today)
        assertEquals("Январь 2027", current.label)
        assertEquals(LocalDate.of(2027, 1, 1).toEpochDay(), current.startEpochDay)
        assertEquals(today.toEpochDay(), current.endEpochDay)
        assertEquals(false, current.canGoNext)

        val previousAnchor = shiftPeriodAnchor(StatsPeriod.MONTH, today, -1)
        val previous = periodRange(StatsPeriod.MONTH, previousAnchor, today)
        assertEquals("Декабрь 2026", previous.label)
        assertEquals(LocalDate.of(2026, 12, 1).toEpochDay(), previous.startEpochDay)
        assertEquals(LocalDate.of(2026, 12, 31).toEpochDay(), previous.endEpochDay)
        assertTrue(previous.canGoNext)

        val nextAnchor = shiftPeriodAnchor(StatsPeriod.MONTH, previousAnchor, +1)
        assertEquals(today.withDayOfMonth(1), nextAnchor)
    }

    @Test
    fun `year range label and all time hides navigation`() {
        val today = LocalDate.of(2027, 3, 10)
        val current = periodRange(StatsPeriod.YEAR, today, today)
        assertEquals("2027", current.label)
        assertEquals(LocalDate.of(2027, 1, 1).toEpochDay(), current.startEpochDay)
        assertEquals(today.toEpochDay(), current.endEpochDay)
        assertEquals(false, current.canGoNext)

        val previousAnchor = shiftPeriodAnchor(StatsPeriod.YEAR, today, -1)
        val previous = periodRange(StatsPeriod.YEAR, previousAnchor, today)
        assertEquals("2026", previous.label)
        assertEquals(LocalDate.of(2026, 1, 1).toEpochDay(), previous.startEpochDay)
        assertEquals(LocalDate.of(2026, 12, 31).toEpochDay(), previous.endEpochDay)
        assertTrue(previous.canGoNext)

        val all = periodRange(StatsPeriod.ALL, today, today)
        assertNull(all.startEpochDay)
        assertEquals(today.toEpochDay(), all.endEpochDay)
        assertEquals(false, all.showNavigation)
        assertEquals(false, all.canGoNext)
    }

    @Test
    fun `day activities count completed plans and active entries`() {
        val activities = dayActivities(
            listOf(
                entry(todayEpochDay, 1L, done = 10, planned = 10),
                entry(todayEpochDay, 2L, done = 4, planned = 5),
                entry(todayEpochDay, 3L, done = 0, planned = 5),
                entry(todayEpochDay - 1, 1L, done = 3, planned = 5)
            )
        )

        val todayActivity = activities.getValue(todayEpochDay)
        assertEquals(2, todayActivity.activeEntryCount)
        assertEquals(1, todayActivity.completedPlanCount)
        assertEquals(14L, todayActivity.totalDone)
        // 1.0 за выполненный + 0.8 за частично выполненный
        assertTrue(todayActivity.planCompletionRatioSum > 1.79)
        assertTrue(todayActivity.planCompletionRatioSum < 1.81)

        val yesterdayActivity = activities.getValue(todayEpochDay - 1)
        assertEquals(1, yesterdayActivity.activeEntryCount)
        assertEquals(0, yesterdayActivity.completedPlanCount)
    }

    @Test
    fun `best day prefers more completed plans`() {
        val worse = DayActivity(1L, 5, 1, 50, 1.2)
        val better = DayActivity(2L, 3, 2, 40, 1.8)
        assertEquals(2L, bestDay(listOf(worse, better))?.dayEpochDay)
    }

    @Test
    fun `best day returns null when no activity`() {
        assertNull(bestDay(emptyList()))
        assertNull(bestDay(listOf(DayActivity(1L, 0, 0, 0, 0.0))))
    }

    @Test
    fun `active days include only entries with positive done`() {
        val days = activeDaySet(
            listOf(
                entry(10L, 1L, done = 5),
                entry(11L, 1L, done = 0),
                entry(12L, 2L, done = 3)
            )
        )
        assertEquals(setOf(10L, 12L), days)
    }

    @Test
    fun `streak counts consecutive active days up to today`() {
        val active = setOf(todayEpochDay, todayEpochDay - 1, todayEpochDay - 2)
        assertEquals(3, currentStreakDays(active, todayEpochDay))
    }

    @Test
    fun `streak survives until yesterday when today has no activity yet`() {
        val active = setOf(todayEpochDay - 1, todayEpochDay - 2)
        assertEquals(2, currentStreakDays(active, todayEpochDay))
    }

    @Test
    fun `streak is zero when no recent activity`() {
        val active = setOf(todayEpochDay - 3)
        assertEquals(0, currentStreakDays(active, todayEpochDay))
        assertEquals(0, currentStreakDays(emptySet(), todayEpochDay))
    }

    @Test
    fun `chart values fill empty days with zeros for all exercises`() {
        val values = dayValuesForExercise(
            entries = listOf(
                entry(todayEpochDay, 1L, done = 7),
                entry(todayEpochDay - 2, 1L, done = 3)
            ),
            exerciseId = null,
            startEpochDay = todayEpochDay - 3,
            endEpochDay = todayEpochDay
        )
        assertEquals(4, values.size)
        assertEquals(0L, values[0].value)
        assertEquals(1L, values[1].value)
        assertEquals(0L, values[2].value)
        assertEquals(1L, values[3].value)
    }

    @Test
    fun `chart values sum done per exercise per day`() {
        val values = dayValuesForExercise(
            entries = listOf(
                entry(todayEpochDay, 1L, done = 7),
                entry(todayEpochDay, 1L, done = 3),
                entry(todayEpochDay, 2L, done = 100)
            ),
            exerciseId = 1L,
            startEpochDay = todayEpochDay,
            endEpochDay = todayEpochDay
        )
        assertEquals(1, values.size)
        assertEquals(10L, values[0].value)
    }

    @Test
    fun `all time chart starts from earliest entry`() {
        val values = dayValuesForExercise(
            entries = listOf(entry(100L, 1L, done = 1)),
            exerciseId = 1L,
            startEpochDay = null,
            endEpochDay = 102L
        )
        assertEquals(3, values.size)
        assertEquals(1L, values[0].value)
        assertEquals(0L, values[2].value)
    }

    @Test
    fun `exercise records report best day and total`() {
        val exercises = listOf(
            Exercise(id = 1L, name = "Отжимания", sortOrder = 0, unit = ExerciseUnit.REPS),
            Exercise(id = 2L, name = "Бег", sortOrder = 1, unit = ExerciseUnit.KILOMETERS)
        )
        val records = exerciseRecords(
            listOf(
                entry(10L, 1L, done = 20),
                entry(11L, 1L, done = 35),
                entry(11L, 1L, done = 10),
                entry(10L, 2L, done = 0)
            ),
            exercises
        )

        assertEquals(2, records.size)
        val pushUps = records[0]
        // День 11: две записи 35 + 10 = 45 за день.
        assertEquals(45L, pushUps.bestValue)
        assertEquals(11L, pushUps.bestDayEpochDay)
        assertEquals(65L, pushUps.total)
        // Нулевые записи не учитываются: рекорда нет.
        val run = records[1]
        assertEquals(0L, run.bestValue)
        assertNull(run.bestDayEpochDay)
        assertEquals(0L, run.total)
    }

    @Test
    fun `exercise records keep exercise order`() {
        val exercises = listOf(
            Exercise(id = 5L, name = "B", sortOrder = 1),
            Exercise(id = 4L, name = "A", sortOrder = 0)
        )
        val records = exerciseRecords(emptyList(), exercises)
        assertEquals(listOf(5L, 4L), records.map { it.exerciseId })
    }
}
