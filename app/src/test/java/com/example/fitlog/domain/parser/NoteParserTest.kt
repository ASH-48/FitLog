package com.example.fitlog.domain.parser

import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.ExerciseCatalog
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import java.time.LocalDate

class NoteParserTest {

    private val catalog = testCatalog()

    @Test
    fun `parses date and entry`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            """
            26.12
            60/60 биц
            """.trimIndent()
        )

        assertEquals(1, result.days.size)
        val day = result.days.single()
        assertEquals(LocalDate.of(2025, 12, 26), day.date)
        val entry = day.entries.single()
        assertEquals(60L, entry.done)
        assertEquals(60L, entry.planned)
        assertEquals(1L, entry.exerciseId)
        assertTrue(result.unrecognizedLines.isEmpty())
    }

    @Test
    fun `year rolls over when month decreases`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            """
            31.12
            10
            01.01
            20
            """.trimIndent()
        )

        assertEquals(
            listOf(LocalDate.of(2025, 12, 31), LocalDate.of(2026, 1, 1)),
            result.days.map { it.date }
        )
    }

    @Test
    fun `parses dates with explicit year across year boundary`() {
        val result = NoteParser(catalog).parse(
            """
            31.12.2026
            10
            01.01.2027
            20
            """.trimIndent()
        )

        assertEquals(
            listOf(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1)),
            result.days.map { it.date }
        )
        assertTrue(result.unrecognizedLines.isEmpty())
    }

    @Test
    fun `explicit year overrides start year`() {
        val result = NoteParser(catalog, startYear = 2020).parse(
            """
            15.03.2024
            10
            """.trimIndent()
        )
        assertEquals(LocalDate.of(2024, 3, 15), result.days.single().date)
    }

    @Test
    fun `invalid explicit year date is unrecognized`() {
        val result = NoteParser(catalog).parse("31.02.2026")

        assertTrue(result.days.isEmpty())
        val unrecognized = result.unrecognizedLines.single()
        assertEquals("31.02.2026", unrecognized.rawLine)
        assertTrue(unrecognized.reason.startsWith("Некорректная дата"))
    }

    @Test
    fun `single number has no plan`() {
        val entry = NoteParser(catalog, startYear = 2025).parse(
            """
            26.12
            20
            """.trimIndent()
        ).days.single().entries.single()

        assertEquals(20L, entry.done)
        assertNull(entry.planned)
    }

    @Test
    fun `slash without done means zero done`() {
        val entry = NoteParser(catalog, startYear = 2025).parse(
            """
            26.12
            /60
            """.trimIndent()
        ).days.single().entries.single()

        assertEquals(0L, entry.done)
        assertEquals(60L, entry.planned)
    }

    @Test
    fun `brackets become debt applied`() {
        val entry = NoteParser(catalog, startYear = 2025).parse(
            """
            26.12
            80/40 (20)(20)
            """.trimIndent()
        ).days.single().entries.single()

        assertEquals(80L, entry.done)
        assertEquals(40L, entry.planned)
        assertEquals(listOf(20L, 20L), entry.debtApplied)
    }

    @Test
    fun `aliases map to exercises`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            """
            26.12
            10т
            20 от
            15 бр
            20п
            5 гт
            30 биц
            20 триц
            20 г
            """.trimIndent()
        )

        val exerciseIds = result.days.single().entries.map { it.exerciseId }
        assertEquals(listOf(3L, 5L, 6L, 4L, 1L, 1L, 2L, 1L), exerciseIds)
    }

    @Test
    fun `default exercise changes on June fifth`() {
        val before = NoteParser(catalog, startYear = 2025).parse(
            """
            04.06
            10
            """.trimIndent()
        ).days.single().entries.single()
        assertEquals(1L, before.exerciseId)
        assertTrue(before.usedDefaultExercise)

        val after = NoteParser(catalog, startYear = 2025).parse(
            """
            05.06
            10
            """.trimIndent()
        ).days.single().entries.single()
        assertEquals(5L, after.exerciseId)
        assertTrue(after.usedDefaultExercise)
    }

    @Test
    fun `day only date reuses previous month and is marked ambiguous`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            """
            03.01
            10
            05
            20
            """.trimIndent()
        )

        val second = result.days[1]
        assertEquals(LocalDate.of(2025, 1, 5), second.date)
        assertTrue(second.ambiguousDate)
        assertFalse(result.days[0].ambiguousDate)
    }

    @Test
    fun `status markers belong to the whole day`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            """
            27.12 ✅
            45/60 биц
            16.01
            90/20(10)(10)⭕
            """.trimIndent()
        )

        assertEquals(DayStatus.CLOSED, result.days[0].status)
        assertEquals(DayStatus.OPEN, result.days[1].status)
        // Маркер не меняет математику записи.
        assertEquals(90L, result.days[1].entries.single().done)
        assertEquals(20L, result.days[1].entries.single().planned)
        assertEquals(listOf(10L, 10L), result.days[1].entries.single().debtApplied)
    }

    @Test
    fun `range creates stub days with note`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            """
            10-15.06 сборы
            """.trimIndent()
        )

        assertEquals(6, result.days.size)
        assertEquals(
            (10..15).map { LocalDate.of(2025, 6, it) },
            result.days.map { it.date }
        )
        assertTrue(result.days.all { it.note == "сборы" })
    }

    @Test
    fun `note without digits attaches to current day`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            """
            26.12
            Очень много
            """.trimIndent()
        )

        assertEquals("Очень много", result.days.single().note)
    }

    @Test
    fun `note after range attaches to last day of range`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            """
            10-15.06 сборы
            Очень много
            """.trimIndent()
        )

        val last = result.days.last()
        assertEquals(LocalDate.of(2025, 6, 15), last.date)
        assertEquals("сборы; Очень много", last.note)
    }

    @Test
    fun `unrecognized line is reported`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            """
            26.12
            20 хз
            """.trimIndent()
        )

        assertEquals(1, result.unrecognizedLines.size)
        assertEquals("20 хз", result.unrecognizedLines.single().rawLine)
    }

    @Test
    fun `date only creates stub day`() {
        val result = NoteParser(catalog, startYear = 2025).parse("06.03")

        val day = result.days.single()
        assertEquals(LocalDate.of(2025, 3, 6), day.date)
        assertTrue(day.entries.isEmpty())
    }

    @Test
    fun `repeated date merges entries`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            """
            26.12
            60/60
            26.12
            40/40
            """.trimIndent()
        )

        assertEquals(1, result.days.size)
        assertEquals(2, result.days.single().entries.size)
    }

    @Test
    fun `zero width characters are normalized`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            "\u200E26.12\n\u200E60/60 биц"
        )

        val day = result.days.single()
        assertEquals(1, day.entries.size)
        assertEquals(LocalDate.of(2025, 12, 26), day.date)
    }

    @Test
    fun `parser stops at thinking marker`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            """
            26.12
            20
            [Thinking]
            User: это уже не дневник
            30.12
            40
            """.trimIndent()
        )

        assertEquals(1, result.days.size)
        assertEquals(LocalDate.of(2025, 12, 26), result.days.single().date)
    }

    @Test
    fun `year rollover is not reset by later dates`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            """
            31.12
            10
            01.01
            20
            02.01
            30
            15.06
            40
            """.trimIndent()
        )

        assertEquals(
            listOf(
                LocalDate.of(2025, 12, 31),
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 2),
                LocalDate.of(2026, 6, 15)
            ),
            result.days.map { it.date }
        )
    }

    @Test
    fun `kilometers accept decimal values`() {
        val result = NoteParser(catalog, startYear = 2025).parse(
            """
            26.12
            2.5 бег
            4/5 бег (0.5)
            """.trimIndent()
        )

        val entries = result.days.single().entries
        assertEquals(25L, entries[0].done)
        assertEquals(40L, entries[1].done)
        assertEquals(50L, entries[1].planned)
        assertEquals(listOf(5L), entries[1].debtApplied)
    }

    @Test
    fun `decimal is rejected for reps`() {
        val result = NoteParser(catalog, startYear = 2025).parse("26.12\n2.5 биц")

        assertEquals(1, result.unrecognizedLines.size)
    }

    @Test
    fun `exercise name works as alias`() {
        val entry = NoteParser(catalog, startYear = 2025).parse("26.12\n30 Планка")
            .days.single().entries.single()

        assertEquals(8L, entry.exerciseId)
        assertEquals(30_000L, entry.done)
    }

    @Test
    fun `time entry parses minutes seconds and millis`() {
        val entries = NoteParser(catalog, startYear = 2025).parse("26.12\n01:30.250 Планка")
            .days.single().entries
        val entry = entries.single()

        assertEquals(8L, entry.exerciseId)
        assertEquals(90_250L, entry.done)
        assertNull(entry.planned)
        assertEquals(TimeFormat.WITH_MILLIS, entry.exerciseTimeFormat)
    }

    @Test
    fun `time entry with plan and debt brackets`() {
        val entry = NoteParser(catalog, startYear = 2025).parse("26.12\n01:30/02:00(00:10) Планка")
            .days.single().entries.single()

        assertEquals(90_000L, entry.done)
        assertEquals(120_000L, entry.planned)
        assertEquals(listOf(10_000L), entry.debtApplied)
    }

    @Test
    fun `default start year follows current date at new year boundary`() {
        val result = NoteParser(catalog, today = LocalDate.of(2026, 12, 31)).parse(
            """
            31.12
            10
            01.01
            20
            """.trimIndent()
        )

        assertEquals(
            listOf(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1)),
            result.days.map { it.date }
        )
    }

    @Test
    fun `default start year on january first resolves december to previous year`() {
        val result = NoteParser(catalog, today = LocalDate.of(2027, 1, 1)).parse(
            """
            31.12
            10
            01.01
            20
            """.trimIndent()
        )

        assertEquals(
            listOf(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1)),
            result.days.map { it.date }
        )
    }

    @Test
    fun `default start year picks closest year for a fresh note`() {
        val result = NoteParser(catalog, today = LocalDate.of(2026, 12, 31)).parse("01.01\n10")

        assertEquals(LocalDate.of(2027, 1, 1), result.days.single().date)
    }

    @Test
    fun `default start year uses current year in the middle of the year`() {
        val result = NoteParser(catalog, today = LocalDate.of(2026, 6, 15)).parse("14.06\n10")

        assertEquals(LocalDate.of(2026, 6, 14), result.days.single().date)
    }

    @Test
    fun `invalid date is reported and does not crash`() {
        val result = NoteParser(catalog, startYear = 2025).parse("31.13")

        assertTrue(result.days.isEmpty())
        assertEquals(1, result.unrecognizedLines.size)
    }

    @Test
    fun `parses real training diary from notes`() {
        val resource = javaClass.classLoader?.getResource("training_notes.txt")
        Assume.assumeNotNull(resource)
        val result = NoteParser(catalog, startYear = 2025).parse(resource!!.readText())

        assertTrue("unrecognized: ${result.unrecognizedLines}", result.unrecognizedLines.isEmpty())
        assertEquals(LocalDate.of(2025, 12, 26), result.days.first().date)
        assertEquals(LocalDate.of(2026, 12, 20), result.days.last().date)

        val firstDay = result.days.first { it.date == LocalDate.of(2025, 12, 26) }
        val firstEntry = firstDay.entries.single()
        assertEquals(1L, firstEntry.exerciseId)
        assertEquals(60L, firstEntry.done)
        assertEquals(60L, firstEntry.planned)

        val newYear = result.days.first { it.date == LocalDate.of(2026, 1, 1) }
        assertTrue(newYear.entries.any { it.done == 0L && it.planned == 60L })

        val camp = result.days.filter {
            it.date.year == 2026 && it.date.monthValue == 6 && it.date.dayOfMonth in 10..15
        }
        assertEquals(6, camp.size)
        assertTrue(camp.all { it.note?.contains("сборы") == true })
        assertEquals("сборы; Очень много", camp.last().note)
    }

    private fun testCatalog(): ExerciseCatalog {
        val defaultFrom = LocalDate.of(2025, 6, 4).toEpochDay()
        val exercises = listOf(
            Exercise(1, "Бицепс с гантелями", defaultFrom, true, 1),
            Exercise(2, "Трицепс", sortOrder = 2),
            Exercise(3, "Турник", sortOrder = 3),
            Exercise(4, "Пресс", sortOrder = 4),
            Exercise(5, "Отжимания", defaultFrom, false, 5),
            Exercise(6, "Брусья", sortOrder = 6),
            Exercise(7, "Бег", sortOrder = 7, unit = ExerciseUnit.KILOMETERS),
            Exercise(
                8,
                "Планка",
                sortOrder = 8,
                unit = ExerciseUnit.TIME,
                timeFormat = TimeFormat.WITH_MILLIS
            )
        )
        val aliases = listOf(
            "биц" to 1L, "б" to 1L, "гт" to 1L, "г" to 1L,
            "тр" to 2L, "триц" to 2L,
            "т" to 3L,
            "п" to 4L,
            "о" to 5L, "от" to 5L,
            "бр" to 6L,
            "бег" to 7L
        )
        return ExerciseCatalog.from(exercises, aliases)
    }
}
