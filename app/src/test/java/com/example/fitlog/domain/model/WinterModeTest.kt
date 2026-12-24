package com.example.fitlog.domain.model

import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WinterModeTest {

    @Test
    fun `december january february are winter months`() {
        assertTrue(isWinterMonth(LocalDate.of(2026, 12, 24)))
        assertTrue(isWinterMonth(LocalDate.of(2026, 1, 15)))
        assertTrue(isWinterMonth(LocalDate.of(2026, 2, 28)))
    }

    @Test
    fun `other months are not winter`() {
        assertFalse(isWinterMonth(LocalDate.of(2026, 3, 1)))
        assertFalse(isWinterMonth(LocalDate.of(2026, 11, 30)))
    }
}
