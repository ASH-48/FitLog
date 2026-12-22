package com.example.fitlog.data.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun `patch version is newer`() {
        assertTrue(AppUpdateManager.isNewerVersion("1.0.1", "1.0.0"))
    }

    @Test
    fun `v prefix is ignored`() {
        assertTrue(AppUpdateManager.isNewerVersion("v2.0.0", "1.9.9"))
    }

    @Test
    fun `minor version is newer`() {
        assertTrue(AppUpdateManager.isNewerVersion("1.1", "1.0.9"))
    }

    @Test
    fun `same version is not newer`() {
        assertFalse(AppUpdateManager.isNewerVersion("1.0.0", "1.0.0"))
    }

    @Test
    fun `older version is not newer`() {
        assertFalse(AppUpdateManager.isNewerVersion("0.9.9", "1.0.0"))
    }
}
