package com.example.fitlog.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fitlog.data.local.entity.DayEntity
import com.example.fitlog.data.local.entity.EntryEntity
import com.example.fitlog.data.local.entity.ExerciseEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Регрессия: автозаполнение пропущенных дней не должно плодить дубли 0/План. */
@RunWith(AndroidJUnit4::class)
class EntryDaoDedupeTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun insertIfAbsentForDaySkipsExistingPair() = runBlocking {
        db.exerciseDao().insertExercises(
            listOf(
                ExerciseEntity(id = 1L, name = "Первый"),
                ExerciseEntity(id = 2L, name = "Второй")
            )
        )
        db.dayDao().insertIfMissing(DayEntity(epochDay = 100L))

        val entry = EntryEntity(
            dayEpochDay = 100L,
            exerciseId = 1L,
            rawLine = "0/10",
            done = 0L,
            planned = 10L
        )

        assertTrue(db.entryDao().insertIfAbsentForDay(entry))
        assertFalse(db.entryDao().insertIfAbsentForDay(entry))
        assertFalse(db.entryDao().insertIfAbsentForDay(entry.copy(planned = 20L)))

        // Другое упражнение в тот же день и то же упражнение в другой день разрешены.
        assertTrue(db.entryDao().insertIfAbsentForDay(entry.copy(exerciseId = 2L)))
        db.dayDao().insertIfMissing(DayEntity(epochDay = 101L))
        assertTrue(db.entryDao().insertIfAbsentForDay(entry.copy(dayEpochDay = 101L)))

        assertEquals(2, db.entryDao().getForDay(100L).size)
        assertEquals(1, db.entryDao().getForDay(100L).count { it.exerciseId == 1L })
        assertEquals(1, db.entryDao().getForDay(101L).size)
    }
}
