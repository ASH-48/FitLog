package com.example.fitlog.data.backup

import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.ScheduleMode
import com.example.fitlog.domain.model.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupRestoreMappingTest {

    private fun sampleBackup() = BackupFile(
        scheduleMode = "WEEKLY",
        exercises = listOf(
            BackupExercise(id = 7, name = "Планка", sortOrder = 1, unit = "SECONDS"),
            BackupExercise(id = 9, name = "Бег", sortOrder = 2, unit = "KILOMETERS")
        ),
        aliases = listOf(BackupAlias(alias = "пл", exerciseId = 7)),
        days = listOf(BackupDay(epochDay = 20_000L)),
        entries = listOf(
            BackupEntry(
                id = 3,
                dayEpochDay = 20_000L,
                exerciseId = 7,
                rawLine = "30/60 (10)",
                done = 30,
                planned = 60,
                debtApplied = listOf(10)
            )
        ),
        planRules = listOf(BackupPlanRule(scope = "DAILY", dayOfWeek = 0, exerciseId = 7, reps = 60)),
        planWeekDays = listOf(BackupPlanWeekDay(dayOfWeek = 1, isRestDay = true))
    )

    @Test
    fun `restore keeps exact exercise ids for entries aliases and plan rules`() {
        val restored = prepareBackupRestore(sampleBackup())

        assertEquals(listOf(7L, 9L), restored.exercises.map { it.id })
        assertEquals(listOf("Планка", "Бег"), restored.exercises.map { it.name })

        val entry = restored.entries.single()
        assertEquals(7L, entry.exerciseId)
        assertEquals(3L, entry.id)

        assertEquals(7L, restored.aliases.single().exerciseId)
        assertEquals(7L, restored.planRules.single().exerciseId)
        assertEquals(ScheduleMode.WEEKLY, restored.scheduleMode)
    }

    @Test
    fun `restore scales old time units to millis`() {
        val restored = prepareBackupRestore(sampleBackup())

        val exercise = restored.exercises.first { it.id == 7L }
        assertEquals(ExerciseUnit.TIME, exercise.unit)
        assertEquals(TimeFormat.WITH_MILLIS, exercise.timeFormat)

        val entry = restored.entries.single()
        assertEquals(30_000L, entry.done)
        assertEquals(60_000L, entry.planned)
        assertEquals(listOf(10_000L), entry.debtApplied)
        assertEquals(60_000L, restored.planRules.single().reps)

        val run = restored.exercises.first { it.id == 9L }
        assertEquals(ExerciseUnit.KILOMETERS, run.unit)
        assertEquals(TimeFormat.MINUTES_SECONDS, run.timeFormat)
    }

    @Test
    fun `entry without exercise stays without exercise instead of failing`() {
        val backup = sampleBackup().copy(
            entries = listOf(
                BackupEntry(id = 4, dayEpochDay = 20_000L, exerciseId = null, rawLine = "10")
            )
        )

        val restored = prepareBackupRestore(backup)

        assertNull(restored.entries.single().exerciseId)
    }

    @Test
    fun `restore rejects entries referencing missing exercise before touching database`() {
        val backup = sampleBackup().copy(
            entries = listOf(
                BackupEntry(
                    id = 5,
                    dayEpochDay = 20_000L,
                    exerciseId = 999L,
                    rawLine = "10"
                )
            )
        )

        assertThrows(IllegalArgumentException::class.java) {
            prepareBackupRestore(backup)
        }
    }

    @Test
    fun `restore rejects aliases and plan rules referencing missing exercise`() {
        val badAlias = sampleBackup().copy(
            aliases = listOf(BackupAlias(alias = "хз", exerciseId = 999L))
        )
        assertThrows(IllegalArgumentException::class.java) {
            prepareBackupRestore(badAlias)
        }

        val badRule = sampleBackup().copy(
            planRules = listOf(
                BackupPlanRule(scope = "DAILY", dayOfWeek = 0, exerciseId = 999L, reps = 10)
            )
        )
        assertThrows(IllegalArgumentException::class.java) {
            prepareBackupRestore(badRule)
        }
    }

    @Test
    fun `restore rejects entry whose day is missing from backup days`() {
        val backup = sampleBackup().copy(days = emptyList())

        assertThrows(IllegalArgumentException::class.java) {
            prepareBackupRestore(backup)
        }
    }
}
