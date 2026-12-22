package com.example.fitlog.data.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import com.example.fitlog.domain.usage.TikTokUsage
import com.example.fitlog.domain.usage.TikTokUsageProvider
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Статистика экранного времени через UsageStatsManager.
 * Требует разрешения PACKAGE_USAGE_STATS (выдаётся в системных настройках).
 *
 * Время считается по событиям ACTIVITY_RESUMED/PAUSED/STOPPED, а не по
 * дневным бакетам queryUsageStats: бакеты привязаны к UTC и захватывают
 * соседние дни, из-за чего итог завышался.
 *
 * Активные экраны TikTok ведутся множеством `packageName/className`, поэтому
 * переключение ленты -> профиль -> комментарии не рвёт сессию.
 */
class ScreenTimeTracker(private val context: Context) : TikTokUsageProvider {

    private val cache = mutableMapOf<LocalDate, TikTokUsage>()

    override fun hasAccess(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return when (mode) {
            AppOpsManager.MODE_ALLOWED -> true
            AppOpsManager.MODE_DEFAULT -> context.checkCallingOrSelfPermission(
                android.Manifest.permission.PACKAGE_USAGE_STATS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            else -> false
        }
    }

    @Suppress("DEPRECATION")
    override suspend fun usageOn(date: LocalDate): TikTokUsage = withContext(Dispatchers.IO) {
        if (!hasAccess()) return@withContext TikTokUsage(minutes = 0)
        cache[date]?.let { return@withContext it }

        val zone = ZoneId.systemDefault()
        val windowStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val windowEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        // Запас, чтобы поймать сессию, начавшуюся до полуночи.
        val queryStart = windowStart - QUERY_BUFFER_MILLIS

        val manager = context.getSystemService(UsageStatsManager::class.java)
            ?: return@withContext TikTokUsage(minutes = 0)
        val usageEvents = manager.queryEvents(queryStart, windowEnd)
            ?: return@withContext TikTokUsage(minutes = 0)

        val events = mutableListOf<AppUsageEvent>()
        val event = UsageEvents.Event()
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            val kind = when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED,
                UsageEvents.Event.MOVE_TO_FOREGROUND -> AppUsageEvent.Kind.RESUMED

                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED,
                UsageEvents.Event.MOVE_TO_BACKGROUND -> AppUsageEvent.Kind.PAUSED

                UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                UsageEvents.Event.KEYGUARD_SHOWN -> AppUsageEvent.Kind.SCREEN_OFF

                else -> null
            } ?: continue

            events += AppUsageEvent(
                timestampMillis = event.timeStamp,
                packageName = event.packageName.orEmpty(),
                className = event.className.orEmpty(),
                kind = kind
            )
        }

        val stats = TikTokSessionCalculator.calculate(
            events = events,
            windowStart = windowStart,
            windowEnd = windowEnd
        )
        TikTokUsage(
            minutes = stats.minutes,
            packages = stats.packages,
            sessionCount = stats.sessionCount
        ).also { cache[date] = it }
    }

    companion object {
        private const val QUERY_BUFFER_MILLIS = 6 * 3600_000L
    }
}
