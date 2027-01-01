package com.example.fitlog.ui.today

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlog.data.repository.PlanRepository
import com.example.fitlog.data.repository.WorkoutRepository
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.data.settings.StoredStopwatch
import com.example.fitlog.data.settings.StopwatchStore
import com.example.fitlog.domain.model.AppSettings
import com.example.fitlog.domain.model.CelebrationMode
import com.example.fitlog.domain.model.CompletedEntriesMode
import com.example.fitlog.domain.model.DebtMode
import com.example.fitlog.domain.model.EntryRecord
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.ExerciseOrderMode
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.ScheduleMode
import com.example.fitlog.domain.model.TodayFilterMode
import com.example.fitlog.domain.model.effectiveDayPlan
import com.example.fitlog.domain.usage.TikTokUsageProvider
import com.example.fitlog.domain.usecase.CalculateDebtUseCase
import com.example.fitlog.domain.usecase.CalculateTikTokPenaltyUseCase
import com.example.fitlog.domain.usecase.toDebtEntry
import com.example.fitlog.ui.common.ConfettiTrigger
import com.example.fitlog.ui.common.FireworksTrigger
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PlanSource { NONE, ENTRY, SCHEDULE, TIKTOK }

/**
 * Долг для бейджа на «Сегодня»: остаток долга на конец предыдущего дня
 * минус погашение, записанное в выбранный день. Недобор самого выбранного
 * дня здесь не учитывается.
 */
internal fun todayDisplayDebt(debtBeforeSelectedDate: Long, todayApplied: Long): Long =
    maxOf(0L, debtBeforeSelectedDate - todayApplied)

/**
 * Долг на начало выбранного дня по итогам самого дня:
 * конец дня = начало + недобор дня − фактически погашено в этот день.
 */
internal fun todayDebtBeforeDate(
    debtAtEndOfSelectedDate: Long,
    appliedOnSelectedDate: Long,
    deficitOnSelectedDate: Long
): Long = maxOf(0L, debtAtEndOfSelectedDate + appliedOnSelectedDate - deficitOnSelectedDate)

/** Недобор выбранного дня по упражнению (только записи с планом). */
internal fun dayDeficit(entries: List<EntryRecord>): Long =
    entries.sumOf { entry ->
        val done = entry.done
        val planned = entry.planned
        if (done != null && planned != null && done < planned) planned - done else 0L
    }

data class TodayExerciseUi(
    val exercise: Exercise,
    val done: Long,
    val planned: Long?,
    val planSource: PlanSource,
    val debt: Long,
    val tiktokMinutes: Long,
    val tiktokPenalty: Int,
    val tiktokHasAccess: Boolean,
    val isTiktokTarget: Boolean
) {
    /** План на день выполнен и долг по упражнению закрыт. */
    val isCompleted: Boolean
        get() = planned != null && done >= planned && debt <= 0L
}

data class TodayUiState(
    val date: LocalDate = LocalDate.now(),
    val exercises: List<TodayExerciseUi> = emptyList(),
    val allExerciseIds: List<Long> = emptyList(),
    val availableToAdd: List<Exercise> = emptyList(),
    /** Упражнения, вручную добавленные на выбранный день («+ Добавить упражнение»). */
    val extraExerciseIds: Set<Long> = emptySet(),
    val filterMode: TodayFilterMode = TodayFilterMode.ALL,
    val orderMode: ExerciseOrderMode = ExerciseOrderMode.MANUAL,
    val completedMode: CompletedEntriesMode = CompletedEntriesMode.KEEP,
    val hiddenCompletedCount: Int = 0,
    val showCompleted: Boolean = false,
    val debtMode: DebtMode = DebtMode.ALL_TIME,
    val isRestDay: Boolean = false,
    val tiktokEnabled: Boolean = false,
    val winterMode: Boolean = false,
    val userName: String = "",
    /** Сколько упражнений с ненулевым планом на выбранный день. */
    val plannedExerciseCount: Int = 0,
    val allPlannedCompleted: Boolean = false,
    val plannedIds: Set<Long> = emptySet(),
    val completedPlannedIds: Set<Long> = emptySet(),
    val celebrationMode: CelebrationMode = CelebrationMode.FIREWORKS,
    val isLoading: Boolean = true
)

