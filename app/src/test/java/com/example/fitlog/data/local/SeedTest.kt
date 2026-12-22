package com.example.fitlog.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedTest {

    @Test
    fun `seed order matches required default order`() {
        val ordered = Seed.exercises
            .sortedBy { it.sortOrder }
            .map { it.name }

        assertEquals(
            listOf(
                "Отжимания",
                "Пресс",
                "Турник",
                "Бицепс с гантелями",
                "Брусья",
                "Трицепс"
            ),
            ordered
        )
    }

    @Test
    fun `starter reminder phrases contain dynamic tags`() {
        assertEquals(25, Seed.notificationPhrases.size)
        assertTrue(Seed.notificationPhrases.any { it.contains("{план}") })
        assertTrue(Seed.notificationPhrases.any { it.contains("{долг}") })
    }
}
