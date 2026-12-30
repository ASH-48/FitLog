package com.example.fitlog.remind

import com.example.fitlog.data.repository.NotificationRepository
import com.example.fitlog.data.repository.PlanRepository
import com.example.fitlog.data.repository.WorkoutRepository
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import com.example.fitlog.domain.reminder.ReminderContent
import com.example.fitlog.domain.reminder.ReminderPhraseRenderer
import com.example.fitlog.domain.usage.TikTokUsageProvider
import com.example.fitlog.domain.usecase.CalculateDebtUseCase
import com.example.fitlog.domain.usecase.CalculateTikTokPenaltyUseCase
import com.example.fitlog.domain.usecase.toDebtEntry
import com.example.fitlog.ui.common.formatValueWithUnit
import java.time.LocalDate
import kotlinx.coroutines.flow.first

data class RemainingExercise(
    val name: String,
    val remaining: Long,
    val unit: ExerciseUnit,
    val timeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS
)

/**
 * Собирает текст ежедневного напоминания: случайная активная фраза,
 * подстановка сегодняшнего плана и текущего долга.
 */
class ReminderContentFactory(
    private val workoutRepository: WorkoutRepository,
    private val planRepository: PlanRepository,
    private val settingsRepository: SettingsRepository,
    private val calculateDebt: CalculateDebtUseCase,
    private val calculatePenalty: CalculateTikTokPenaltyUseCase,
    private val notificationRepository: NotificationRepository
) {

    suspend fun create(
        usageProvider: TikTokUsageProvider,
        date: LocalDate = LocalDate.now(),
        force: Boolean = false
    ): ReminderContent? {
        val settings = settingsRepository.settings.value
        val entries = workoutRepository.entries.first()
        val exercises = workoutRepository.exercises.first().filter { !it.isArchived }
        val schedule = planRepository.currentSchedule()

        val hasAccess = usageProvider.hasAccess()
        val tiktokMinutes = if (settings.tiktokPenaltyEnabled && hasAccess) {
            usageProvider.usageOn(date.minusDays(1)).minutes
        } else {
            0L
        }
        val penalty = calculatePenalty(tiktokMinutes, settings.tiktokRepsPerHour)

        val todayEntries = entries.filter { it.dayEpochDay == date.toEpochDay() }
        val schedulePlan = schedule.planFor(date)

        val remaining = exercises.mapNotNull { exercise ->
            val dayEntries = todayEntries.filter { it.exerciseId == exercise.id }
            val explicitPlan = dayEntries
                .mapNotNull { it.planned }
                .takeIf { it.isNotEmpty() }
                ?.sum()
            val scheduledPlan = schedulePlan
                .firstOrNull { it.exerciseId == exercise.id }
                ?.reps
            val extraPenalty = if (settings.tiktokTargetExerciseId == exercise.id) {
                penalty.toLong()
            } else {
                0L
            }

            val planned = when {
                explicitPlan != null -> explicitPlan
                scheduledPlan != null -> scheduledPlan + extraPenalty
                extraPenalty > 0L -> extraPenalty
                else -> null
            } ?: return@mapNotNull null

            val done = dayEntries.sumOf { it.done ?: 0L }
            val left = (planned - done).coerceAtLeast(0L)
            if (left == 0L) {
                null
            } else {
                RemainingExercise(
                    name = exercise.name,
                    remaining = left,
                    unit = exercise.unit,
                    timeFormat = exercise.timeFormat
                )
            }
        }

        val debtResult = calculateDebt(
            entries = entries.map { it.toDebtEntry() },
            mode = settings.debtMode,
            until = date
        )
        val debts = exercises.mapNotNull { exercise ->
            val debt = debtResult.byExercise[exercise.id] ?: 0L
            if (debt > 0L) {
                RemainingExercise(
                    name = exercise.name,
                    remaining = debt,
                    unit = exercise.unit,
                    timeFormat = exercise.timeFormat
                )
            } else {
                null
            }
        }

        if (!force) {
            if (remaining.isEmpty() && debts.isEmpty()) return null
            if (schedule.isRestDay(date) && debts.isEmpty() && !settings.remindOnRestDays) {
                return null
            }
        }

        val phrase = notificationRepository.enabledPhrases().randomOrNull()?.text
            ?: "Пора тренироваться!"

        return ReminderPhraseRenderer.render(
            phrase = phrase,
            planText = remaining.asText().ifBlank { null },
            debtText = debts.asText().ifBlank { null }
        )
    }
}

private fun List<RemainingExercise>.asText(): String =
    joinToString(", ") {
        "${it.name} ${formatValueWithUnit(it.remaining, it.unit, it.timeFormat)}"
    }
