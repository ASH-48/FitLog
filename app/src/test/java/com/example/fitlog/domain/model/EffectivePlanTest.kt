package com.example.fitlog.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class EffectivePlanTest {

    private val pushups = PlannedExercise(5, 20)
    private val squats = PlannedExercise(2, 30)

    @Test
    fun `penalty is added to target exercise already in schedule`() {
        val result = effectiveDayPlan(
            dayPlan = listOf(pushups, squats),
            tiktokPenalty = 15,
            tiktokTargetExerciseId = 5
        )

        assertEquals(listOf(PlannedExercise(5, 35), squats), result)
    }

    @Test
    fun `penalty adds target exercise when it is not scheduled`() {
        val result = effectiveDayPlan(
            dayPlan = listOf(squats),
            tiktokPenalty = 45,
            tiktokTargetExerciseId = 5
        )

        assertEquals(listOf(squats, PlannedExercise(5, 45)), result)
    }

    @Test
    fun `penalty adds target exercise on empty or rest day plan`() {
        val result = effectiveDayPlan(
            dayPlan = emptyList(),
            tiktokPenalty = 45,
            tiktokTargetExerciseId = 5
        )

        assertEquals(listOf(PlannedExercise(5, 45)), result)
    }

    @Test
    fun `zero penalty leaves schedule unchanged and drops non-positive items`() {
        val result = effectiveDayPlan(
            dayPlan = listOf(pushups, PlannedExercise(2, 0)),
            tiktokPenalty = 0,
            tiktokTargetExerciseId = 5
        )

        assertEquals(listOf(pushups), result)
    }

    @Test
    fun `null target with penalty leaves schedule unchanged`() {
        val result = effectiveDayPlan(
            dayPlan = listOf(pushups),
            tiktokPenalty = 20,
            tiktokTargetExerciseId = null
        )

        assertEquals(listOf(pushups), result)
    }
}
