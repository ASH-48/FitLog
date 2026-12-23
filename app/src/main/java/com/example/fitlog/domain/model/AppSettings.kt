package com.example.fitlog.domain.model

import java.time.LocalDate

/** Репозиторий для проверки обновлений по умолчанию. */
const val DEFAULT_GITHUB_OWNER = "ASH-48"
const val DEFAULT_GITHUB_REPO_NAME = "FitLog"
const val DEFAULT_GITHUB_REPO = "ASH-48/FitLog"

data class AppSettings(
    val debtMode: DebtMode = DebtMode.ALL_TIME,
    val scheduleMode: ScheduleMode = ScheduleMode.NONE,
    val tiktokPenaltyEnabled: Boolean = false,
    val tiktokTargetExerciseId: Long = 5L,
    val tiktokRepsPerHour: Int = 10,
    /** С какого дня начинать автосоздание пропущенных планов. */
    val planTrackingStartEpochDay: Long = LocalDate.now().toEpochDay(),
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val notificationsEnabled: Boolean = false,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0,
    val remindOnRestDays: Boolean = false,
    val exerciseOrderMode: ExerciseOrderMode = ExerciseOrderMode.MANUAL,
    val completedEntriesMode: CompletedEntriesMode = CompletedEntriesMode.KEEP,
    val lastUpdateCheckMillis: Long = 0L
)
