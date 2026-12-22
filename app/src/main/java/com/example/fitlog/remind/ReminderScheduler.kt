package com.example.fitlog.remind

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.fitlog.data.settings.SettingsRepository
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class ReminderScheduler(
    private val context: Context,
    private val settingsRepository: SettingsRepository
) {

    fun schedule() {
        val settings = settingsRepository.settings.value
        if (!settings.notificationsEnabled) {
            cancel()
            return
        }

        val now = ZonedDateTime.now()
        val next = nextTrigger(now, settings.reminderHour, settings.reminderMinute)
        val delay = Duration.between(now, next).toMillis().coerceAtLeast(0L)

        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(TAG)
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
    }

    companion object {
        const val UNIQUE_NAME = "daily_workout_reminder"
        const val TAG = "workout_reminder"

        /** Ближайшее наступление [hour]:[minute] (сегодня или завтра). */
        fun nextTrigger(now: ZonedDateTime, hour: Int, minute: Int): ZonedDateTime {
            var next = now
                .withHour(hour)
                .withMinute(minute)
                .withSecond(0)
                .withNano(0)
            if (!next.isAfter(now)) next = next.plusDays(1)
            return next
        }
    }
}
