package com.example.fitlog.ui.greeting

import androidx.compose.ui.graphics.Color
import com.example.fitlog.domain.model.ThemeChoice
import org.junit.Assert.assertEquals
import org.junit.Test

class WelcomeGradientTest {

    private val fallbackBackground = Color(0xFF010203)
    private val fallbackContainer = Color(0xFF040506)

    private fun colorsFor(theme: ThemeChoice) = welcomeGradientColors(
        theme = theme,
        systemBackground = fallbackBackground,
        systemPrimaryContainer = fallbackContainer
    )

    @Test
    fun `amethyst gradient matches palette`() {
        assertEquals(
            listOf(Color(0xFF120E1A), Color(0xFF241738)),
            colorsFor(ThemeChoice.DARK_PURPLE)
        )
    }

    @Test
    fun `graphite gradient matches palette`() {
        assertEquals(
            listOf(Color(0xFF121316), Color(0xFF22252A)),
            colorsFor(ThemeChoice.GRAPHITE)
        )
    }

    @Test
    fun `blue gradient matches palette`() {
        assertEquals(
            listOf(Color(0xFF0E1522), Color(0xFF182844)),
            colorsFor(ThemeChoice.BLUE)
        )
    }

    @Test
    fun `emerald gradient matches palette`() {
        assertEquals(
            listOf(Color(0xFF0D1915), Color(0xFF17332A)),
            colorsFor(ThemeChoice.EMERALD)
        )
    }

    @Test
    fun `orange gradient matches palette`() {
        assertEquals(
            listOf(Color(0xFF18120E), Color(0xFF2E2017)),
            colorsFor(ThemeChoice.ORANGE)
        )
    }

    @Test
    fun `system theme uses material colors`() {
        assertEquals(
            listOf(fallbackBackground, fallbackContainer),
            colorsFor(ThemeChoice.SYSTEM)
        )
    }
}
