package com.example.fitlog.remind

import com.example.fitlog.data.repository.NotificationRepository
import com.example.fitlog.data.repository.PlanRepository
import com.example.fitlog.data.repository.WorkoutRepository
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.domain.model.ExerciseUnit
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
    val remaining: Int,
    val unit: ExerciseUnit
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
                penalty
            } else {
                0
            }

            val planned = when {
                explicitPlan != null -> explicitPlan
                scheduledPlan != null -> scheduledPlan + extraPenalty
                extraPenalty > 0 -> extraPenalty
                else -> null
            } ?: return@mapNotNull null

            val done = dayEntries.sumOf { it.done ?: 0 }
            val left = (planned - done).coerceAtLeast(0)
            if (left == 0) {
                null
            } else {
                RemainingExercise(exercise.name, left, exercise.unit)
            }
        }

        val debtResult = calculateDebt(
            entries = entries.map { it.toDebtEntry() },
            mode = settings.debtMode,
            until = date
        )
        val debts = exercises.mapNotNull { exercise ->
            val debt = debtResult.byExercise[exercise.id] ?: 0
            if (debt > 0) RemainingExercise(exercise.name, debt, exercise.unit) else null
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
    joinToString(", ") { "${it.name} ${formatValueWithUnit(it.remaining, it.unit)}" }
