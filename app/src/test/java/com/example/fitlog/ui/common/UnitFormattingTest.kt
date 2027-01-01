package com.example.fitlog.ui.common

import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class UnitFormattingTest {

    @Test
    fun `kilometers are stored as tenths`() {
        assertEquals(25L, parseUnitValue("2.5", ExerciseUnit.KILOMETERS))
        assertEquals(25L, parseUnitValue("2,5", ExerciseUnit.KILOMETERS))
        assertEquals(30L, parseUnitValue("3", ExerciseUnit.KILOMETERS))
    }

    @Test
    fun `kilometers are displayed without trailing zero`() {
        assertEquals("3", formatKilometers(30L))
        assertEquals("2.5", formatKilometers(25L))
    }

    @Test
    fun `time is displayed as minutes and seconds`() {
        assertEquals("00:45", formatUnitValue(45_000L, ExerciseUnit.TIME))
        assertEquals("01:30", formatUnitValue(90_000L, ExerciseUnit.TIME))
        assertEquals("02:00", formatUnitValue(120_000L, ExerciseUnit.TIME))
        assertEquals("1:00:00", formatUnitValue(3_600_000L, ExerciseUnit.TIME))
    }

    @Test
    fun `time with millis is displayed with three fraction digits`() {
        assertEquals(
            "01:30.250",
            formatUnitValue(90_250L, ExerciseUnit.TIME, TimeFormat.WITH_MILLIS)
        )
        assertEquals(
            "01:30.250",
            formatUnitValue(90_250L, ExerciseUnit.TIME, TimeFormat.MINUTES_SECONDS_MILLIS)
        )
    }

    @Test
    fun `hours and minutes time format displays hh mm`() {
        assertEquals(
            "01:39",
            formatUnitValue(5_940_000L, ExerciseUnit.TIME, TimeFormat.HOURS_MINUTES)
        )
        assertEquals(
            "01:39 / 00:40",
            formatPair(5_940_000L, 2_400_000L, ExerciseUnit.TIME, TimeFormat.HOURS_MINUTES)
        )
        assertEquals(
            "1:39:00",
            formatUnitValue(5_940_000L, ExerciseUnit.TIME, TimeFormat.HOURS_MINUTES_SECONDS)
        )
    }

    @Test
    fun `pair formatting includes the unit`() {
        assertEquals("45 / 60 раз", formatPair(45L, 60L, ExerciseUnit.REPS))
        assertEquals("01:30 / 02:00", formatPair(90_000L, 120_000L, ExerciseUnit.TIME))
        assertEquals(
            "01:30.500 / 02:00.000",
            formatPair(90_500L, 120_000L, ExerciseUnit.TIME, TimeFormat.WITH_MILLIS)
        )
        assertEquals("2.5 / 5 км", formatPair(25L, 50L, ExerciseUnit.KILOMETERS))
    }

    @Test
    fun `single value formatting includes the unit`() {
        assertEquals("20 раз", formatValueWithUnit(20L, ExerciseUnit.REPS))
        assertEquals("01:30", formatValueWithUnit(90_000L, ExerciseUnit.TIME))
        assertEquals("2.5 км", formatValueWithUnit(25L, ExerciseUnit.KILOMETERS))
    }

    @Test
    fun `time input parses token to millis`() {
        assertEquals(90_000L, parseUnitValue("01:30", ExerciseUnit.TIME))
        assertEquals(90_000L, parseUnitValue("90", ExerciseUnit.TIME))
    }

    @Test
    fun `input filter allows decimals only for kilometers`() {
        assertEquals("2.5", filterUnitInput("2.5 км", ExerciseUnit.KILOMETERS))
        assertEquals("25", filterUnitInput("2.5", ExerciseUnit.REPS))
    }

    @Test
    fun `meters are plain integers with short label`() {
        assertEquals("400 / 1000 м", formatPair(400L, 1000L, ExerciseUnit.METERS))
        assertEquals("200 м", formatValueWithUnit(200L, ExerciseUnit.METERS))
        assertEquals(400L, parseUnitValue("400", ExerciseUnit.METERS))
        assertEquals("400", filterUnitInput("400 м", ExerciseUnit.METERS))
    }
}
