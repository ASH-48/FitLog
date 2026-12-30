package com.example.fitlog.ui.feed

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.EntryRecord
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.ui.common.DayDateFormat
import com.example.fitlog.ui.common.SnowCapped
import com.example.fitlog.ui.common.formatEntryValues
import java.time.LocalDate
import kotlinx.coroutines.flow.receiveAsFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    viewModel: FeedViewModel,
    resetRequests: kotlinx.coroutines.channels.ReceiveChannel<Unit>? = null
) {
    val state by viewModel.uiState.collectAsState()
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var editingEntryId by rememberSaveable { mutableStateOf(-1L) }
    val listState = rememberLazyListState()

    LaunchedEffect(resetRequests) {
        resetRequests?.let { channel ->
            channel.receiveAsFlow().collect {
                runCatching { listState.animateScrollToItem(0) }
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Лента") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddSheet = true }) {
                Text("+", style = MaterialTheme.typography.headlineMedium)
            }
        }
    ) { padding ->
        when {
            state.isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }

            state.days.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize().padding(padding).padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Пока нет записей.\nДобавьте тренировку кнопкой «+» или импортируйте заметки.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.days, key = { it.day.epochDay }) { dayUi ->
                    DayCard(
                        dayUi = dayUi,
                        winterMode = state.winterMode,
                        onCycleStatus = { viewModel.cycleDayStatus(dayUi.day) },
                        onEntryClick = { entry -> editingEntryId = entry.id }
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        val firstExercise = state.exercises.firstOrNull()
        EntryEditorSheet(
            mode = EntryEditorMode.Add,
            initial = EntryDraft(
                epochDay = LocalDate.now().toEpochDay(),
                exerciseId = firstExercise?.id,
                done = null,
                planned = firstExercise?.let { state.lastPlans[it.id] },
                debtApplied = emptyList(),
                note = null
            ),
            exercises = state.exercises,
            onDismiss = { showAddSheet = false },
            onSave = { draft ->
                viewModel.addEntry(draft)
                showAddSheet = false
            }
        )
    }

    val editingEntry = state.days
        .asSequence()
        .flatMap { it.entries.asSequence() }
        .firstOrNull { it.id == editingEntryId }

    if (editingEntry != null) {
        EntryEditorSheet(
            mode = EntryEditorMode.Edit(editingEntry.id),
            initial = EntryDraft(
                epochDay = editingEntry.dayEpochDay,
                exerciseId = editingEntry.exerciseId,
                done = editingEntry.done,
                planned = editingEntry.planned,
                debtApplied = editingEntry.debtApplied,
                note = editingEntry.note
            ),
            exercises = state.exercises,
            onDismiss = { editingEntryId = -1L },
            onSave = { draft ->
                viewModel.updateEntry(editingEntry.id, draft)
                editingEntryId = -1L
            },
            onDelete = {
                viewModel.deleteEntry(editingEntry.id)
                editingEntryId = -1L
            }
        )
    }
}

@Composable
private fun DayCard(
    dayUi: FeedDayUi,
    winterMode: Boolean,
    onCycleStatus: () -> Unit,
    onEntryClick: (EntryRecord) -> Unit
) {
    SnowCapped(enabled = winterMode, modifier = Modifier.fillMaxWidth()) {
        Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = dayUi.day.date.format(DayDateFormat),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (dayUi.day.ambiguousDate) {
                    Text(
                        text = "⚠",
                        color = MaterialTheme.colorScheme.tertiary,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                val autoStatus = dayUi.autoStatus
                if (dayUi.day.isManualStatus || autoStatus != null) {
                    StatusIcon(
                        status = if (dayUi.day.isManualStatus) {
                            dayUi.day.status
                        } else {
                            autoStatus ?: DayStatus.NONE
                        },
                        isManual = dayUi.day.isManualStatus,
                        onClick = onCycleStatus
                    )
                }
            }

            dayUi.day.note?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            dayUi.entries.forEach { entry ->
                EntryRow(entry = entry, onClick = { onEntryClick(entry) })
            }

            if (dayUi.entries.isEmpty()) {
                Text(
                    text = "Нет записей упражнений",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
        }
    }
}

/**
 * Компактный статус дня. Полупрозрачный значок = авто-статус (FIFO),
 * непрозрачный = ручной выбор пользователя.
 */
@Composable
private fun StatusIcon(
    status: DayStatus,
    isManual: Boolean,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick) {
        Text(
            text = when (status) {
                DayStatus.CLOSED -> "✅"
                DayStatus.OPEN -> "⭕"
                DayStatus.NONE -> "✕"
            },
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.alpha(if (isManual) 1f else 0.55f)
        )
    }
}

@Composable
private fun EntryRow(entry: EntryRecord, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = entry.exerciseName ?: "Без упражнения",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = formatEntryValues(
                done = entry.done,
                planned = entry.planned,
                debtApplied = entry.debtApplied,
                unit = entry.exerciseUnit ?: ExerciseUnit.REPS,
                timeFormat = entry.exerciseTimeFormat
            ),
            style = MaterialTheme.typography.titleSmall
        )
    }
}
