package com.example.fitlog.ui.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateViewModelLogicTest {

    @Test
    fun `automatic check shows new version`() {
        assertTrue(
            shouldShowUpdateDialog(
                version = "1.0.4",
                automatic = true,
                forceShow = false,
                dismissedVersion = null,
                skippedVersion = ""
            )
        )
    }

    @Test
    fun `dismissed in session hides again until next launch`() {
        assertFalse(
            shouldShowUpdateDialog(
                version = "1.0.4",
                automatic = true,
                forceShow = false,
                dismissedVersion = "1.0.4",
                skippedVersion = ""
            )
        )
    }

    @Test
    fun `skipped version hides automatic dialog`() {
        assertFalse(
            shouldShowUpdateDialog(
                version = "1.0.4",
                automatic = true,
                forceShow = false,
                dismissedVersion = null,
                skippedVersion = "1.0.4"
            )
        )
    }

    @Test
    fun `manual check and notification force show despite skip`() {
        assertTrue(
            shouldShowUpdateDialog(
                version = "1.0.4",
                automatic = false,
                forceShow = false,
                dismissedVersion = "1.0.4",
                skippedVersion = "1.0.4"
            )
        )
        assertTrue(
            shouldShowUpdateDialog(
                version = "1.0.4",
                automatic = true,
                forceShow = true,
                dismissedVersion = "1.0.4",
                skippedVersion = "1.0.4"
            )
        )
    }
}
