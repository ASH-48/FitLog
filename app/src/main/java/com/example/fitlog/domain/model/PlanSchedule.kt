package com.example.fitlog.domain.model

import java.time.DayOfWeek
import java.time.LocalDate

data class PlannedExercise(
    val exerciseId: Long,
    val reps: Long
)

/** Значения поля scope в plan_rules. */
object PlanScope {
    const val DAILY = "DAILY"
    const val WEEKLY = "WEEKLY"
}

data class DayPlan(
    val dayOfWeek: DayOfWeek,
    val isRestDay: Boolean = false,
    val exercises: List<PlannedExercise> = emptyList()
)

/**
 * Расписание планов тренировок.
 *
 * - DAILY  — [daily] действует каждый день;
 * - WEEKLY — берётся день из [weekly], выходной день планов не даёт;
 * - NONE   — автоплан отключён.
 */
data class PlanSchedule(
    val mode: ScheduleMode = ScheduleMode.NONE,
    val daily: List<PlannedExercise> = emptyList(),
    val weekly: Map<DayOfWeek, DayPlan> = emptyMap()
) {
    fun planFor(date: LocalDate): List<PlannedExercise> = when (mode) {
        ScheduleMode.NONE -> emptyList()
        ScheduleMode.DAILY -> daily
        ScheduleMode.WEEKLY -> weekly[date.dayOfWeek]
            ?.takeUnless { it.isRestDay }
            ?.exercises
            .orEmpty()
    }

    fun isRestDay(date: LocalDate): Boolean =
        mode == ScheduleMode.WEEKLY && weekly[date.dayOfWeek]?.isRestDay == true
}
