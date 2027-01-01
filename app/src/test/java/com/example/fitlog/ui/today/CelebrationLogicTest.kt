package com.example.fitlog.ui.today

import com.example.fitlog.domain.model.CelebrationMode
import com.example.fitlog.domain.model.Exercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CelebrationLogicTest {

    private fun item(id: Long, done: Long = 0L, planned: Long? = null) = TodayExerciseUi(
        exercise = Exercise(id = id, name = "Упр $id"),
        done = done,
        planned = planned,
        planSource = if (planned != null) PlanSource.SCHEDULE else PlanSource.NONE,
        debt = 0L,
        tiktokMinutes = 0L,
        tiktokPenalty = 0,
        tiktokHasAccess = false,
        isTiktokTarget = false
    )

    @Test
    fun `snapshot ignores exercises without positive plan`() {
        val snapshot = celebrationSnapshot(
            listOf(
                item(1, done = 10, planned = 10),
                item(2, done = 5, planned = 0),
                item(3, done = 5, planned = null),
                item(4, done = 2, planned = 5)
            )
        )

        assertEquals(setOf(1L, 4L), snapshot.plannedIds)
        assertEquals(setOf(1L), snapshot.completedIds)
        assertFalse(snapshot.allPlannedCompleted)
    }

    @Test
    fun `snapshot marks all planned completed only when every planned exercise done`() {
        val partial = celebrationSnapshot(listOf(item(1, 5, 5), item(2, 4, 5)))
        val full = celebrationSnapshot(listOf(item(1, 5, 5), item(2, 5, 5)))
        val empty = celebrationSnapshot(listOf(item(1, 5, null)))

        assertFalse(partial.allPlannedCompleted)
        assertTrue(full.allPlannedCompleted)
        assertFalse(empty.allPlannedCompleted)
    }

    @Test
    fun `baseline snapshot never fires celebration`() {
        val current = CelebrationSnapshot(plannedIds = setOf(1L), completedIds = setOf(1L))

        assertNull(decideCelebration(previous = null, current, CelebrationMode.FIREWORKS))
    }

    @Test
    fun `none mode never fires celebration`() {
        val previous = CelebrationSnapshot(plannedIds = setOf(1L), completedIds = emptySet())
        val current = CelebrationSnapshot(plannedIds = setOf(1L), completedIds = setOf(1L))

        assertNull(decideCelebration(previous, current, CelebrationMode.NONE))
    }

    @Test
    fun `exercise completion fires confetti for full plan mode`() {
        val previous = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = emptySet())
        val current = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = setOf(1L))

        val effect = decideCelebration(previous, current, CelebrationMode.FIREWORKS)

        assertEquals(2_200L, effect?.confettiMillis)
        assertEquals(confettiParticleCount(CelebrationMode.FIREWORKS, CelebrationReason.EXERCISE), effect?.confettiParticles)
        assertNull(effect?.fireworksMillis)
    }

    @Test
    fun `full plan completion in fireworks mode fires confetti and fireworks`() {
        val previous = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = setOf(1L))
        val current = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = setOf(1L, 2L))

        val effect = decideCelebration(previous, current, CelebrationMode.FIREWORKS)

        assertEquals(4_000L, effect?.confettiMillis)
        assertEquals(
            confettiParticleCount(CelebrationMode.FIREWORKS, CelebrationReason.FULL_PLAN),
            effect?.confettiParticles
        )
        assertEquals(4_000L, effect?.fireworksMillis)
    }

    @Test
    fun `full plan completion in rich mode fires confetti without fireworks`() {
        val previous = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = setOf(1L))
        val current = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = setOf(1L, 2L))

        val effect = decideCelebration(previous, current, CelebrationMode.RICH)

        assertEquals(3_500L, effect?.confettiMillis)
        assertEquals(150, effect?.confettiParticles)
        assertNull(effect?.fireworksMillis)
    }

    @Test
    fun `subtle mode uses lighter confetti`() {
        val previous = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = emptySet())
        val current = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = setOf(1L))

        val effect = decideCelebration(previous, current, CelebrationMode.SUBTLE)

        assertEquals(1_300L, effect?.confettiMillis)
        assertEquals(36, effect?.confettiParticles)
        assertNull(effect?.fireworksMillis)
    }

    @Test
    fun `unchanged completed state does not fire again`() {
        val state = CelebrationSnapshot(plannedIds = setOf(1L), completedIds = setOf(1L))

        assertNull(decideCelebration(state, state, CelebrationMode.FIREWORKS))
    }

    @Test
    fun `decreasing below plan fires nothing`() {
        val done = CelebrationSnapshot(plannedIds = setOf(1L), completedIds = setOf(1L))
        val undone = CelebrationSnapshot(plannedIds = setOf(1L), completedIds = emptySet())

        assertNull(decideCelebration(done, undone, CelebrationMode.FIREWORKS))
    }

    @Test
    fun `decreasing and completing again fires effect again`() {
        // Один из нескольких плановых упражнений: сброшен и снова добит до плана.
        val partial = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = setOf(1L))
        val undone = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = emptySet())

        assertNull(decideCelebration(partial, undone, CelebrationMode.FIREWORKS))
        val effect = decideCelebration(undone, partial, CelebrationMode.FIREWORKS)
        assertEquals(2_200L, effect?.confettiMillis)
    }

    @Test
    fun `big fireworks fires again after undoing and redoing the whole plan`() {
        val start = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = emptySet())
        val allDone = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = setOf(1L, 2L))
        val partlyUndone = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = setOf(1L))

        assertEquals(4_000L, decideCelebration(start, allDone, CelebrationMode.FIREWORKS)?.fireworksMillis)
        assertNull(decideCelebration(allDone, partlyUndone, CelebrationMode.FIREWORKS))
        assertEquals(4_000L, decideCelebration(partlyUndone, allDone, CelebrationMode.FIREWORKS)?.fireworksMillis)
    }

    @Test
    fun `plan added and completed together fires full plan effect`() {
        val previous = CelebrationSnapshot(plannedIds = emptySet(), completedIds = emptySet())
        val current = CelebrationSnapshot(plannedIds = setOf(7L), completedIds = setOf(7L))

        val effect = decideCelebration(previous, current, CelebrationMode.FIREWORKS)

        assertEquals(4_000L, effect?.fireworksMillis)
    }

    @Test
    fun `particle counts grow with mode intensity`() {
        assertTrue(
            confettiParticleCount(CelebrationMode.SUBTLE, CelebrationReason.EXERCISE) <
                confettiParticleCount(CelebrationMode.RICH, CelebrationReason.EXERCISE)
        )
        assertTrue(
            confettiParticleCount(CelebrationMode.RICH, CelebrationReason.EXERCISE) <=
                confettiParticleCount(CelebrationMode.RICH, CelebrationReason.FULL_PLAN)
        )
        assertEquals(0, confettiParticleCount(CelebrationMode.NONE, CelebrationReason.FULL_PLAN))
    }
}
