package com.example.fitlog.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test

class CalculateTikTokPenaltyUseCaseTest {

    private val useCase = CalculateTikTokPenaltyUseCase()

    @Test
    fun `90 minutes at 10 per hour is 15 reps`() {
        assertEquals(15, useCase(minutes = 90, repsPerHour = 10))
    }

    @Test
    fun `penalty is rounded up to multiple of five`() {
        // 101 мин -> raw 16 -> 20
        assertEquals(20, useCase(minutes = 101, repsPerHour = 10))
    }

    @Test
    fun `raw eleven becomes fifteen`() {
        // 66 мин -> raw 11 -> 15
        assertEquals(15, useCase(minutes = 66, repsPerHour = 10))
    }

    @Test
    fun `exact multiple of five stays the same`() {
        // 120 мин -> raw 20 -> 20
        assertEquals(20, useCase(minutes = 120, repsPerHour = 10))
    }

    @Test
    fun `minutes are rounded down before rounding up to five`() {
        // 59 мин -> raw 9 -> 10
        assertEquals(10, useCase(minutes = 59, repsPerHour = 10))
    }

    @Test
    fun `coefficient scales penalty`() {
        // 90 мин при 20/час -> raw 30 -> 30
        assertEquals(30, useCase(minutes = 90, repsPerHour = 20))
    }

    @Test
    fun `zero coefficient gives zero`() {
        assertEquals(0, useCase(minutes = 120, repsPerHour = 0))
    }

    @Test
    fun `zero minutes gives zero`() {
        assertEquals(0, useCase(minutes = 0, repsPerHour = 10))
    }

    @Test
    fun `less than six minutes gives zero raw penalty`() {
        // 5 мин при 10/час -> raw 0 -> 0
        assertEquals(0, useCase(minutes = 5, repsPerHour = 10))
    }
}
