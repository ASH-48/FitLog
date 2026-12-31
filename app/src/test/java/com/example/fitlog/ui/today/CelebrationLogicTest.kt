package com.example.fitlog.ui.today

import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.ui.common.ConfettiKind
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

        val decision = decideCelebration(
            previous = null,
            current = current,
            smallFiredToday = false,
            bigFiredToday = false
        )

        assertNull(decision.event)
        assertFalse(decision.smallFiredToday)
        assertFalse(decision.bigFiredToday)
    }

    @Test
    fun `first exercise completion fires small salute once per day`() {
        val previous = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = emptySet())
        val current = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = setOf(1L))

        val first = decideCelebration(previous, current, false, false)
        assertEquals(ConfettiKind.SMALL, first.event)
        assertTrue(first.smallFiredToday)
        assertFalse(first.bigFiredToday)

        val repeated = decideCelebration(current, current, true, false)
        assertNull(repeated.event)
    }

    @Test
    fun `completing all planned exercises fires big fireworks with priority`() {
        val previous = CelebrationSnapshot(plannedIds = setOf(1L), completedIds = emptySet())
        val current = CelebrationSnapshot(plannedIds = setOf(1L), completedIds = setOf(1L))

        val decision = decideCelebration(previous, current, false, false)

        assertEquals(ConfettiKind.BIG, decision.event)
        assertTrue(decision.smallFiredToday)
        assertTrue(decision.bigFiredToday)
    }

    @Test
    fun `big fireworks still fires after small salute when finishing remaining plan`() {
        val start = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = emptySet())
        val oneDone = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = setOf(1L))
        val allDone = CelebrationSnapshot(plannedIds = setOf(1L, 2L), completedIds = setOf(1L, 2L))

        val small = decideCelebration(start, oneDone, false, false)
        assertEquals(ConfettiKind.SMALL, small.event)

        val big = decideCelebration(oneDone, allDone, small.smallFiredToday, small.bigFiredToday)
        assertEquals(ConfettiKind.BIG, big.event)
        assertTrue(big.bigFiredToday)
    }

    @Test
    fun `big fireworks is not repeated on the same day`() {
        val previous = CelebrationSnapshot(plannedIds = setOf(1L), completedIds = emptySet())
        val current = CelebrationSnapshot(plannedIds = setOf(1L), completedIds = setOf(1L))

        val decision = decideCelebration(previous, current, true, true)

        assertNull(decision.event)
    }

    @Test
    fun `unchecking and completing again does not fire congrats twice`() {
        val done = CelebrationSnapshot(plannedIds = setOf(1L), completedIds = setOf(1L))
        val undone = CelebrationSnapshot(plannedIds = setOf(1L), completedIds = emptySet())

        val afterUndo = decideCelebration(done, undone, true, true)
        assertNull(afterUndo.event)
        val afterRedo = decideCelebration(undone, done, true, true)
        assertNull(afterRedo.event)
    }

    @Test
    fun `plan added and completed together fires big if all planned done`() {
        val previous = CelebrationSnapshot(plannedIds = emptySet(), completedIds = emptySet())
        val current = CelebrationSnapshot(plannedIds = setOf(7L), completedIds = setOf(7L))

        val decision = decideCelebration(previous, current, false, false)

        assertEquals(ConfettiKind.BIG, decision.event)
    }
}
