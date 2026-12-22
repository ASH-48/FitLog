package com.example.fitlog.ui.today

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlog.data.repository.PlanRepository
import com.example.fitlog.data.repository.WorkoutRepository
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.domain.model.DebtMode
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.usage.TikTokUsageProvider
import com.example.fitlog.domain.usecase.CalculateDebtUseCase
import com.example.fitlog.domain.usecase.CalculateTikTokPenaltyUseCase
import com.example.fitlog.domain.usecase.toDebtEntry
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PlanSource { NONE, ENTRY, SCHEDULE, TIKTOK }

data class TodayExerciseUi(
    val exercise: Exercise,
    val done: Int,
    val planned: Int?,
    val planSource: PlanSource,
    val debt: Int,
    val tiktokMinutes: Long,
    val tiktokPenalty: Int,
    val tiktokHasAccess: Boolean,
    val isTiktokTarget: Boolean
)

data class TodayUiState(
    val date: LocalDate = LocalDate.now(),
    val exercises: List<TodayExerciseUi> = emptyList(),
    val debtMode: DebtMode = DebtMode.ALL_TIME,
    val isRestDay: Boolean = false,
    val tiktokEnabled: Boolean = false,
    val isLoading: Boolean = true
)

data class StopwatchKey(val epochDay: Long, val exerciseId: Long)

data class StopwatchState(
    val startedAtElapsedMillis: Long? = null,
    val accumulatedMillis: Long = 0L,
    /** Сколько миллисекунд уже засчитано в прогресс дня. */
    val creditedMillis: Long = 0L
) {
    val isRunning: Boolean get() = startedAtElapsedMillis != null

    fun elapsedMillis(nowElapsedMillis: Long): Long =
        accumulatedMillis +
            (startedAtElapsedMillis?.let { (nowElapsedMillis - it).coerceAtLeast(0L) } ?: 0L)
}

