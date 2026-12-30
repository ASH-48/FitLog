package com.example.fitlog.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class PlanFillStartTest {

    @Test
    fun `upgrade without watermark scans from tracking start regardless of later entries`() {
        val trackingStart = 100L
        val notFilled = trackingStart - 1
        val start = planFillStartEpochDay(
            trackingStartEpochDay = trackingStart,
            filledThroughEpochDay = notFilled,
            yesterdayEpochDay = 200L,
            recheckYesterday = false
        )

        assertEquals(trackingStart, start)
    }

    @Test
    fun `after processing yesterday next run starts today`() {
        val start = planFillStartEpochDay(
            trackingStartEpochDay = 100L,
            filledThroughEpochDay = 200L,
            yesterdayEpochDay = 200L,
            recheckYesterday = false
        )

        assertEquals(201L, start)
    }

    @Test
    fun `missed day before last entry is still inside pending range`() {
        // 29.12 пропущен, но водяной знак стоит на 28.12 — 29.12 попадёт в диапазон.
        val start = planFillStartEpochDay(
            trackingStartEpochDay = 100L,
            filledThroughEpochDay = 150L,
            yesterdayEpochDay = 200L,
            recheckYesterday = false
        )

        assertEquals(151L, start)
    }

    @Test
    fun `recheck yesterday processes yesterday even if watermark is ahead`() {
        val start = planFillStartEpochDay(
            trackingStartEpochDay = 100L,
            filledThroughEpochDay = 200L,
            yesterdayEpochDay = 200L,
            recheckYesterday = true
        )

        assertEquals(200L, start)
    }

    @Test
    fun `recheck never goes before pending range or tracking start`() {
        val start = planFillStartEpochDay(
            trackingStartEpochDay = 100L,
            filledThroughEpochDay = 150L,
            yesterdayEpochDay = 200L,
            recheckYesterday = true
        )

        assertEquals(151L, start)
    }

    @Test
    fun `tracking started today yields no past days`() {
        val start = planFillStartEpochDay(
            trackingStartEpochDay = 201L,
            filledThroughEpochDay = 200L,
            yesterdayEpochDay = 200L,
            recheckYesterday = true
        )

        assertEquals(201L, start)
    }
}
