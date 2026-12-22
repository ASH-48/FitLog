package com.example.fitlog.remind

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderSchedulerTest {

    private val zone = ZoneId.of("Europe/Moscow")

    @Test
    fun `next trigger is today when time is ahead`() {
        val now = ZonedDateTime.of(2026, 12, 22, 10, 0, 0, 0, zone)
        assertEquals(
            ZonedDateTime.of(2026, 12, 22, 19, 0, 0, 0, zone),
            ReminderScheduler.nextTrigger(now, 19, 0)
        )
    }

    @Test
    fun `next trigger is tomorrow when time has passed`() {
        val now = ZonedDateTime.of(2026, 12, 22, 20, 0, 0, 0, zone)
        assertEquals(
            ZonedDateTime.of(2026, 12, 23, 19, 0, 0, 0, zone),
            ReminderScheduler.nextTrigger(now, 19, 0)
        )
    }

    @Test
    fun `exact time moves to tomorrow`() {
        val now = ZonedDateTime.of(2026, 12, 22, 19, 0, 0, 0, zone)
        assertEquals(
            ZonedDateTime.of(2026, 12, 23, 19, 0, 0, 0, zone),
            ReminderScheduler.nextTrigger(now, 19, 0)
        )
    }
}
