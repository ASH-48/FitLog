package com.example.fitlog.data.settings

import android.content.Context
import com.example.fitlog.domain.model.AppSettings
import com.example.fitlog.domain.model.CompletedEntriesMode
import com.example.fitlog.domain.model.DebtMode
import com.example.fitlog.domain.model.ExerciseOrderMode
import com.example.fitlog.domain.model.ScheduleMode
import com.example.fitlog.domain.model.ThemeChoice
import com.example.fitlog.domain.model.isWinterMonth
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Настройки приложения в SharedPreferences с реактивным StateFlow.
 */
class SettingsRepository(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun setDebtMode(mode: DebtMode) = update { it.copy(debtMode = mode) }

    fun setScheduleMode(mode: ScheduleMode) {
        update { current ->
            val trackingStart = if (
                current.scheduleMode == ScheduleMode.NONE && mode != ScheduleMode.NONE
            ) {
                LocalDate.now().toEpochDay()
            } else {
                current.planTrackingStartEpochDay
            }
            current.copy(scheduleMode = mode, planTrackingStartEpochDay = trackingStart)
        }
    }

    fun setTikTokPenaltyEnabled(enabled: Boolean) =
        update { it.copy(tiktokPenaltyEnabled = enabled) }

    fun setTikTokTargetExercise(exerciseId: Long) =
        update { it.copy(tiktokTargetExerciseId = exerciseId) }

    fun setTikTokRepsPerHour(reps: Int) =
        update { it.copy(tiktokRepsPerHour = reps.coerceAtLeast(0)) }

    fun setPlanFilledThroughEpochDay(epochDay: Long) =
        update { it.copy(planFilledThroughEpochDay = epochDay) }

    fun setTheme(theme: ThemeChoice) = update { it.copy(theme = theme) }

    fun setExerciseOrderMode(mode: ExerciseOrderMode) =
        update { it.copy(exerciseOrderMode = mode) }

    fun setCompletedEntriesMode(mode: CompletedEntriesMode) =
        update { it.copy(completedEntriesMode = mode) }

    fun setWinterMode(enabled: Boolean) =
        update { it.copy(winterMode = enabled) }

    fun setNotificationsEnabled(enabled: Boolean) =
        update { it.copy(notificationsEnabled = enabled) }

    fun setReminderTime(hour: Int, minute: Int) = update {
        it.copy(
            reminderHour = hour.coerceIn(0, 23),
            reminderMinute = minute.coerceIn(0, 59)
        )
    }

    fun setRemindOnRestDays(enabled: Boolean) =
        update { it.copy(remindOnRestDays = enabled) }

    fun setLastNotifiedUpdateVersion(version: String) =
        update { it.copy(lastNotifiedUpdateVersion = version) }

    fun setSkippedUpdateVersion(version: String) =
        update { it.copy(skippedUpdateVersion = version) }

    /** Сохраняет имя и необязательный возраст; пустое имя игнорируется. */
    fun setUserProfile(name: String, age: Int?) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        update { it.copy(userName = trimmed, userAge = age, isOnboardingCompleted = true) }
    }

    fun setCelebrationMarks(smallEpochDay: Long, bigEpochDay: Long) =
        update {
            it.copy(
                lastSmallCelebrationEpochDay = smallEpochDay,
                lastBigCelebrationEpochDay = bigEpochDay
            )
        }

    private fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        val editor = prefs.edit()
            .putString(KEY_DEBT_MODE, next.debtMode.name)
            .putString(KEY_SCHEDULE_MODE, next.scheduleMode.name)
            .putBoolean(KEY_TIKTOK_ENABLED, next.tiktokPenaltyEnabled)
            .putLong(KEY_TIKTOK_TARGET, next.tiktokTargetExerciseId)
            .putInt(KEY_TIKTOK_REPS, next.tiktokRepsPerHour)
            .putLong(KEY_TRACKING_START, next.planTrackingStartEpochDay)
            .putLong(KEY_PLAN_FILLED_THROUGH, next.planFilledThroughEpochDay)
            .putString(KEY_THEME, next.theme.name)
            .putString(KEY_EXERCISE_ORDER, next.exerciseOrderMode.name)
            .putString(KEY_COMPLETED_MODE, next.completedEntriesMode.name)
            .putBoolean(KEY_WINTER_MODE, next.winterMode)
            .putString(KEY_LAST_NOTIFIED_UPDATE, next.lastNotifiedUpdateVersion)
            .putString(KEY_SKIPPED_UPDATE, next.skippedUpdateVersion)
            .putBoolean(KEY_NOTIFICATIONS_ENABLED, next.notificationsEnabled)
            .putInt(KEY_REMINDER_HOUR, next.reminderHour)
            .putInt(KEY_REMINDER_MINUTE, next.reminderMinute)
            .putBoolean(KEY_REMIND_ON_REST_DAYS, next.remindOnRestDays)
            .putString(KEY_USER_NAME, next.userName)
            .putBoolean(KEY_ONBOARDING_COMPLETED, next.isOnboardingCompleted)
            .putLong(KEY_LAST_SMALL_CELEBRATION, next.lastSmallCelebrationEpochDay)
            .putLong(KEY_LAST_BIG_CELEBRATION, next.lastBigCelebrationEpochDay)
        if (next.userAge != null) {
            editor.putInt(KEY_USER_AGE, next.userAge)
        } else {
            editor.remove(KEY_USER_AGE)
        }
        editor.apply()
        _settings.value = next
    }

    private fun load(): AppSettings {
        val trackingStart = prefs.getLong(KEY_TRACKING_START, -1L).takeIf { it >= 0 }
            ?: LocalDate.now().toEpochDay().also { today ->
                prefs.edit().putLong(KEY_TRACKING_START, today).apply()
            }
        val userName = prefs.getString(KEY_USER_NAME, null).orEmpty()
        val userAge = prefs.getInt(KEY_USER_AGE, -1).takeIf { it > 0 }

        return AppSettings(
            debtMode = prefs.getString(KEY_DEBT_MODE, null)
                ?.let { runCatching { DebtMode.valueOf(it) }.getOrNull() }
                ?: DebtMode.ALL_TIME,
            scheduleMode = prefs.getString(KEY_SCHEDULE_MODE, null)
                ?.let { runCatching { ScheduleMode.valueOf(it) }.getOrNull() }
                ?: ScheduleMode.NONE,
            tiktokPenaltyEnabled = prefs.getBoolean(KEY_TIKTOK_ENABLED, false),
            tiktokTargetExerciseId = prefs.getLong(KEY_TIKTOK_TARGET, 5L),
            tiktokRepsPerHour = prefs.getInt(KEY_TIKTOK_REPS, 10),
            planTrackingStartEpochDay = trackingStart,
            // При обновлении ключа ещё нет: перепроверим все дни с начала
            // отслеживания, чтобы досоздать пропущенные планы вроде 29.12.
            planFilledThroughEpochDay = prefs.getLong(
                KEY_PLAN_FILLED_THROUGH,
                trackingStart - 1
            ),
            theme = prefs.getString(KEY_THEME, null)
                ?.let { runCatching { ThemeChoice.valueOf(it) }.getOrNull() }
                ?: ThemeChoice.SYSTEM,
            exerciseOrderMode = prefs.getString(KEY_EXERCISE_ORDER, null)
                ?.let { runCatching { ExerciseOrderMode.valueOf(it) }.getOrNull() }
                ?: ExerciseOrderMode.MANUAL,
            completedEntriesMode = prefs.getString(KEY_COMPLETED_MODE, null)
                ?.let { runCatching { CompletedEntriesMode.valueOf(it) }.getOrNull() }
                ?: CompletedEntriesMode.KEEP,
            winterMode = if (prefs.contains(KEY_WINTER_MODE)) {
                prefs.getBoolean(KEY_WINTER_MODE, false)
            } else {
                isWinterMonth(LocalDate.now())
            },
            lastNotifiedUpdateVersion = prefs.getString(KEY_LAST_NOTIFIED_UPDATE, null).orEmpty(),
            skippedUpdateVersion = prefs.getString(KEY_SKIPPED_UPDATE, null).orEmpty(),
            notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, false),
            reminderHour = prefs.getInt(KEY_REMINDER_HOUR, 19),
            reminderMinute = prefs.getInt(KEY_REMINDER_MINUTE, 0),
            remindOnRestDays = prefs.getBoolean(KEY_REMIND_ON_REST_DAYS, false),
            userName = userName,
            userAge = userAge,
            isOnboardingCompleted = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false) ||
                userName.isNotBlank(),
            lastSmallCelebrationEpochDay = prefs.getLong(KEY_LAST_SMALL_CELEBRATION, -1L),
            lastBigCelebrationEpochDay = prefs.getLong(KEY_LAST_BIG_CELEBRATION, -1L)
        )
    }

    companion object {
        private const val PREFS_NAME = "fitlog_settings"
        private const val KEY_DEBT_MODE = "debt_mode"
        private const val KEY_SCHEDULE_MODE = "schedule_mode"
        private const val KEY_TIKTOK_ENABLED = "tiktok_enabled"
        private const val KEY_TIKTOK_TARGET = "tiktok_target_exercise"
        private const val KEY_TIKTOK_REPS = "tiktok_reps_per_hour"
        private const val KEY_TRACKING_START = "plan_tracking_start"
        private const val KEY_PLAN_FILLED_THROUGH = "plan_filled_through"
        private const val KEY_THEME = "theme"
        private const val KEY_EXERCISE_ORDER = "exercise_order_mode"
        private const val KEY_COMPLETED_MODE = "completed_entries_mode"
        private const val KEY_WINTER_MODE = "winter_mode"
        private const val KEY_LAST_NOTIFIED_UPDATE = "last_notified_update_version"
        private const val KEY_SKIPPED_UPDATE = "skipped_update_version"
        private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_REMINDER_MINUTE = "reminder_minute"
        private const val KEY_REMIND_ON_REST_DAYS = "remind_on_rest_days"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_AGE = "user_age"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_LAST_SMALL_CELEBRATION = "last_small_celebration_day"
        private const val KEY_LAST_BIG_CELEBRATION = "last_big_celebration_day"
    }
}
