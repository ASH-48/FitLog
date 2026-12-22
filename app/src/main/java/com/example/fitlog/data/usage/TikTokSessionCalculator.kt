package com.example.fitlog.data.usage

/** Упрощённое событие использования приложения (не зависит от Android API). */
data class AppUsageEvent(
    val timestampMillis: Long,
    val packageName: String,
    val className: String,
    val kind: Kind
) {
    enum class Kind { RESUMED, PAUSED, SCREEN_OFF }
}

data class TikTokSessionStats(
    val foregroundMillis: Long = 0L,
    val sessionCount: Int = 0,
    val packages: Set<String> = emptySet()
) {
    val minutes: Long get() = foregroundMillis / 60_000L
}

/**
 * TikTok может быть установлен как основной пакет, go/lite-версия или клон,
 * поэтому пакеты ищем по подстроке, а не по фиксированному списку.
 */
fun isTikTokPackage(packageName: String): Boolean =
    packageName.contains("musically", ignoreCase = true) ||
        packageName.contains("trill", ignoreCase = true) ||
        packageName.contains("tiktok", ignoreCase = true)

/**
 * Считает суммарное время на экране TikTok по потоку событий UsageEvents.
 *
 * Активные экраны ведутся множеством `packageName/className`: переключение
 * ленты -> профиль -> комментарии не закрывает сессию, пока хоть один экран
 * TikTok активен. Каждая сессия обрезается границами [windowStart, windowEnd].
 */
object TikTokSessionCalculator {

    fun calculate(
        events: List<AppUsageEvent>,
        windowStart: Long,
        windowEnd: Long,
        packageMatcher: (String) -> Boolean = ::isTikTokPackage
    ): TikTokSessionStats {
        if (windowEnd <= windowStart) return TikTokSessionStats()

        var totalMillis = 0L
        var sessionCount = 0
        var sessionStart: Long? = null
        val activeScreens = mutableSetOf<String>()
        val foundPackages = mutableSetOf<String>()

        fun closeSession(at: Long) {
            val start = sessionStart ?: return
            val clampedStart = maxOf(start, windowStart)
            val clampedEnd = minOf(at, windowEnd)
            if (clampedEnd > clampedStart) {
                totalMillis += clampedEnd - clampedStart
                sessionCount++
            }
            sessionStart = null
        }

        events.sortedBy { it.timestampMillis }.forEach { event ->
            when (event.kind) {
                AppUsageEvent.Kind.SCREEN_OFF -> {
                    // Экран погас прямо во время просмотра.
                    if (activeScreens.isNotEmpty() || sessionStart != null) {
                        closeSession(event.timestampMillis)
                        activeScreens.clear()
                    }
                }

                AppUsageEvent.Kind.RESUMED -> {
                    if (!packageMatcher(event.packageName)) return@forEach
                    foundPackages += event.packageName
                    if (activeScreens.isEmpty()) {
                        sessionStart = event.timestampMillis
                    }
                    activeScreens += screenKey(event)
                }

                AppUsageEvent.Kind.PAUSED -> {
                    if (!packageMatcher(event.packageName)) return@forEach
                    foundPackages += event.packageName
                    activeScreens -= screenKey(event)
                    if (activeScreens.isEmpty()) {
                        closeSession(event.timestampMillis)
                    }
                }
            }
        }

        // Сессия, открытая на конец окна, закрывается полуночью.
        closeSession(windowEnd)

        return TikTokSessionStats(
            foregroundMillis = totalMillis,
            sessionCount = sessionCount,
            packages = foundPackages
        )
    }

    private fun screenKey(event: AppUsageEvent): String =
        "${event.packageName}/${event.className}"
}
