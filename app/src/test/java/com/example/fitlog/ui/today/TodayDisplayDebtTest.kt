package com.example.fitlog.ui.today

import org.junit.Assert.assertEquals
import org.junit.Test

class TodayDisplayDebtTest {

    @Test
    fun `no debt before today means no badge even with today's shortfall`() {
        assertEquals(0, todayDisplayDebt(debtBeforeSelectedDate = 0, todayApplied = 0))
    }

    @Test
    fun `old debt is shown as-is when nothing repaid today`() {
        assertEquals(30, todayDisplayDebt(debtBeforeSelectedDate = 30, todayApplied = 0))
    }

    @Test
    fun `today repayment reduces displayed old debt`() {
        assertEquals(20, todayDisplayDebt(debtBeforeSelectedDate = 30, todayApplied = 10))
    }

    @Test
    fun `displayed debt never goes below zero`() {
        assertEquals(0, todayDisplayDebt(debtBeforeSelectedDate = 5, todayApplied = 50))
    }
}
