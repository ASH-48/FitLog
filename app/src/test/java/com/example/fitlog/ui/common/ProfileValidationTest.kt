package com.example.fitlog.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileValidationTest {

    @Test
    fun `age input keeps only digits and limits length`() {
        assertEquals("25", sanitizeAgeInput("2a5!"))
        assertEquals("123", sanitizeAgeInput("12345"))
        assertEquals("", sanitizeAgeInput("abc"))
    }

    @Test
    fun `profile age parses only valid range and blank as null`() {
        assertEquals(25, parseProfileAge("25"))
        assertEquals(1, parseProfileAge("1"))
        assertEquals(120, parseProfileAge("120"))
        assertNull(parseProfileAge(""))
        assertNull(parseProfileAge("abc"))
        assertNull(parseProfileAge("0"))
        assertNull(parseProfileAge("121"))
    }

    @Test
    fun `age label handles empty and filled age`() {
        assertEquals("Возраст не указан", profileAgeLabel(null))
        assertEquals("Возраст: 30", profileAgeLabel(30))
    }
}
