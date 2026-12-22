package com.example.fitlog.domain.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderPhraseRendererTest {

    @Test
    fun `plan tag is replaced`() {
        val result = ReminderPhraseRenderer.render(
            phrase = "По плану: {план}",
            planText = "Отжимания 25 раз",
            debtText = null
        )

        assertEquals("По плану: Отжимания 25 раз", result.phrase)
        assertNull(result.planLine)
    }

    @Test
    fun `plan line is added when tag is missing`() {
        val result = ReminderPhraseRenderer.render(
            phrase = "Вставай!",
            planText = "Отжимания 25 раз",
            debtText = null
        )

        assertEquals("Вставай!", result.phrase)
        assertEquals("На сегодня: Отжимания 25 раз", result.planLine)
    }

    @Test
    fun `debt tag is replaced`() {
        val result = ReminderPhraseRenderer.render(
            phrase = "Долг: {долг}",
            planText = null,
            debtText = "Пресс 10 раз"
        )

        assertEquals("Долг: Пресс 10 раз", result.phrase)
    }

    @Test
    fun `missing values use fallbacks`() {
        val result = ReminderPhraseRenderer.render(
            phrase = "{план} / {долг}",
            planText = null,
            debtText = null
        )

        assertEquals("нет плана / долга нет", result.phrase)
    }
}
