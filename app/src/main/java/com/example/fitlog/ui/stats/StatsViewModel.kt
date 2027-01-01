package com.example.fitlog.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlog.data.repository.WorkoutRepository
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.domain.model.Exercise
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Упражнение с личным рекордом за период. */
data class ExerciseRecordUi(
    val exercise: Exercise,
    val record: ExerciseRecord
)

data class StatsUiState(
    val period: StatsPeriod = StatsPeriod.MONTH,
    val chartExerciseId: Long? = null,
    /** Активные упражнения, отсортированные по sortOrder. */
    val exercises: List<Exercise> = emptyList(),
    val bestDay: DayActivity? = null,
    val activeDays: Int = 0,
    val streakDays: Int = 0,
    val chartDays: List<DayValue> = emptyList(),
    val records: List<ExerciseRecordUi> = emptyList(),
    val periodLabel: String = "",
    val showPeriodNavigation: Boolean = true,
    val canGoNextPeriod: Boolean = false,
    val winterMode: Boolean = false,
    val isLoading: Boolean = true
)

private data class StatsControls(
    val period: StatsPeriod = StatsPeriod.MONTH,
    val chartExerciseId: Long? = null,
    /** Любой день выбранного календарного периода. */
    val anchorDate: LocalDate = LocalDate.now()
)

class StatsViewModel(
    private val repository: WorkoutRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val controls = MutableStateFlow(StatsControls())

    fun setPeriod(period: StatsPeriod) {
        // При смене периода возвращаемся к текущему календарному периоду.
        controls.update {
            it.copy(period = period, anchorDate = LocalDate.now())
        }
    }

    /** null — «Все упражнения». */
    fun setChartExercise(exerciseId: Long?) {
        controls.update { it.copy(chartExerciseId = exerciseId) }
    }

    fun goToPreviousPeriod() = shiftPeriod(direction = -1)

    fun goToNextPeriod() = shiftPeriod(direction = +1)

    private fun shiftPeriod(direction: Int) {
        val today = LocalDate.now()
        controls.update { current ->
            if (current.period == StatsPeriod.ALL) return@update current
            val range = periodRange(current.period, current.anchorDate, today)
            if (direction > 0 && !range.canGoNext) return@update current
            current.copy(
                anchorDate = shiftPeriodAnchor(current.period, current.anchorDate, direction)
            )
        }
    }

    val uiState: StateFlow<StatsUiState> = combine(
        repository.entries,
        repository.exercises,
        settingsRepository.settings,
        controls
    ) { entries, exercises, settings, controls ->
        val today = LocalDate.now()
        val todayEpochDay = today.toEpochDay()
        val range = periodRange(controls.period, controls.anchorDate, today)
        val start = range.startEpochDay
        val end = range.endEpochDay

        val activeExercises = exercises
            .filter { !it.isArchived }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))

        val inPeriod = entries.filter { entry ->
            (start == null || entry.dayEpochDay >= start) &&
                entry.dayEpochDay <= end
        }

        val activities = dayActivities(inPeriod).values
        val activeDays = activeDaySet(inPeriod)
        val upToToday = entries.filter { it.dayEpochDay <= todayEpochDay }

        StatsUiState(
            period = controls.period,
            chartExerciseId = controls.chartExerciseId,
            exercises = activeExercises,
            bestDay = bestDay(activities),
            activeDays = activeDays.size,
            streakDays = currentStreakDays(activeDaySet(upToToday), todayEpochDay),
            chartDays = dayValuesForExercise(
                entries = inPeriod,
                exerciseId = controls.chartExerciseId,
                startEpochDay = start,
                endEpochDay = end
            ),
            records = exerciseRecords(inPeriod, activeExercises)
                .mapIndexed { index, record ->
                    ExerciseRecordUi(exercise = activeExercises[index], record = record)
                },
            periodLabel = range.label,
            showPeriodNavigation = range.showNavigation,
            canGoNextPeriod = range.canGoNext,
            winterMode = settings.winterMode,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState()
    )
}
