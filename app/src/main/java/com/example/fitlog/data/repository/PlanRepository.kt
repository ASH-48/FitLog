package com.example.fitlog.data.repository

import androidx.room.withTransaction
import com.example.fitlog.data.local.AppDatabase
import com.example.fitlog.data.local.Seed
import com.example.fitlog.data.local.entity.DayEntity
import com.example.fitlog.data.local.entity.EntryEntity
import com.example.fitlog.data.local.entity.PlanRuleEntity
import com.example.fitlog.data.local.entity.PlanWeekDayEntity
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.domain.model.DayPlan
import com.example.fitlog.domain.model.PlanSchedule
import com.example.fitlog.domain.model.PlanScope
import com.example.fitlog.domain.model.PlannedExercise
import com.example.fitlog.domain.model.ScheduleMode
import com.example.fitlog.domain.usage.TikTokUsageProvider
import com.example.fitlog.domain.usecase.CalculateTikTokPenaltyUseCase
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class PlanRepository(
    private val database: AppDatabase,
    private val settingsRepository: SettingsRepository,
    private val calculatePenalty: CalculateTikTokPenaltyUseCase
) {

    val schedule: Flow<PlanSchedule> = combine(
        database.planDao().observeRules(),
        database.planDao().observeWeekDays(),
        settingsRepository.settings
    ) { rules, weekDays, settings ->
        buildSchedule(settings.scheduleMode, rules, weekDays)
    }

    suspend fun currentSchedule(): PlanSchedule = buildSchedule(
        settingsRepository.settings.value.scheduleMode,
        database.planDao().getRules(),
        database.planDao().getWeekDays()
    )

    suspend fun setRestDay(dayOfWeek: DayOfWeek, isRestDay: Boolean) {
        database.planDao().upsertWeekDay(
            PlanWeekDayEntity(dayOfWeek = dayOfWeek.value, isRestDay = isRestDay)
        )
    }

    suspend fun upsertRule(scope: String, dayOfWeek: Int, exerciseId: Long, reps: Int) {
        database.planDao().upsertRule(
            PlanRuleEntity(
                scope = scope,
                dayOfWeek = dayOfWeek,
                exerciseId = exerciseId,
                reps = reps
            )
        )
    }

    suspend fun deleteRule(scope: String, dayOfWeek: Int, exerciseId: Long) {
        database.planDao().deleteRule(scope, dayOfWeek, exerciseId)
    }

    suspend fun clearDailyPlan() {
        database.planDao().clearDay(PlanScope.DAILY, 0)
    }

    suspend fun clearWeeklyDay(dayOfWeek: Int) {
        database.planDao().clearDay(PlanScope.WEEKLY, dayOfWeek)
    }

    suspend fun clearWeeklyPlan() {
        DayOfWeek.values().forEach { day ->
            database.planDao().clearDay(PlanScope.WEEKLY, day.value)
        }
    }

    /**
     * Автосоздание записей 0/План за пропущенные дни:
     * от последней записи (или начала отслеживания) до вчера включительно.
     */
    suspend fun fillMissedPlans(usageProvider: TikTokUsageProvider) {
        val settings = settingsRepository.settings.value
        val schedule = currentSchedule()
        if (schedule.mode == ScheduleMode.NONE) return

        // Записи ссылаются на упражнения по FK; справочник мог ещё не загрузиться.
        if (database.exerciseDao().count() == 0) {
            Seed.populate(database.exerciseDao(), database.notificationPhraseDao())
        }

        val yesterday = LocalDate.now().minusDays(1)
        val lastEntryDay = database.entryDao().maxDayEpochDay()
        val startEpochDay = maxOf(
            settings.planTrackingStartEpochDay,
            (lastEntryDay ?: (settings.planTrackingStartEpochDay - 1)) + 1
        )
        if (startEpochDay > yesterday.toEpochDay()) return

        val dates = generateSequence(LocalDate.ofEpochDay(startEpochDay)) { it.plusDays(1) }
            .takeWhile { !it.isAfter(yesterday) }
            .toList()

        val penalties: Map<LocalDate, Int> =
            if (settings.tiktokPenaltyEnabled && usageProvider.hasAccess()) {
                dates.associateWith { date ->
                    calculatePenalty(
                        usageProvider.usageOn(date.minusDays(1)).minutes,
                        settings.tiktokRepsPerHour
                    )
                }
            } else {
                emptyMap()
            }

        database.withTransaction {
            for (date in dates) {
                val dayPlan = schedule.planFor(date)
                if (dayPlan.isEmpty()) continue

                val epochDay = date.toEpochDay()
                val existingIds = database.entryDao()
                    .getForDay(epochDay)
                    .mapNotNull { it.exerciseId }
                    .toSet()

                for (planned in dayPlan) {
                    if (planned.exerciseId in existingIds || planned.reps <= 0) continue

                    val penalty = if (planned.exerciseId == settings.tiktokTargetExerciseId) {
                        penalties[date] ?: 0
                    } else {
                        0
                    }
                    val totalPlan = planned.reps + penalty

                    database.dayDao().insertIfMissing(DayEntity(epochDay = epochDay))
                    database.entryDao().insert(
                        EntryEntity(
                            dayEpochDay = epochDay,
                            exerciseId = planned.exerciseId,
                            rawLine = "0/$totalPlan",
                            done = 0,
                            planned = totalPlan
                        )
                    )
                }
            }
        }
    }

    companion object {
        private fun buildSchedule(
            mode: ScheduleMode,
            rules: List<PlanRuleEntity>,
            weekDays: List<PlanWeekDayEntity>
        ): PlanSchedule {
            val daily = rules
                .filter { it.scope == PlanScope.DAILY }
                .map { PlannedExercise(it.exerciseId, it.reps) }

            val weekly = DayOfWeek.values().associateWith { dayOfWeek ->
                DayPlan(
                    dayOfWeek = dayOfWeek,
                    isRestDay = weekDays
                        .firstOrNull { it.dayOfWeek == dayOfWeek.value }
                        ?.isRestDay == true,
                    exercises = rules
                        .filter { it.scope == PlanScope.WEEKLY && it.dayOfWeek == dayOfWeek.value }
                        .map { PlannedExercise(it.exerciseId, it.reps) }
                )
            }

            return PlanSchedule(mode = mode, daily = daily, weekly = weekly)
        }
    }
}
