package com.example.fitlog.ui.common

import com.example.fitlog.domain.model.ExerciseUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class UnitFormattingTest {

    @Test
    fun `kilometers are stored as tenths`() {
        assertEquals(25, parseUnitValue("2.5", ExerciseUnit.KILOMETERS))
        assertEquals(25, parseUnitValue("2,5", ExerciseUnit.KILOMETERS))
        assertEquals(30, parseUnitValue("3", ExerciseUnit.KILOMETERS))
    }

    @Test
    fun `kilometers are displayed without trailing zero`() {
        assertEquals("3", formatKilometers(30))
        assertEquals("2.5", formatKilometers(25))
    }

    @Test
    fun `seconds are displayed as minutes and seconds`() {
        assertEquals("45 сек", formatSeconds(45))
        assertEquals("1 мин 30 сек", formatSeconds(90))
        assertEquals("2 мин", formatSeconds(120))
    }

    @Test
    fun `pair formatting includes the unit`() {
        assertEquals("45 / 60 раз", formatPair(45, 60, ExerciseUnit.REPS))
        assertEquals("15 / 20 мин", formatPair(15, 20, ExerciseUnit.MINUTES))
        assertEquals("1 мин 30 сек / 2 мин", formatPair(90, 120, ExerciseUnit.SECONDS))
        assertEquals("2.5 / 5 км", formatPair(25, 50, ExerciseUnit.KILOMETERS))
    }

    @Test
    fun `single value formatting includes the unit`() {
        assertEquals("20 раз", formatValueWithUnit(20, ExerciseUnit.REPS))
        assertEquals("1 мин 30 сек", formatValueWithUnit(90, ExerciseUnit.SECONDS))
        assertEquals("2.5 км", formatValueWithUnit(25, ExerciseUnit.KILOMETERS))
    }

    @Test
    fun `input filter allows decimals only for kilometers`() {
        assertEquals("2.5", filterUnitInput("2.5 км", ExerciseUnit.KILOMETERS))
        assertEquals("25", filterUnitInput("2.5", ExerciseUnit.REPS))
    }

    @Test
    fun `meters are plain integers with short label`() {
        assertEquals("400 / 1000 м", formatPair(400, 1000, ExerciseUnit.METERS))
        assertEquals("200 м", formatValueWithUnit(200, ExerciseUnit.METERS))
        assertEquals(400, parseUnitValue("400", ExerciseUnit.METERS))
        assertEquals("400", filterUnitInput("400 м", ExerciseUnit.METERS))
    }
}