data class StopwatchKey(val epochDay: Long, val exerciseId: Long)

data class StopwatchState(
    val startedAtElapsedMillis: Long? = null,
    val startedAtWallMillis: Long? = null,
    val accumulatedMillis: Long = 0L,
    /** Сколько миллисекунд уже засчитано в прогресс дня. */
    val creditedMillis: Long = 0L
) {
    val isRunning: Boolean get() = startedAtElapsedMillis != null

    fun elapsedMillis(nowElapsedMillis: Long): Long =
        accumulatedMillis +
            (startedAtElapsedMillis?.let { (nowElapsedMillis - it).coerceAtLeast(0L) } ?: 0L)
}

private const val STOPWATCH_REBOOT_TOLERANCE_MILLIS = 60_000L

/**
 * Восстанавливает состояние секундомера после перезапуска процесса.
 * В обычном случае elapsedRealtime продолжает идти; если устройство
 * перезагружалось (elapsedRealtime сбросился или расходится со стенными
 * часами), прошедшее время считается по currentTimeMillis.
 */
internal fun restoreStopwatchState(
    state: StopwatchState,
    nowElapsedMillis: Long,
    nowWallMillis: Long
): StopwatchState {
    val startElapsed = state.startedAtElapsedMillis ?: return state
    val elapsedDelta = nowElapsedMillis - startElapsed
    val wallDelta = state.startedAtWallMillis
        ?.let { (nowWallMillis - it).coerceAtLeast(0L) }
    val sameBoot = elapsedDelta >= 0L && (
        wallDelta == null ||
            kotlin.math.abs(elapsedDelta - wallDelta) <= STOPWATCH_REBOOT_TOLERANCE_MILLIS
        )
    if (sameBoot) return state

    return state.copy(
        startedAtElapsedMillis = nowElapsedMillis,
        startedAtWallMillis = nowWallMillis,
        accumulatedMillis = state.accumulatedMillis + (wallDelta ?: 0L)
    )
}

private data class TodayData(
    val date: LocalDate,
    val exercises: List<TodayExerciseUi>,
    val isRestDay: Boolean,
    val scheduleMode: ScheduleMode,
    val debtMode: DebtMode,
    val tiktokEnabled: Boolean,
    val settings: AppSettings
)

private data class TodayControls(
    val filterOverride: TodayFilterMode? = null,
    val showCompleted: Boolean = false,
    val extraByDay: Map<Long, Set<Long>> = emptyMap()
)