class TodayViewModel(
    private val repository: WorkoutRepository,
    private val planRepository: PlanRepository,
    private val settingsRepository: SettingsRepository,
    private val calculateDebt: CalculateDebtUseCase,
    private val usageProvider: TikTokUsageProvider,
    private val calculatePenalty: CalculateTikTokPenaltyUseCase
) : ViewModel() {

    private val selectedDate = MutableStateFlow(LocalDate.now())

    private val _stopwatches = MutableStateFlow<Map<StopwatchKey, StopwatchState>>(emptyMap())
    val stopwatches: StateFlow<Map<StopwatchKey, StopwatchState>> = _stopwatches.asStateFlow()

    val uiState: StateFlow<TodayUiState> = combine(
        selectedDate,
        repository.entries,
        repository.exercises,
        planRepository.schedule,
        settingsRepository.settings
    ) { date, entries, exercises, schedule, settings ->
        val epochDay = date.toEpochDay()
        val debtResult = calculateDebt(
            entries = entries.map { it.toDebtEntry() },
            mode = settings.debtMode,
            until = date
        )

        val hasAccess = usageProvider.hasAccess()
        val tiktokMinutes = if (settings.tiktokPenaltyEnabled && hasAccess) {
            usageProvider.usageOn(date.minusDays(1)).minutes
        } else {
            0L
        }
        val tiktokPenalty = calculatePenalty(tiktokMinutes, settings.tiktokRepsPerHour)
        val scheduledPlan = schedule.planFor(date)

        TodayUiState(
            date = date,
            debtMode = settings.debtMode,
            isRestDay = schedule.isRestDay(date),
            tiktokEnabled = settings.tiktokPenaltyEnabled,
            exercises = exercises
                .filter { !it.isArchived }
                .map { exercise ->
                    val dayEntries = entries.filter {
                        it.dayEpochDay == epochDay && it.exerciseId == exercise.id
                    }
                    val explicitPlan = dayEntries
                        .mapNotNull { it.planned }
                        .takeIf { it.isNotEmpty() }
                        ?.sum()
                    val scheduled = scheduledPlan
                        .firstOrNull { it.exerciseId == exercise.id }
                        ?.reps
                    val penalty = if (settings.tiktokTargetExerciseId == exercise.id) {
                        tiktokPenalty
                    } else {
                        0
                    }

                    val planned = when {
                        explicitPlan != null -> explicitPlan
                        scheduled != null -> scheduled + penalty
                        penalty > 0 -> penalty
                        else -> null
                    }

                    TodayExerciseUi(
                        exercise = exercise,
                        done = dayEntries.sumOf { it.done ?: 0 },
                        planned = planned,
                        planSource = when {
                            explicitPlan != null -> PlanSource.ENTRY
                            scheduled != null -> PlanSource.SCHEDULE
                            penalty > 0 -> PlanSource.TIKTOK
                            else -> PlanSource.NONE
                        },
                        debt = debtResult.byExercise[exercise.id] ?: 0,
                        tiktokMinutes = if (settings.tiktokTargetExerciseId == exercise.id) {
                            tiktokMinutes
                        } else {
                            0L
                        },
                        tiktokPenalty = penalty,
                        tiktokHasAccess = hasAccess,
                        isTiktokTarget = settings.tiktokTargetExerciseId == exercise.id
                    )
                },
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState()
    )

    fun previousDay() {
        selectedDate.update { it.minusDays(1) }
    }

    fun nextDay() {
        selectedDate.update { it.plusDays(1) }
    }

    fun goToToday() {
        selectedDate.value = LocalDate.now()
    }

    fun addReps(exerciseId: Long, delta: Int) {
        val planned = uiState.value.exercises
            .firstOrNull { it.exercise.id == exerciseId }
            ?.planned
        viewModelScope.launch {
            repository.addReps(
                epochDay = selectedDate.value.toEpochDay(),
                exerciseId = exerciseId,
                delta = delta,
                plannedIfMissing = planned
            )
        }
    }

    fun setValues(exerciseId: Long, done: Int, planned: Int?) {
        resetStopwatch(selectedDate.value.toEpochDay(), exerciseId)
        viewModelScope.launch {
            repository.setEntryValues(
                epochDay = selectedDate.value.toEpochDay(),
                exerciseId = exerciseId,
                done = done,
                planned = planned
            )
        }
    }

    fun reorderExercises(orderedIds: List<Long>) {
        viewModelScope.launch {
            repository.reorderExercises(orderedIds)
        }
    }

    // ------------------------------------------------------------ секундомер

    /**
     * Старт/пауза. При паузе набежавшая дельта сразу засчитывается в прогресс дня
     * (секунды или минуты), но циферблат не обнуляется: при следующем старте
     * добавится только новая дельта.
     */
    fun toggleStopwatch(epochDay: Long, exerciseId: Long, unit: ExerciseUnit) {
        val key = StopwatchKey(epochDay, exerciseId)
        val now = SystemClock.elapsedRealtime()
        val current = _stopwatches.value[key] ?: StopwatchState()

        if (current.isRunning) {
            val elapsed = current.elapsedMillis(now)
            val delta = calculateDelta(elapsed, current.creditedMillis, unit)
            val credited = current.creditedMillis + delta * unitMillis(unit)

            _stopwatches.update {
                it + (key to current.copy(
                    accumulatedMillis = elapsed,
                    startedAtElapsedMillis = null,
                    creditedMillis = credited
                ))
            }

            if (delta > 0) {
                val planned = uiState.value.exercises
                    .firstOrNull { it.exercise.id == exerciseId }
                    ?.planned
                viewModelScope.launch {
                    repository.addReps(epochDay, exerciseId, delta, planned)
                }
            }
        } else {
            _stopwatches.update {
                it + (key to current.copy(startedAtElapsedMillis = now))
            }
        }
    }

    /** Обнуляет циферблат; уже записанный в БД прогресс не трогается. */
    fun resetStopwatch(epochDay: Long, exerciseId: Long) {
        _stopwatches.update { it - StopwatchKey(epochDay, exerciseId) }
    }

    private fun calculateDelta(
        elapsedMillis: Long,
        creditedMillis: Long,
        unit: ExerciseUnit
    ): Int = when (unit) {
        ExerciseUnit.SECONDS ->
            ((elapsedMillis / 1_000) - (creditedMillis / 1_000)).toInt().coerceAtLeast(0)

        ExerciseUnit.MINUTES ->
            ((elapsedMillis / 60_000) - (creditedMillis / 60_000)).toInt().coerceAtLeast(0)

        else -> 0
    }

    private fun unitMillis(unit: ExerciseUnit): Long = when (unit) {
        ExerciseUnit.SECONDS -> 1_000L
        ExerciseUnit.MINUTES -> 60_000L
        else -> 0L
    }
}
