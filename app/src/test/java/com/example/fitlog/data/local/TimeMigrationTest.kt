package com.example.fitlog.data.local

import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimeMigrationTest {

    @Test
    fun `seconds are scaled by 1000 and become time with millis`() {
        assertEquals(1_000L, TimeMigration.multiplierFor("SECONDS"))
        assertEquals(TimeFormat.WITH_MILLIS, TimeMigration.timeFormatFor("SECONDS"))
        assertEquals(ExerciseUnit.TIME, TimeMigration.unitFor("SECONDS"))
        assertEquals(45_000L, TimeMigration.scaleValue(45L, 1_000L))
    }

    @Test
    fun `minutes are scaled by 60000 and become time with seconds`() {
        assertEquals(60_000L, TimeMigration.multiplierFor("MINUTES"))
        assertEquals(TimeFormat.MINUTES_SECONDS, TimeMigration.timeFormatFor("MINUTES"))
        assertEquals(ExerciseUnit.TIME, TimeMigration.unitFor("MINUTES"))
        assertEquals(120_000L, TimeMigration.scaleValue(2L, 60_000L))
    }

    @Test
    fun `other units stay unchanged`() {
        listOf("REPS", "KILOMETERS", "METERS").forEach { unit ->
            assertNull(TimeMigration.multiplierFor(unit))
            assertNull(TimeMigration.timeFormatFor(unit))
            assertEquals(ExerciseUnit.valueOf(unit), TimeMigration.unitFor(unit))
        }
        assertEquals(ExerciseUnit.TIME, TimeMigration.unitFor("TIME"))
    }

    @Test
    fun `null values stay null`() {
        assertNull(TimeMigration.scaleValue(null, 1_000L))
    }

    @Test
    fun `debt applied csv is scaled per value`() {
        assertEquals("10000,20000", TimeMigration.scaleCsv("10,20", 1_000L))
        assertEquals("120000", TimeMigration.scaleCsv("2", 60_000L))
        assertEquals("", TimeMigration.scaleCsv("", 1_000L))
    }
}
