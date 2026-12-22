package com.example.fitlog.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EntryRulesTest {

    @Test
    fun `zero without plan is empty`() {
        assertTrue(EntryRules.isEmptyZero(done = 0, planned = null))
        assertTrue(EntryRules.isEmptyZero(done = 0, planned = 0))
        assertTrue(EntryRules.isEmptyZero(done = null, planned = null))
    }

    @Test
    fun `zero with plan is kept`() {
        assertFalse(EntryRules.isEmptyZero(done = 0, planned = 50))
    }

    @Test
    fun `done above zero is kept`() {
        assertFalse(EntryRules.isEmptyZero(done = 5, planned = null))
        assertFalse(EntryRules.isEmptyZero(done = 5, planned = 10))
    }
}
