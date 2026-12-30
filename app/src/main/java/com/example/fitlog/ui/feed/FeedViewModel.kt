package com.example.fitlog.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlog.data.repository.WorkoutRepository
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.domain.model.DayRecord
import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.EntryRecord
import com.example.fitlog.domain.model.EntryRules
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.usecase.CalculateDebtUseCase
import com.example.fitlog.domain.usecase.toDebtEntry
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FeedDayUi(
    val day: DayRecord,
    val entries: List<EntryRecord>,
    /** Авто-статус по FIFO; null, если в этот день не было невыполненного плана. */
    val autoStatus: DayStatus?
)

data class FeedUiState(
    val days: List<FeedDayUi> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
    val lastPlans: Map<Long, Long> = emptyMap(),
    val winterMode: Boolean = false,
    val isLoading: Boolean = true
)

class FeedViewModel(
    private val repository: WorkoutRepository,
    private val settingsRepository: SettingsRepository,
    private val calculateDebt: CalculateDebtUseCase
) : ViewModel() {

    val uiState: StateFlow<FeedUiState> = combine(
        repository.days,
        repository.entries,
        repository.exercises,
        settingsRepository.settings
    ) { days, entries, exercises, settings ->
        val debtResult = calculateDebt(
            entries = entries.map { it.toDebtEntry() },
            mode = settings.debtMode,
            until = LocalDate.now()
        )
        val entriesByDay = entries.groupBy { it.dayEpochDay }
        val sortOrderByExercise = exercises.associate { it.id to it.sortOrder }

        FeedUiState(
            days = days.mapNotNull { day ->
                val dayEntries = entriesByDay[day.epochDay]
                    .orEmpty()
                    .filterNot { EntryRules.isEmptyZero(it.done, it.planned) }
                    .sortedWith(
                        compareBy(
                            { sortOrderByExercise[it.exerciseId] ?: Int.MAX_VALUE },
                            { it.id }
                        )
                    )
                val hasNote = !day.note.isNullOrBlank()
                val hasStatus = day.status != DayStatus.NONE
                if (dayEntries.isEmpty() && !hasNote && !hasStatus) {
                    null
                } else {
                    FeedDayUi(
                        day = day,
                        entries = dayEntries,
                        autoStatus = debtResult.autoDayStatuses[day.epochDay]
                    )
                }
            },
            exercises = exercises,
            lastPlans = entries.lastPlansByExercise(),
            winterMode = settings.winterMode,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FeedUiState()
    )

    /**
     * Цикл: Авто -> ⭕ -> ✅ -> Нет -> Авто.
     * Ручной выбор сохраняется в DayEntity.isManualStatus и не перезаписывается авторасчётом.
     */
    fun cycleDayStatus(day: DayRecord) {
        val (nextStatus, isManual) = when {
            !day.isManualStatus -> DayStatus.OPEN to true
            day.status == DayStatus.OPEN -> DayStatus.CLOSED to true
            day.status == DayStatus.CLOSED -> DayStatus.NONE to true
            else -> DayStatus.NONE to false
        }
        viewModelScope.launch {
            repository.setDayStatus(day.epochDay, nextStatus, isManual)
        }
    }

    fun addEntry(draft: EntryDraft) {
        val normalized = draft.normalized()
        viewModelScope.launch {
            repository.addEntry(
                epochDay = normalized.epochDay,
                exerciseId = normalized.exerciseId,
                rawLine = normalized.toRawLine(),
                done = normalized.done,
                planned = normalized.planned,
                debtApplied = normalized.debtApplied,
                note = normalized.note
            )
        }
    }

    fun updateEntry(entryId: Long, draft: EntryDraft) {
        val normalized = draft.normalized()
        viewModelScope.launch {
            repository.updateEntry(
                entryId = entryId,
                exerciseId = normalized.exerciseId,
                rawLine = normalized.toRawLine(),
                done = normalized.done,
                planned = normalized.planned,
                debtApplied = normalized.debtApplied,
                note = normalized.note
            )
        }
    }

    fun deleteEntry(entryId: Long) {
        viewModelScope.launch {
            repository.deleteEntry(entryId)
        }
    }
}

/** Записи приходят из DAO в хронологическом порядке, поэтому последняя с планом и побеждает. */
private fun List<EntryRecord>.lastPlansByExercise(): Map<Long, Long> {
    val result = mutableMapOf<Long, Long>()
    forEach { entry ->
        val exerciseId = entry.exerciseId ?: return@forEach
        val planned = entry.planned ?: return@forEach
        result[exerciseId] = planned
    }
    return result
}

private fun EntryDraft.normalized(): EntryDraft =
    copy(done = done ?: if (planned != null) 0L else null)

private fun EntryDraft.toRawLine(): String = buildString {
    append(done ?: 0)
    if (planned != null) append('/').append(planned)
    debtApplied.forEach { append(" (").append(it).append(')') }
    if (!note.isNullOrBlank()) append(' ').append(note)
}
