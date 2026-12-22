package com.example.fitlog.ui.today

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.domain.model.DebtMode
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.ui.common.DayDateFormat
import com.example.fitlog.ui.common.ShortDayDateFormat
import com.example.fitlog.ui.common.filterUnitInput
import com.example.fitlog.ui.common.formatDuration
import com.example.fitlog.ui.common.formatPair
import com.example.fitlog.ui.common.formatUnitInput
import com.example.fitlog.ui.common.formatValueWithUnit
import com.example.fitlog.ui.common.parseUnitValue
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.delay
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(viewModel: TodayViewModel) {
    val state by viewModel.uiState.collectAsState()
    val stopwatches by viewModel.stopwatches.collectAsState()
    var exactInputFor by remember { mutableStateOf<TodayExerciseUi?>(null) }

    val lazyListState = rememberLazyListState()
    val localExercises = remember { mutableStateListOf<TodayExerciseUi>() }
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        localExercises.add(to.index, localExercises.removeAt(from.index))
    }

    LaunchedEffect(state.exercises) {
        if (!reorderableState.isAnyItemDragging) {
            localExercises.clear()
            localExercises.addAll(state.exercises)
        }
    }

    fun persistOrder() {
        val ids = localExercises.map { it.exercise.id }
        if (ids != state.exercises.map { it.exercise.id }) {
            viewModel.reorderExercises(ids)
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = { Text("Сегодня") })
                DateSelector(
                    date = state.date,
                    onPrevious = viewModel::previousDay,
                    onNext = viewModel::nextDay,
                    onToday = viewModel::goToToday
                )
                if (state.isRestDay) {
                    Text(
                        text = "По расписанию: день отдыха",
                        modifier = Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    ) { padding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(localExercises, key = { it.exercise.id }) { item ->
                    ReorderableItem(reorderableState, key = item.exercise.id) { isDragging ->
                        val key = StopwatchKey(state.date.toEpochDay(), item.exercise.id)
                        TodayExerciseCard(
                            item = item,
                            date = state.date,
                            debtMode = state.debtMode,
                            tiktokEnabled = state.tiktokEnabled,
                            isDragging = isDragging,
                            stopwatch = stopwatches[key],
                            onAdd = { delta -> viewModel.addReps(item.exercise.id, delta) },
                            onExactInput = { exactInputFor = item },
                            onToggleStopwatch = {
                                viewModel.toggleStopwatch(
                                    key.epochDay,
                                    key.exerciseId,
                                    item.exercise.unit
                                )
                            },
                            onResetStopwatch = {
                                viewModel.resetStopwatch(key.epochDay, key.exerciseId)
                            },
                            dragHandleModifier = Modifier.draggableHandle(
                                onDragStopped = { persistOrder() }
                            )
                        )
                    }
                }
            }
        }
    }

    exactInputFor?.let { item ->
        ExactInputDialog(
            exerciseName = item.exercise.name,
            unit = item.exercise.unit,
            initialDone = item.done,
            initialPlan = item.planned,
            onDismiss = { exactInputFor = null },
            onConfirm = { done, plan ->
                viewModel.setValues(item.exercise.id, done, plan)
                exactInputFor = null
            }
        )
    }
}

@Composable
private fun DateSelector(
    date: LocalDate,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit
) {
    val today = LocalDate.now()

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious) { Text("‹") }

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (date == today) "Сегодня" else date.format(DayDateFormat),
                style = MaterialTheme.typography.titleMedium
            )
            if (date == today) {
                Text(
                    text = date.format(DayDateFormat),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        IconButton(onClick = onNext) { Text("›") }
        TextButton(onClick = onToday, enabled = date != today) { Text("Сегодня") }
    }
}

