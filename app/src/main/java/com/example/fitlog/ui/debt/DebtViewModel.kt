package com.example.fitlog.ui.debt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlog.data.repository.WorkoutRepository
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.domain.model.DebtMode
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import com.example.fitlog.domain.usecase.CalculateDebtUseCase
import com.example.fitlog.domain.usecase.DebtEvent
import com.example.fitlog.domain.usecase.toDebtEntry
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ExerciseDebtUi(
    val exerciseId: Long,
    val name: String,
    val unit: ExerciseUnit,
    val debt: Long,
    val timeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS
)

data class DebtUiState(
    val debts: List<ExerciseDebtUi> = emptyList(),
    val total: Long = 0L,
    val totalsByUnit: Map<ExerciseUnit, Long> = emptyMap(),
    val totalTimeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS,
    val history: Map<Long, List<DebtEvent>> = emptyMap(),
    val debtMode: DebtMode = DebtMode.ALL_TIME,
    val winterMode: Boolean = false,
    val isLoading: Boolean = true
)

class DebtViewModel(
    private val repository: WorkoutRepository,
    settingsRepository: SettingsRepository,
    private val calculateDebt: CalculateDebtUseCase
) : ViewModel() {

    val uiState: StateFlow<DebtUiState> = combine(
        repository.entries,
        repository.exercises,
        settingsRepository.settings
    ) { entries, exercises, settings ->
        val result = calculateDebt(
            entries = entries.map { it.toDebtEntry() },
            mode = settings.debtMode,
            until = LocalDate.now()
        )
        DebtUiState(
            debts = exercises.map { exercise ->
                ExerciseDebtUi(
                    exerciseId = exercise.id,
                    name = exercise.name,
                    unit = exercise.unit,
                    debt = result.byExercise[exercise.id] ?: 0L,
                    timeFormat = exercise.timeFormat
                )
            },
            total = result.total,
            totalsByUnit = exercises
                .map { exercise -> exercise.unit to (result.byExercise[exercise.id] ?: 0L) }
                .filter { (_, debt) -> debt != 0L }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, debts) -> debts.sum() },
            totalTimeFormat = if (
                exercises.any {
                    it.unit == ExerciseUnit.TIME && it.timeFormat == TimeFormat.WITH_MILLIS
                }
            ) {
                TimeFormat.WITH_MILLIS
            } else {
                TimeFormat.MINUTES_SECONDS
            },
            history = result.history,
            debtMode = settings.debtMode,
            winterMode = settings.winterMode,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DebtUiState()
    )
}
