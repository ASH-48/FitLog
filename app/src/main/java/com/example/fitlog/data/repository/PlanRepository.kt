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
import com.example.fitlog.domain.model.effectiveDayPlan
import com.example.fitlog.domain.usage.TikTokUsageProvider
import com.example.fitlog.domain.usecase.CalculateTikTokPenaltyUseCase
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** С какого дня досоздавать пропущенные планы (включительно). */
internal fun planFillStartEpochDay(
    trackingStartEpochDay: Long,
    filledThroughEpochDay: Long,
    yesterdayEpochDay: Long,
    recheckYesterday: Boolean
): Long {
    val pendingFrom = maxOf(trackingStartEpochDay, filledThroughEpochDay + 1)
    if (!recheckYesterday) return pendingFrom
    return minOf(pendingFrom, maxOf(trackingStartEpochDay, yesterdayEpochDay))
}

class PlanRepository(
    private val database: AppDatabase,
    private val settingsRepository: SettingsRepository,
    private val calculatePenalty: CalculateTikTokPenaltyUseCase
) {

    private val fillMutex = Mutex()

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
        val day = PlanWeekDayEntity(dayOfWeek = dayOfWeek.value, isRestDay = isRestDay)
        database.withTransaction {
            val dao = database.planDao()
            if (dao.updateWeekDay(day) == 0) dao.insertWeekDayIfMissing(day)
        }
    }

    suspend fun upsertRule(scope: String, dayOfWeek: Int, exerciseId: Long, reps: Long) {
        val rule = PlanRuleEntity(
            scope = scope,
            dayOfWeek = dayOfWeek,
            exerciseId = exerciseId,
            reps = reps
        )
        database.withTransaction {
            val dao = database.planDao()
            if (dao.updateRule(rule) == 0) dao.insertRuleIfMissing(rule)
        }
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
     * Автосоздание записей 0/План за пропущенные дни.
     *
     * Обрабатываются все дни с начала отслеживания до вчера включительно,
     * которые ещё не были обработаны (водяной знак
     * [SettingsRepository.setPlanFilledThroughEpochDay]). Наличие записей в
     * более поздних днях больше не скрывает пропущенный день вроде 29.12.
     * Уже существующие записи дня не трогаются, поэтому удалённые вручную
     * записи не воскресают.
     *
     * @param recheckYesterday перепроверить вчерашний день (например, после
     *   смены настроек TikTok, чтобы добавить штраф к ещё не заполненному дню).
     */
    suspend fun fillMissedPlans(
        usageProvider: TikTokUsageProvider,
        recheckYesterday: Boolean = false
    ) = fillMutex.withLock {
        val settings = settingsRepository.settings.value
        val schedule = currentSchedule()
        val tiktokActive = settings.tiktokPenaltyEnabled && usageProvider.hasAccess()
        if (schedule.mode == ScheduleMode.NONE && !tiktokActive) return@withLock

        // Записи ссылаются на упражнения по FK; справочник мог ещё не загрузиться.
        if (database.exerciseDao().count() == 0) {
            Seed.populate(database.exerciseDao(), database.notificationPhraseDao())
        }
        val existingExerciseIds = database.exerciseDao().getExercises().map { it.id }.toSet()

        val yesterday = LocalDate.now().minusDays(1)
        val yesterdayEpochDay = yesterday.toEpochDay()
        val startEpochDay = planFillStartEpochDay(
            trackingStartEpochDay = settings.planTrackingStartEpochDay,
            filledThroughEpochDay = settings.planFilledThroughEpochDay,
            yesterdayEpochDay = yesterdayEpochDay,
            recheckYesterday = recheckYesterday
        )
        if (startEpochDay > yesterdayEpochDay) return@withLock

        val dates = generateSequence(LocalDate.ofEpochDay(startEpochDay)) { it.plusDays(1) }
            .takeWhile { !it.isAfter(yesterday) }
            .toList()

        val penalties: Map<LocalDate, Int> =
            if (tiktokActive) {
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
                val epochDay = date.toEpochDay()
                val penalty = penalties[date] ?: 0
                val dayPlan = effectiveDayPlan(
                    dayPlan = schedule.planFor(date),
                    tiktokPenalty = penalty,
                    tiktokTargetExerciseId = settings.tiktokTargetExerciseId
                )
                if (dayPlan.isEmpty()) continue

                val existingIds = database.entryDao()
                    .getForDay(epochDay)
                    .mapNotNull { it.exerciseId }
                    .toMutableSet()

                for (planned in dayPlan) {
                    if (
                        planned.exerciseId in existingIds ||
                        planned.exerciseId !in existingExerciseIds ||
                        planned.reps <= 0L
                    ) {
                        continue
                    }
                    val totalPlan = planned.reps

                    database.dayDao().insertIfMissing(DayEntity(epochDay = epochDay))
                    // Проверка (dayEpochDay, exerciseId) и вставка атомарны внутри
                    // транзакции: повторный/параллельный запуск не создаст дубль 0/План.
                    val inserted = database.entryDao().insertIfAbsentForDay(
                        EntryEntity(
                            dayEpochDay = epochDay,
                            exerciseId = planned.exerciseId,
                            rawLine = "0/$totalPlan",
                            done = 0L,
                            planned = totalPlan
                        )
                    )
                    if (inserted) existingIds.add(planned.exerciseId)
                }
            }
        }

        settingsRepository.setPlanFilledThroughEpochDay(
            maxOf(settings.planFilledThroughEpochDay, yesterdayEpochDay)
        )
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