class TodayViewModel(
    private val repository: WorkoutRepository,
    private val planRepository: PlanRepository,
    private val settingsRepository: SettingsRepository,
    private val calculateDebt: CalculateDebtUseCase,
    private val usageProvider: TikTokUsageProvider,
    private val calculatePenalty: CalculateTikTokPenaltyUseCase,
    private val stopwatchStore: StopwatchStore
) : ViewModel() {

    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val controls = MutableStateFlow(TodayControls())

    private val _confettiEvents = MutableSharedFlow<ConfettiTrigger>(extraBufferCapacity = 4)
    val confettiEvents = _confettiEvents.asSharedFlow()
    private val _fireworksEvents = MutableSharedFlow<FireworksTrigger>(extraBufferCapacity = 4)
    val fireworksEvents = _fireworksEvents.asSharedFlow()
    private var confettiCounter = 0L
    private var celebrationDay: LocalDate? = null
    private var lastCelebrationSnapshot: CelebrationSnapshot? = null

    private val _stopwatches = MutableStateFlow(loadStopwatches())
    val stopwatches: StateFlow<Map<StopwatchKey, StopwatchState>> = _stopwatches.asStateFlow()

    private val dataFlow = combine(
        selectedDate,
        repository.entries,
        repository.exercises,
        planRepository.schedule,
        settingsRepository.settings
    ) { date, entries, exercises, schedule, settings ->
        val epochDay = date.toEpochDay()
        // Считаем долг включительно по выбранный день: так видно фактическое
        // погашение (в т.ч. автоматическое от перевыполнения), а не только скобки.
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
        val effectivePlan = effectiveDayPlan(
            dayPlan = scheduledPlan,
            tiktokPenalty = tiktokPenalty,
            tiktokTargetExerciseId = settings.tiktokTargetExerciseId
        )

        TodayData(
            date = date,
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
                    val effectivePlanned = effectivePlan
                        .firstOrNull { it.exerciseId == exercise.id }
                        ?.reps

                    val planned = explicitPlan ?: effectivePlanned

                    // Бейдж на «Сегодня» — долг на конец предыдущего дня: недобор
                    // самого выбранного дня не показывается, а фактическое погашение
                    // (включая авто-погашение перевыполнением) уменьшает долг.
                    val debtAtEnd = debtResult.byExercise[exercise.id] ?: 0L
                    val appliedToday = debtResult.appliedByDay[epochDay]?.get(exercise.id) ?: 0L
                    val deficitToday = dayDeficit(dayEntries)
                    val debtBefore = todayDebtBeforeDate(
                        debtAtEndOfSelectedDate = debtAtEnd,
                        appliedOnSelectedDate = appliedToday,
                        deficitOnSelectedDate = deficitToday
                    )

                    TodayExerciseUi(
                        exercise = exercise,
                        done = dayEntries.sumOf { it.done ?: 0L },
                        planned = planned,
                        planSource = when {
                            explicitPlan != null -> PlanSource.ENTRY
                            scheduled != null -> PlanSource.SCHEDULE
                            penalty > 0 -> PlanSource.TIKTOK
                            else -> PlanSource.NONE
                        },
                        debt = todayDisplayDebt(debtBefore, appliedToday),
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
            isRestDay = schedule.isRestDay(date),
            scheduleMode = schedule.mode,
            debtMode = settings.debtMode,
            tiktokEnabled = settings.tiktokPenaltyEnabled,
            settings = settings
        )
    }

    val uiState: StateFlow<TodayUiState> = combine(dataFlow, controls) { data, controls ->
        buildState(data, controls)
    }.onEach { state ->
        detectCelebration(state)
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

    /** Повторный тап по активной вкладке: сегодня, фильтр по умолчанию. */
    fun resetForTabReselect() {
        selectedDate.value = LocalDate.now()
        controls.update { it.copy(filterOverride = null, showCompleted = false) }
    }

    fun toggleFilter() {
        val current = uiState.value.filterMode
        controls.update {
            it.copy(
                filterOverride = if (current == TodayFilterMode.BY_PLAN) {
                    TodayFilterMode.ALL
                } else {
                    TodayFilterMode.BY_PLAN
                }
            )
        }
    }

    fun setOrderMode(mode: ExerciseOrderMode) {
        settingsRepository.setExerciseOrderMode(mode)
    }

    fun setCompletedMode(mode: CompletedEntriesMode) {
        settingsRepository.setCompletedEntriesMode(mode)
        controls.update { it.copy(showCompleted = false) }
    }

    fun toggleShowCompleted() {
        controls.update { it.copy(showCompleted = !it.showCompleted) }
    }

    /** Временно показывает упражнение только на выбранный день. */
    fun addExtraExercise(exerciseId: Long) {
        val epochDay = selectedDate.value.toEpochDay()
        controls.update { current ->
            val ids = current.extraByDay[epochDay].orEmpty() + exerciseId
            current.copy(extraByDay = current.extraByDay + (epochDay to ids))
        }
    }

    /** Убирает случайно добавленное упражнение с выбранного дня (записи в БД не трогает). */
    fun removeExtraExercise(exerciseId: Long) {
        val epochDay = selectedDate.value.toEpochDay()
        controls.update { current ->
            val ids = current.extraByDay[epochDay].orEmpty() - exerciseId
            val extraByDay = if (ids.isEmpty()) {
                current.extraByDay - epochDay
            } else {
                current.extraByDay + (epochDay to ids)
            }
            current.copy(extraByDay = extraByDay)
        }
    }

    fun addReps(exerciseId: Long, delta: Long) {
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

    fun setValues(exerciseId: Long, done: Long, planned: Long?) {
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

    /** Сохраняет новый порядок видимых карточек, не сдвигая скрытые. */
    fun persistExerciseOrder(visibleIds: List<Long>) {
        val full = uiState.value.allExerciseIds.toMutableList()
        val visibleSet = visibleIds.toSet()
        val positions = full.withIndex()
            .filter { it.value in visibleSet }
            .map { it.index }
        if (positions.size != visibleIds.size) return

        positions.forEachIndexed { index, position ->
            full[position] = visibleIds[index]
        }
        viewModelScope.launch { repository.reorderExercises(full) }
    }

    // ------------------------------------------------------------ секундомер

    fun toggleStopwatch(epochDay: Long, exerciseId: Long, unit: ExerciseUnit) {
        val key = StopwatchKey(epochDay, exerciseId)
        val now = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val current = _stopwatches.value[key] ?: StopwatchState()

        if (current.isRunning) {
            val elapsed = current.elapsedMillis(now)
            val delta = if (unit == ExerciseUnit.TIME) {
                (elapsed - current.creditedMillis).coerceAtLeast(0L)
            } else {
                0L
            }
            val credited = current.creditedMillis + delta

            _stopwatches.update {
                it + (key to current.copy(
                    accumulatedMillis = elapsed,
                    startedAtElapsedMillis = null,
                    startedAtWallMillis = null,
                    creditedMillis = credited
                ))
            }
            persistStopwatches(_stopwatches.value)

            if (delta > 0L) {
                val planned = uiState.value.exercises
                    .firstOrNull { it.exercise.id == exerciseId }
                    ?.planned
                viewModelScope.launch {
                    repository.addReps(epochDay, exerciseId, delta, planned)
                }
            }
        } else {
            _stopwatches.update {
                it + (key to current.copy(
                    startedAtElapsedMillis = now,
                    startedAtWallMillis = nowWall
                ))
            }
            persistStopwatches(_stopwatches.value)
        }
    }

    /** Обнуляет циферблат; уже записанный в БД прогресс не трогается. */
    fun resetStopwatch(epochDay: Long, exerciseId: Long) {
        _stopwatches.update { it - StopwatchKey(epochDay, exerciseId) }
        persistStopwatches(_stopwatches.value)
    }

    private fun loadStopwatches(): Map<StopwatchKey, StopwatchState> {
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val restored = stopwatchStore.load().associate { stored ->
            val key = StopwatchKey(stored.dayEpochDay, stored.exerciseId)
            val state = StopwatchState(
                startedAtElapsedMillis = stored.startedAtElapsedMillis,
                startedAtWallMillis = stored.startedAtWallMillis,
                accumulatedMillis = stored.accumulatedMillis,
                creditedMillis = stored.creditedMillis
            )
            key to restoreStopwatchState(state, nowElapsed, nowWall)
        }
        if (restored.isNotEmpty()) persistStopwatches(restored)
        return restored
    }

    private fun persistStopwatches(states: Map<StopwatchKey, StopwatchState>) {
        stopwatchStore.save(
            states.map { (key, state) ->
                StoredStopwatch(
                    dayEpochDay = key.epochDay,
                    exerciseId = key.exerciseId,
                    startedAtElapsedMillis = state.startedAtElapsedMillis,
                    startedAtWallMillis = state.startedAtWallMillis,
                    accumulatedMillis = state.accumulatedMillis,
                    creditedMillis = state.creditedMillis
                )
            }
        )
    }

    /**
     * Следит за выполнением плана на сегодня и выдаёт одноразовые события
     * салюта. Работает только для текущего дня: при просмотре других дат
     * и при первом снимке после загрузки ничего не запускает. Блокировки
     * «один раз в день» нет — салют срабатывает на каждый переход
     * «не выполнено → выполнено» (см. [decideCelebration]).
     */
    private fun detectCelebration(state: TodayUiState) {
        if (state.isLoading) return
        val today = LocalDate.now()
        if (state.date != today) {
            celebrationDay = null
            lastCelebrationSnapshot = null
            return
        }
        val current = CelebrationSnapshot(
            plannedIds = state.plannedIds,
            completedIds = state.completedPlannedIds
        )
        if (celebrationDay != today) {
            celebrationDay = today
            lastCelebrationSnapshot = current
            return
        }
        val previous = lastCelebrationSnapshot
        lastCelebrationSnapshot = current
        val effect = decideCelebration(
            previous = previous,
            current = current,
            mode = state.celebrationMode
        ) ?: return
        effect.confettiMillis?.let { millis ->
            confettiCounter += 1L
            _confettiEvents.tryEmit(
                ConfettiTrigger(
                    id = confettiCounter,
                    durationMillis = millis,
                    particleCount = effect.confettiParticles
                )
            )
        }
        effect.fireworksMillis?.let { millis ->
            confettiCounter += 1L
            _fireworksEvents.tryEmit(
                FireworksTrigger(id = confettiCounter, durationMillis = millis)
            )
        }
    }

    private fun buildState(data: TodayData, controls: TodayControls): TodayUiState {
        val epochDay = data.date.toEpochDay()
        val extraIds = controls.extraByDay[epochDay].orEmpty()
        val celebration = celebrationSnapshot(data.exercises)

        val defaultFilter = if (data.scheduleMode == ScheduleMode.NONE) {
            TodayFilterMode.ALL
        } else {
            TodayFilterMode.BY_PLAN
        }
        val filter = controls.filterOverride ?: defaultFilter

        val list = TodayListBuilder.build(
            exercises = data.exercises,
            filter = filter,
            extraIds = extraIds,
            order = data.settings.exerciseOrderMode,
            completed = data.settings.completedEntriesMode,
            showCompleted = controls.showCompleted
        )
        val visible = list.visible
        val hidden = list.hidden
        val visibleIds = visible.map { it.exercise.id }.toSet()
        val hiddenIds = hidden.map { it.exercise.id }.toSet()

        return TodayUiState(
            date = data.date,
            exercises = visible,
            allExerciseIds = data.exercises.map { it.exercise.id },
            availableToAdd = data.exercises
                .filter { it.exercise.id !in visibleIds && it.exercise.id !in hiddenIds }
                .map { it.exercise },
            extraExerciseIds = extraIds,
            filterMode = filter,
            orderMode = data.settings.exerciseOrderMode,
            completedMode = data.settings.completedEntriesMode,
            hiddenCompletedCount = hidden.size,
            showCompleted = controls.showCompleted,
            debtMode = data.debtMode,
            isRestDay = data.isRestDay,
            tiktokEnabled = data.tiktokEnabled,
            winterMode = data.settings.winterMode,
            userName = data.settings.userName,
            plannedExerciseCount = celebration.plannedIds.size,
            allPlannedCompleted = celebration.allPlannedCompleted,
            plannedIds = celebration.plannedIds,
            completedPlannedIds = celebration.completedIds,
            celebrationMode = data.settings.celebrationMode,
            isLoading = false
        )
    }
}
