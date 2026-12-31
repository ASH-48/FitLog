package com.example.fitlog.ui.greeting

import org.junit.Assert.assertEquals
import org.junit.Test

class GreetingLogicTest {

    @Test
    fun `day parts follow required hour boundaries`() {
        assertEquals(DayPart.MORNING, dayPartForHour(5))
        assertEquals(DayPart.MORNING, dayPartForHour(11))
        assertEquals(DayPart.DAY, dayPartForHour(12))
        assertEquals(DayPart.DAY, dayPartForHour(17))
        assertEquals(DayPart.EVENING, dayPartForHour(18))
        assertEquals(DayPart.EVENING, dayPartForHour(22))
        assertEquals(DayPart.NIGHT, dayPartForHour(23))
        assertEquals(DayPart.NIGHT, dayPartForHour(0))
        assertEquals(DayPart.NIGHT, dayPartForHour(4))
    }

    @Test
    fun `greeting includes trimmed name with exclamation for launch screen`() {
        assertEquals("Доброе утро, Алекс!", greetingWithName(8, "  Алекс  "))
        assertEquals("Добрый день, Мария!", greetingWithName(14, "Мария"))
        assertEquals("Добрый вечер, Иван!", greetingWithName(20, "Иван"))
        assertEquals("Доброй ночи, Анна!", greetingWithName(2, "Анна"))
    }

    @Test
    fun `header greeting has no exclamation mark`() {
        assertEquals(
            "Добрый день, Мария",
            greetingWithName(12, "Мария", exclamation = false)
        )
    }

    @Test
    fun `day summary shows planned count or rest day`() {
        assertEquals("Сегодня по плану: 1 упр.", dayPlanSummary(1))
        assertEquals("Сегодня по плану: 5 упр.", dayPlanSummary(5))
        assertEquals("Сегодня день отдыха 🌿", dayPlanSummary(0))
    }
}