@Composable
private fun TodayExerciseCard(
    item: TodayExerciseUi,
    date: LocalDate,
    debtMode: DebtMode,
    tiktokEnabled: Boolean,
    isDragging: Boolean,
    stopwatch: StopwatchState?,
    onAdd: (Int) -> Unit,
    onExactInput: () -> Unit,
    onToggleStopwatch: () -> Unit,
    onResetStopwatch: () -> Unit,
    dragHandleModifier: Modifier
) {
    val unit = item.exercise.unit

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDragging) 8.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.exercise.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = dragHandleModifier.size(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "≡",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (item.debt > 0) {
                Text(
                    text = if (debtMode == DebtMode.WEEKLY) {
                        "Долг недели: ${formatValueWithUnit(item.debt, unit)} (до Вс)"
                    } else {
                        "Долг: ${formatValueWithUnit(item.debt, unit)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(50)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onExactInput)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatPair(item.done, item.planned, unit),
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "нажмите для ввода",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            val planned = item.planned
            if (planned != null && planned > 0) {
                LinearProgressIndicator(
                    progress = { (item.done.toFloat() / planned).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (unit == ExerciseUnit.SECONDS || unit == ExerciseUnit.MINUTES) {
                StopwatchBlock(
                    stopwatch = stopwatch,
                    onToggle = onToggleStopwatch,
                    onReset = onResetStopwatch
                )
            }

            if (tiktokEnabled && item.isTiktokTarget) {
                if (!item.tiktokHasAccess) {
                    Text(
                        text = "Нет доступа к статистике экранного времени",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                } else if (item.tiktokMinutes > 0) {
                    val prefix = if (date == LocalDate.now()) {
                        "Вчера в TikTok"
                    } else {
                        "TikTok за ${date.minusDays(1).format(ShortDayDateFormat)}"
                    }
                    val suffix = if (
                        item.tiktokPenalty > 0 &&
                        (item.planSource == PlanSource.SCHEDULE || item.planSource == PlanSource.TIKTOK)
                    ) {
                        " (+${item.tiktokPenalty} к плану)"
                    } else {
                        ""
                    }
                    Text(
                        text = "$prefix: ${formatDuration(item.tiktokMinutes)}$suffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (unit != ExerciseUnit.SECONDS && unit != ExerciseUnit.MINUTES) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickActions(unit).forEach { (delta, label) ->
                        OutlinedButton(
                            onClick = { onAdd(delta) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(label)
                        }
                    }
                }
            }
        }
    }
}

/** -5 | +5 | +10 | +15 для повторов/минут/секунд; -0.5 | +0.5 | +1 | +2 для км. */
private fun quickActions(unit: ExerciseUnit): List<Pair<Int, String>> =
    if (unit == ExerciseUnit.KILOMETERS) {
        listOf(-5 to "-0.5", 5 to "+0.5", 10 to "+1", 20 to "+2")
    } else {
        listOf(-5 to "-5", 5 to "+5", 10 to "+10", 15 to "+15")
    }

@Composable
private fun StopwatchBlock(
    stopwatch: StopwatchState?,
    onToggle: () -> Unit,
    onReset: () -> Unit
) {
    var now by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    val isRunning = stopwatch?.isRunning == true

    LaunchedEffect(isRunning) {
        while (isRunning) {
            now = SystemClock.elapsedRealtime()
            delay(1_000)
        }
    }

    val elapsedMillis = stopwatch?.elapsedMillis(now) ?: 0L

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formatClock(elapsedMillis),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = onToggle) {
                Text(if (isRunning) "Пауза" else "Старт")
            }
        }
        TextButton(onClick = onReset, enabled = elapsedMillis > 0) {
            Text("Сброс")
        }
    }
}

private fun formatClock(millis: Long): String {
    val totalSeconds = millis / 1_000
    val hours = totalSeconds / 3_600
    val minutes = (totalSeconds % 3_600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

@Composable
private fun ExactInputDialog(
    exerciseName: String,
    unit: ExerciseUnit,
    initialDone: Int,
    initialPlan: Int?,
    onDismiss: () -> Unit,
    onConfirm: (done: Int, plan: Int?) -> Unit
) {
    var doneText by remember { mutableStateOf(formatUnitInput(initialDone, unit)) }
    var planText by remember {
        mutableStateOf(initialPlan?.let { formatUnitInput(it, unit) }.orEmpty())
    }
    val focusRequester = remember { FocusRequester() }
    val keyboardType = if (unit == ExerciseUnit.KILOMETERS) {
        KeyboardType.Decimal
    } else {
        KeyboardType.Number
    }

    LaunchedEffect(Unit) {
        delay(200)
        focusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(exerciseName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = doneText,
                    onValueChange = { doneText = filterUnitInput(it, unit) },
                    label = { Text("Сделано (${unit.shortLabel})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    modifier = Modifier.focusRequester(focusRequester)
                )
                OutlinedTextField(
                    value = planText,
                    onValueChange = { planText = filterUnitInput(it, unit) },
                    label = { Text("План (${unit.shortLabel}, пусто = нет)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        parseUnitValue(doneText, unit) ?: 0,
                        parseUnitValue(planText, unit)
                    )
                }
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}
