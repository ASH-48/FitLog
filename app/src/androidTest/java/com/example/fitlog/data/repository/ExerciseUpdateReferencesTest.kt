package com.example.fitlog.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fitlog.data.local.AppDatabase
import com.example.fitlog.data.local.entity.PlanRuleEntity
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Регрессия: правка упражнения через @Update не должна обнулять ссылки entries. */
@RunWith(AndroidJUnit4::class)
class ExerciseUpdateReferencesTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: WorkoutRepository

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = WorkoutRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun editingExerciseKeepsIdEntriesPlanRuleAndAliases() = runBlocking {
        repository.saveExercise(
            id = null,
            name = "Бег",
            aliasesText = "бег",
            unit = ExerciseUnit.TIME,
            timeFormat = TimeFormat.MINUTES_SECONDS
        )
        val created = db.exerciseDao().getExercises().single()
        val exerciseId = created.id

        repository.addEntry(
            epochDay = 20_000L,
            exerciseId = exerciseId,
            rawLine = "60000/120000",
            done = 60_000L,
            planned = 120_000L
        )
        db.planDao().insertRuleIfMissing(
            PlanRuleEntity(
                scope = "DAILY",
                dayOfWeek = 0,
                exerciseId = exerciseId,
                reps = 120_000L
            )
        )

        repository.saveExercise(
            id = exerciseId,
            name = "Планка",
            aliasesText = "пл, бег",
            unit = ExerciseUnit.TIME,
            timeFormat = TimeFormat.WITH_MILLIS
        )

        val updated = db.exerciseDao().getById(exerciseId)
        assertNotNull(updated)
        assertEquals("Планка", updated!!.name)
        assertEquals(TimeFormat.WITH_MILLIS, updated.timeFormat)
        assertEquals(1, db.exerciseDao().getExercises().size)

        val entries = db.entryDao().getAll()
        assertEquals(1, entries.size)
        assertEquals(exerciseId, entries.single().exerciseId)
        assertEquals(60_000L, entries.single().done)
        assertEquals(120_000L, entries.single().planned)

        val rules = db.planDao().getRules()
        assertEquals(1, rules.size)
        assertEquals(exerciseId, rules.single().exerciseId)

        val aliases = db.exerciseDao().getAliases()
        assertEquals(2, aliases.size)
        assertTrue(aliases.all { it.exerciseId == exerciseId })
    }

    @Test
    fun editingUnitWithHistoryKeepsUnitButAllowsNameAndTimeFormat() = runBlocking {
        repository.saveExercise(
            id = null,
            name = "Планка",
            aliasesText = "пл",
            unit = ExerciseUnit.TIME,
            timeFormat = TimeFormat.MINUTES_SECONDS
        )
        val exerciseId = db.exerciseDao().getExercises().single().id
        repository.addEntry(
            epochDay = 20_000L,
            exerciseId = exerciseId,
            rawLine = "60000/120000",
            done = 60_000L,
            planned = 120_000L
        )

        repository.saveExercise(
            id = exerciseId,
            name = "Планка новая",
            aliasesText = "пл",
            unit = ExerciseUnit.REPS,
            timeFormat = TimeFormat.WITH_MILLIS
        )

        val updated = db.exerciseDao().getById(exerciseId)!!
        assertEquals(ExerciseUnit.TIME, updated.unit)
        assertEquals("Планка новая", updated.name)
        assertEquals(TimeFormat.WITH_MILLIS, updated.timeFormat)
        assertEquals(1, db.exerciseDao().countByExerciseId(exerciseId))
        assertEquals(60_000L, db.entryDao().getAll().single().done)
    }

    @Test
    fun editingUnitWithoutHistoryAllowsUnitChange() = runBlocking {
        repository.saveExercise(
            id = null,
            name = "Бег",
            aliasesText = "бег",
            unit = ExerciseUnit.REPS
        )
        val exerciseId = db.exerciseDao().getExercises().single().id
        repository.saveExercise(
            id = exerciseId,
            name = "Бег",
            aliasesText = "бег",
            unit = ExerciseUnit.KILOMETERS,
            timeFormat = TimeFormat.MINUTES_SECONDS
        )

        val updated = db.exerciseDao().getById(exerciseId)!!
        assertEquals(ExerciseUnit.KILOMETERS, updated.unit)
        assertEquals(0, db.exerciseDao().countByExerciseId(exerciseId))
    }

    @Test
    fun submittingExistingExerciseTwiceKeepsAliasesWithoutReplace() = runBlocking {
        repository.saveExercise(
            id = null,
            name = "Отжимания",
            aliasesText = "отж, о",
            unit = ExerciseUnit.REPS
        )
        val exerciseId = db.exerciseDao().getExercises().single().id

        repository.saveExercise(
            id = exerciseId,
            name = "Отжимания шире",
            aliasesText = "отж, о",
            unit = ExerciseUnit.REPS
        )

        assertEquals(1, db.exerciseDao().getExercises().size)
        val aliases = db.exerciseDao().getAliases()
        assertEquals(2, aliases.size)
        assertTrue(aliases.all { it.exerciseId == exerciseId })
    }
}
