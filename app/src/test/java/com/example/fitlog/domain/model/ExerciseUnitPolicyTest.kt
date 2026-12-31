package com.example.fitlog.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseUnitPolicyTest {

    @Test
    fun `new exercise is never locked`() {
        assertFalse(isExerciseUnitLocked(exerciseId = null, entryCount = 5))
        assertFalse(isExerciseUnitLocked(exerciseId = 0L, entryCount = 5))
    }

    @Test
    fun `existing exercise without entries stays unlocked`() {
        assertFalse(isExerciseUnitLocked(exerciseId = 7L, entryCount = 0))
    }

    @Test
    fun `existing exercise with history locks unit`() {
        assertTrue(isExerciseUnitLocked(exerciseId = 7L, entryCount = 1))
    }

    @Test
    fun `save preserves unit when exercise has entries`() {
        assertEquals(
            ExerciseUnit.REPS,
            resolveExerciseUnitForSave(
                existingUnit = ExerciseUnit.REPS,
                requestedUnit = ExerciseUnit.TIME,
                hasEntries = true
            )
        )
    }

    @Test
    fun `save applies requested unit without entries`() {
        assertEquals(
            ExerciseUnit.TIME,
            resolveExerciseUnitForSave(
                existingUnit = ExerciseUnit.REPS,
                requestedUnit = ExerciseUnit.TIME,
                hasEntries = false
            )
        )
    }
}
