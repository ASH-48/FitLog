package com.example.fitlog.remind

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.fitlog.FitLogApplication

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as FitLogApplication).container

        try {
            val content = container.reminderContentFactory.create(
                usageProvider = container.screenTimeTracker
            )
            if (content != null) {
                container.reminderNotifier.notifyReminder(content)
            }
        } catch (_: Exception) {
            // Не роняем цепочку ежедневных напоминаний.
        } finally {
            if (container.settingsRepository.settings.value.notificationsEnabled) {
                container.reminderScheduler.schedule()
            }
        }

        return Result.success()
    }
}
