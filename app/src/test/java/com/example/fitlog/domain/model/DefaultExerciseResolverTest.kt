package com.example.fitlog.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DefaultExerciseResolverTest {

    private val cutoff = LocalDate.of(2025, 6, 4).toEpochDay()
    private val biceps = Exercise(1, "Бицепс с гантелями", cutoff, true, 1)
    private val pushUps = Exercise(5, "Отжимания", cutoff, false, 5)
    private val resolver = DefaultExerciseResolver(listOf(biceps, pushUps))

    @Test
    fun `June fourth is still biceps`() {
        assertEquals(biceps, resolver.resolve(LocalDate.of(2025, 6, 4)))
    }

    @Test
    fun `June fifth is push ups`() {
        assertEquals(pushUps, resolver.resolve(LocalDate.of(2025, 6, 5)))
    }

    @Test
    fun `date after cutoff resolves to push ups by full date`() {
        assertEquals(pushUps, resolver.resolve(LocalDate.of(2026, 1, 15)))
    }

    @Test
    fun `date before cutoff resolves to biceps`() {
        assertEquals(biceps, resolver.resolve(LocalDate.of(2024, 12, 26)))
    }

    @Test
    fun `no rules returns null`() {
        assertNull(DefaultExerciseResolver(emptyList()).resolve(LocalDate.of(2025, 1, 1)))
    }
}
