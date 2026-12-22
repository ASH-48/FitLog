package com.example.fitlog.domain.export

import com.example.fitlog.domain.model.DayRecord
import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.EntryRecord
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.ExerciseCatalog
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.parser.NoteParser
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteTextExporterTest {

    private val date = LocalDate.of(2025, 1, 5)
    private val epochDay = date.toEpochDay()

    private val exercises = listOf(
        Exercise(1, "Бицепс с гантелями", sortOrder = 0, unit = ExerciseUnit.REPS),
        Exercise(7, "Бег", sortOrder = 1, unit = ExerciseUnit.KILOMETERS),
        Exercise(8, "Планка", sortOrder = 2, unit = ExerciseUnit.SECONDS)
    )
    private val aliases = mapOf(1L to listOf("биц"), 7L to listOf("бег"))

    private val day = DayRecord(
        epochDay = epochDay,
        date = date,
        note = "Очень много",
        status = DayStatus.CLOSED,
        isManualStatus = true,
        ambiguousDate = false
    )

    private fun entry(
        id: Long,
        exerciseId: Long,
        done: Int?,
        planned: Int?,
        applied: List<Int> = emptyList()
    ) = EntryRecord(
        id = id,
        dayEpochDay = epochDay,
        exerciseId = exerciseId,
        exerciseName = null,
        exerciseUnit = null,
        rawLine = "",
        done = done,
        planned = planned,
        debtApplied = applied,
        note = null,
        needsReview = false
    )

    private fun export(): String = NoteTextExporter.export(
        days = listOf(day),
        entries = listOf(
            entry(2, 7, done = 25, planned = 50),
            entry(1, 1, done = 45, planned = 60, applied = listOf(10)),
            entry(3, 8, done = 90, planned = null)
        ),
        exercises = exercises,
        aliasesByExercise = aliases
    )

    @Test
    fun `exports note format`() {
        assertEquals(
            """
            05.01 ✅
            45/60 биц (10)
            2.5/5 бег
            90 планка
            Очень много
            """.trimIndent(),
            export()
        )
    }

    @Test
    fun `exported text can be parsed back`() {
        val catalog = ExerciseCatalog.from(
            exercises,
            listOf("биц" to 1L, "бег" to 7L)
        )
        val parsed = NoteParser(catalog).parse(export())
        val parsedDay = parsed.days.single()

        assertEquals(date, parsedDay.date)
        assertEquals(DayStatus.CLOSED, parsedDay.status)
        assertEquals("Очень много", parsedDay.note)

        val byExercise = parsedDay.entries.associateBy { it.exerciseId }
        assertEquals(45, byExercise[1L]?.done)
        assertEquals(60, byExercise[1L]?.planned)
        assertEquals(listOf(10), byExercise[1L]?.debtApplied)
        assertEquals(25, byExercise[7L]?.done)
        assertEquals(50, byExercise[7L]?.planned)
        assertEquals(90, byExercise[8L]?.done)
    }
}
