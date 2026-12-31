package com.example.fitlog.ui.greeting

import androidx.compose.ui.graphics.Color
import com.example.fitlog.domain.model.ThemeChoice

/**
 * Цвета вертикального градиента экрана приветствия (сверху вниз) для активной темы.
 * Для системной темы используются цвета внешней [androidx.compose.material3.MaterialTheme].
 */
fun welcomeGradientColors(
    theme: ThemeChoice,
    systemBackground: Color,
    systemPrimaryContainer: Color
): List<Color> = when (theme) {
    ThemeChoice.DARK_PURPLE -> listOf(Color(0xFF120E1A), Color(0xFF241738))
    ThemeChoice.GRAPHITE -> listOf(Color(0xFF121316), Color(0xFF22252A))
    ThemeChoice.BLUE -> listOf(Color(0xFF0E1522), Color(0xFF182844))
    ThemeChoice.EMERALD -> listOf(Color(0xFF0D1915), Color(0xFF17332A))
    ThemeChoice.ORANGE -> listOf(Color(0xFF18120E), Color(0xFF2E2017))
    ThemeChoice.SYSTEM -> listOf(systemBackground, systemPrimaryContainer)
}
