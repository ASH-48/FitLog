package com.example.fitlog.domain.usage

import java.time.LocalDate

/** Итог использования TikTok за день. */
data class TikTokUsage(
    val minutes: Long,
    val packages: Set<String> = emptySet(),
    val sessionCount: Int = 0
)

/** Источник статистики экранного времени (Android: UsageStatsManager). */
interface TikTokUsageProvider {
    fun hasAccess(): Boolean

    /** Время TikTok за календарный день. Пустой результат, если нет доступа. */
    suspend fun usageOn(date: LocalDate): TikTokUsage
}
