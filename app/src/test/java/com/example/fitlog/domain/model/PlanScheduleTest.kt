package com.example.fitlog.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class PlanScheduleTest {

    private val biceps = PlannedExercise(1, 60)
    private val abs = PlannedExercise(4, 30)
    private val monday = LocalDate.of(2026, 1, 5)

    @Test
    fun `none has no plan`() {
        val schedule = PlanSchedule(mode = ScheduleMode.NONE, daily = listOf(biceps))
        assertTrue(schedule.planFor(monday).isEmpty())
    }

    @Test
    fun `daily plan applies every day`() {
        val schedule = PlanSchedule(mode = ScheduleMode.DAILY, daily = listOf(biceps, abs))
        assertEquals(listOf(biceps, abs), schedule.planFor(monday))
        assertEquals(listOf(biceps, abs), schedule.planFor(monday.plusDays(3)))
    }

    @Test
    fun `weekly plan applies only to its day`() {
        val schedule = PlanSchedule(
            mode = ScheduleMode.WEEKLY,
            weekly = mapOf(
                DayOfWeek.MONDAY to DayPlan(DayOfWeek.MONDAY, exercises = listOf(biceps)),
                DayOfWeek.FRIDAY to DayPlan(DayOfWeek.FRIDAY, exercises = listOf(abs))
            )
        )

        assertEquals(listOf(biceps), schedule.planFor(monday))
        assertEquals(listOf(abs), schedule.planFor(monday.plusDays(4)))
        assertTrue(schedule.planFor(monday.plusDays(1)).isEmpty())
    }

    @Test
    fun `rest day has no plan`() {
        val schedule = PlanSchedule(
            mode = ScheduleMode.WEEKLY,
            weekly = mapOf(
                DayOfWeek.MONDAY to DayPlan(
                    DayOfWeek.MONDAY,
                    isRestDay = true,
                    exercises = listOf(biceps)
                )
            )
        )

        assertTrue(schedule.planFor(monday).isEmpty())
        assertTrue(schedule.isRestDay(monday))
    }
}
