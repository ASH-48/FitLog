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
    /** Последний день, по который пропущенные планы уже обработаны. */
    val planFilledThroughEpochDay: Long = planTrackingStartEpochDay - 1,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val notificationsEnabled: Boolean = false,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0,
    val remindOnRestDays: Boolean = false,
    val exerciseOrderMode: ExerciseOrderMode = ExerciseOrderMode.MANUAL,
    val completedEntriesMode: CompletedEntriesMode = CompletedEntriesMode.KEEP,
    /** Снегопад и снежные шапки; по умолчанию включается в декабре–феврале. */
    val winterMode: Boolean = isWinterMonth(LocalDate.now()),
    /** Версия, о которой уже отправляли push, чтобы не дублировать уведомление. */
    val lastNotifiedUpdateVersion: String = "",
    /** Версия, которую пользователь пропустил кнопкой «Пропустить». */
    val skippedUpdateVersion: String = "",
    /** Имя пользователя для приветствий; пустое — онбординг ещё не пройден. */
    val userName: String = "",
    val userAge: Int? = null,
    val isOnboardingCompleted: Boolean = false,
    /** День (epochDay), в который уже показан малый/большой салют. */
    val lastSmallCelebrationEpochDay: Long = -1L,
    val lastBigCelebrationEpochDay: Long = -1L
)

fun isWinterMonth(date: LocalDate): Boolean =
    date.monthValue == 12 || date.monthValue == 1 || date.monthValue == 2
