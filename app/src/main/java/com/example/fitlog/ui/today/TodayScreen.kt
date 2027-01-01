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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.domain.model.CompletedEntriesMode
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.ExerciseOrderMode
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import com.example.fitlog.domain.model.TimeFormatUtils
import com.example.fitlog.domain.model.TodayFilterMode
import com.example.fitlog.ui.common.ConfettiOverlay
import com.example.fitlog.ui.common.ConfettiTrigger
import com.example.fitlog.ui.common.FireworksOverlay
import com.example.fitlog.ui.common.FireworksTrigger
import com.example.fitlog.ui.common.DayDateFormat
import com.example.fitlog.ui.common.ShortDayDateFormat
import com.example.fitlog.ui.common.SnowCap
import com.example.fitlog.ui.common.TimeFieldsInput
import com.example.fitlog.ui.common.filterUnitInput
import com.example.fitlog.ui.common.formatDuration
import com.example.fitlog.ui.common.formatPair
import com.example.fitlog.ui.common.formatUnitInput
import com.example.fitlog.ui.common.formatValueWithUnit
import com.example.fitlog.ui.common.parseUnitValue
import com.example.fitlog.ui.common.rememberTimeFieldState
import com.example.fitlog.ui.greeting.greetingWithName
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    resetRequests: kotlinx.coroutines.channels.ReceiveChannel<Unit>? = null
) {
    val state by viewModel.uiState.collectAsState()
    val stopwatches by viewModel.stopwatches.collectAsState()
    var exactInputFor by remember { mutableStateOf<TodayExerciseUi?>(null) }
    var showAddExercise by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var confettiTrigger by remember { mutableStateOf<ConfettiTrigger?>(null) }
    var fireworksTrigger by remember { mutableStateOf<FireworksTrigger?>(null) }
    // События, пришедшие при открытом диалоге (например, точный ввод значения):
    // запускаем после его закрытия, чтобы эффекты не играли незаметно
    // под затемнением окна.
    var pendingConfetti by remember { mutableStateOf<ConfettiTrigger?>(null) }
    var pendingFireworks by remember { mutableStateOf<FireworksTrigger?>(null) }

    val lazyListState = rememberLazyListState()

    fun anyBlockingDialogOpen(): Boolean = exactInputFor != null || showAddExercise

    LaunchedEffect(Unit) {
        viewModel.confettiEvents.collect { event ->
            if (anyBlockingDialogOpen()) {
                pendingConfetti = event
            } else {
                confettiTrigger = event
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.fireworksEvents.collect { event ->
            if (anyBlockingDialogOpen()) {
                pendingFireworks = event
            } else {
                fireworksTrigger = event
            }
        }
    }

    // Все диалоги закрыты — запускаем отложенные эффекты.
    LaunchedEffect(exactInputFor, showAddExercise) {
        if (!anyBlockingDialogOpen()) {
            pendingConfetti?.let {
                confettiTrigger = it
                pendingConfetti = null
            }
            pendingFireworks?.let {
                fireworksTrigger = it
                pendingFireworks = null
            }
        }
    }

    LaunchedEffect(resetRequests) {
        resetRequests?.let { channel ->
            channel.receiveAsFlow().collect {
                viewModel.resetForTabReselect()
                runCatching { lazyListState.animateScrollToItem(0) }
            }
        }
    }
    val localExercises = remember { mutableStateListOf<TodayExerciseUi>() }
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        localExercises.add(to.index, localExercises.removeAt(from.index))
    }

    LaunchedEffect(state.exercises) {
        if (!reorderableState.isAnyItemDragging) {
            val oldIds = localExercises.map { it.exercise.id }
            val newIds = state.exercises.map { it.exercise.id }
            // Выполненная карточка уехала в конец (MOVE_DOWN): не даём списку
            // уехать за ней — запоминаем позицию и восстанавливаем её после перестановки.
            val restoreScroll = state.completedMode == CompletedEntriesMode.MOVE_DOWN &&
                oldIds.isNotEmpty() &&
                oldIds != newIds &&
                oldIds.toSet() == newIds.toSet()
            val savedIndex = lazyListState.firstVisibleItemIndex
            val savedOffset = lazyListState.firstVisibleItemScrollOffset

            localExercises.clear()
            localExercises.addAll(state.exercises)

            if (restoreScroll && localExercises.isNotEmpty()) {
                runCatching {
                    lazyListState.scrollToItem(
                        savedIndex.coerceIn(0, localExercises.lastIndex),
                        savedOffset
                    )
                }
            }
        }
    }

    fun persistOrder() {
        val ids = localExercises.map { it.exercise.id }
        if (ids != state.exercises.map { it.exercise.id }) {
            viewModel.persistExerciseOrder(ids)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text("Сегодня")
                            if (state.userName.isNotBlank()) {
                                Text(
                                    text = greetingWithName(
                                        hour = LocalTime.now().hour,
                                        name = state.userName,
                                        exclamation = false
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        FilterChip(
                            selected = state.filterMode == TodayFilterMode.BY_PLAN,
                            onClick = viewModel::toggleFilter,
                            label = {
                                Text(
                                    text = if (state.filterMode == TodayFilterMode.BY_PLAN) {
                                        "По плану"
                                    } else {
                                        "Все"
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                        Box {
                            IconButton(onClick = { sortMenuExpanded = true }) {
                                Text("⇅", style = MaterialTheme.typography.titleLarge)
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                SortSectionTitle("Порядок упражнений")
                                SortMenuItem(
                                    text = "Как в плане (вручную)",
                                    selected = state.orderMode == ExerciseOrderMode.MANUAL
                                ) {
                                    viewModel.setOrderMode(ExerciseOrderMode.MANUAL)
                                    sortMenuExpanded = false
                                }
                                SortMenuItem(
                                    text = "По имени (А–Я)",
                                    selected = state.orderMode == ExerciseOrderMode.NAME
                                ) {
                                    viewModel.setOrderMode(ExerciseOrderMode.NAME)
                                    sortMenuExpanded = false
                                }

                                HorizontalDivider()

                                SortSectionTitle("Выполненные")
                                SortMenuItem(
                                    text = "Оставлять на месте",
                                    selected = state.completedMode == CompletedEntriesMode.KEEP
                                ) {
                                    viewModel.setCompletedMode(CompletedEntriesMode.KEEP)
                                    sortMenuExpanded = false
                                }
                                SortMenuItem(
                                    text = "Опускать вниз списка",
                                    selected = state.completedMode == CompletedEntriesMode.MOVE_DOWN
                                ) {
                                    viewModel.setCompletedMode(CompletedEntriesMode.MOVE_DOWN)
                                    sortMenuExpanded = false
                                }
                                SortMenuItem(
                                    text = "Скрывать",
                                    selected = state.completedMode == CompletedEntriesMode.HIDE
                                ) {
                                    viewModel.setCompletedMode(CompletedEntriesMode.HIDE)
                                    sortMenuExpanded = false
                                }
                            }
                        }
                    }
                )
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
                if (state.exercises.isEmpty()) {
                    item {
                        val isRest = state.isRestDay
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (isRest) "Сегодня день отдыха" else "Нет упражнений по плану",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (isRest) {
                                        "По расписанию планов на сегодня нет."
                                    } else {
                                        "Добавьте упражнение или переключите фильтр на «Все»."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                items(localExercises, key = { it.exercise.id }) { item ->
                    ReorderableItem(reorderableState, key = item.exercise.id) { isDragging ->
                        val key = StopwatchKey(state.date.toEpochDay(), item.exercise.id)
                        TodayExerciseCard(
                            item = item,
                            date = state.date,
                            tiktokEnabled = state.tiktokEnabled,
                            isDragging = isDragging,
                            showDragHandle = state.orderMode == ExerciseOrderMode.MANUAL,
                            winterMode = state.winterMode,
                            showRemove = state.filterMode == TodayFilterMode.BY_PLAN &&
                                item.exercise.id in state.extraExerciseIds &&
                                (item.planned ?: 0L) == 0L && item.debt == 0L,
                            onRemove = { viewModel.removeExtraExercise(item.exercise.id) },
                            inputEnabled = !state.date.isAfter(LocalDate.now()),
                            stopwatch = stopwatches[key],
                            onAdd = { delta -> viewModel.addReps(item.exercise.id, delta) },
                            onExactInput = { exactInputFor = item },
                            onToggleStopwatch = {
                                viewModel.toggleStopwatch(key.epochDay, key.exerciseId, item.exercise.unit)
                            },
                            onResetStopwatch = {
                                viewModel.resetStopwatch(key.epochDay, key.exerciseId)
                            },
                            dragHandleModifier = if (state.orderMode == ExerciseOrderMode.MANUAL) {
                                Modifier.draggableHandle(onDragStopped = { persistOrder() })
                            } else {
                                Modifier
                            }
                        )
                    }
                }

                if (state.completedMode == CompletedEntriesMode.HIDE &&
                    (state.hiddenCompletedCount > 0 || state.showCompleted)
                ) {
                    item {
                        TextButton(onClick = viewModel::toggleShowCompleted) {
                            Text(
                                if (state.showCompleted) {
                                    "Скрыть выполненные"
                                } else {
                                    "Показать выполненные (${state.hiddenCompletedCount})"
                                }
                            )
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = { showAddExercise = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ Добавить упражнение на сегодня")
                    }
                }
            }
        }
    }

    // Праздничные эффекты: самый верхний слой, не перехватывают касания.
    ConfettiOverlay(
        trigger = confettiTrigger,
        modifier = Modifier.fillMaxSize(),
        onFinished = { confettiTrigger = null }
    )
    FireworksOverlay(
        trigger = fireworksTrigger,
        modifier = Modifier.fillMaxSize(),
        onFinished = { fireworksTrigger = null }
    )
    }

    exactInputFor?.let { item ->
        ExactInputDialog(
            exerciseName = item.exercise.name,
            unit = item.exercise.unit,
            timeFormat = item.exercise.timeFormat,
            initialDone = item.done,
            initialPlan = item.planned,
            doneEnabled = !state.date.isAfter(LocalDate.now()),
            onDismiss = { exactInputFor = null },
            onConfirm = { done, plan ->
                viewModel.setValues(item.exercise.id, done, plan)
                exactInputFor = null
            }
        )
    }

    if (showAddExercise) {
        AddExerciseToDayDialog(
            exercises = state.availableToAdd,
            onDismiss = { showAddExercise = false },
            onSelect = { exerciseId ->
                viewModel.addExtraExercise(exerciseId)
                showAddExercise = false
            }
        )
    }
}

@Composable
private fun SortSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
    )
}

@Composable
private fun SortMenuItem(text: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(if (selected) "✓ $text" else text) },
        onClick = onClick
    )
}

@Composable
private fun DateSelector(
    date: LocalDate,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit
) {
    val today = LocalDate.now()
    val weekday = remember(date) {
        when (date.dayOfWeek) {
            java.time.DayOfWeek.MONDAY -> "ПН"
            java.time.DayOfWeek.TUESDAY -> "ВТ"
            java.time.DayOfWeek.WEDNESDAY -> "СР"
            java.time.DayOfWeek.THURSDAY -> "ЧТ"
            java.time.DayOfWeek.FRIDAY -> "ПТ"
            java.time.DayOfWeek.SATURDAY -> "СБ"
            java.time.DayOfWeek.SUNDAY -> "ВС"
        }
    }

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
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "${date.format(DayDateFormat)} · $weekday",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }

        IconButton(onClick = onNext) { Text("›") }
        TextButton(onClick = onToday, enabled = date != today) { Text("Сегодня") }
    }
}

@Composable
private fun TodayExerciseCard(
    item: TodayExerciseUi,
    date: LocalDate,
    tiktokEnabled: Boolean,
    isDragging: Boolean,
    showDragHandle: Boolean,
    winterMode: Boolean,
    showRemove: Boolean,
    onRemove: () -> Unit,
    inputEnabled: Boolean,
    stopwatch: StopwatchState?,
    onAdd: (Long) -> Unit,
    onExactInput: () -> Unit,
    onToggleStopwatch: () -> Unit,
    onResetStopwatch: () -> Unit,
    dragHandleModifier: Modifier
) {
    val unit = item.exercise.unit
    val timeFormat = item.exercise.timeFormat
    val isTime = unit == ExerciseUnit.TIME
    var now by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    val stopwatchRunning = stopwatch?.isRunning == true

    LaunchedEffect(stopwatchRunning) {
        while (stopwatchRunning) {
            now = SystemClock.elapsedRealtime()
            delay(50)
        }
    }

    val approachElapsedMs = stopwatch?.elapsedMillis(now) ?: 0L
    val liveDoneMs = if (isTime) {
        liveTimeDoneMillis(
            doneMillis = item.done,
            approachElapsedMillis = approachElapsedMs,
            creditedMillis = stopwatch?.creditedMillis ?: 0L,
            stopwatchRunning = stopwatchRunning
        )
    } else {
        item.done
    }
    val progressText = if (isTime) {
        timeProgressText(liveDoneMs, item.planned, timeFormat, stopwatchRunning)
    } else {
        formatPair(item.done, item.planned, unit, timeFormat)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDragging) 8.dp else 1.dp)
    ) {
        Column {
            if (winterMode) {
                SnowCap(modifier = Modifier.fillMaxWidth())
            }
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
                if (item.debt > 0) {
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = "Долг: ${formatValueWithUnit(item.debt, unit, timeFormat)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .background(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(50)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (showRemove) {
                    IconButton(onClick = onRemove) { Text("×") }
                }
                if (showDragHandle) {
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
                    text = progressText,
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "нажмите для ввода",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            progressFraction(liveDoneMs, item.planned)?.let { fraction ->
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isTime) {
                StopwatchControls(
                    isRunning = stopwatchRunning,
                    approachElapsedMillis = approachElapsedMs,
                    enabled = inputEnabled,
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

            if (unit != ExerciseUnit.TIME) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickActions(unit).forEach { (delta, label) ->
                        OutlinedButton(
                            onClick = { onAdd(delta) },
                            enabled = inputEnabled,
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
}

/** -5 | +5 | +10 | +15 для повторов; -0.5 | +0.5 | +1 | +2 для км; шаг 50 м для метров. */
private fun quickActions(unit: ExerciseUnit): List<Pair<Long, String>> = when (unit) {
    ExerciseUnit.KILOMETERS ->
        listOf(-5L to "-0.5", 5L to "+0.5", 10L to "+1", 20L to "+2")

    ExerciseUnit.METERS ->
        listOf(-50L to "-50", 50L to "+50", 100L to "+100", 200L to "+200")

    else ->
        listOf(-5L to "-5", 5L to "+5", 10L to "+10", 15L to "+15")
}

@Composable
private fun StopwatchControls(
    isRunning: Boolean,
    approachElapsedMillis: Long,
    enabled: Boolean,
    onToggle: () -> Unit,
    onReset: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = onToggle,
            enabled = enabled,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(if (isRunning) "Пауза" else "Старт")
        }
        TextButton(
            onClick = onReset,
            enabled = enabled && approachElapsedMillis > 0L,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text("Сброс")
        }
        if (approachElapsedMillis > 0L) {
            Text(
                text = "Подход: ${TimeFormatUtils.formatStopwatch(approachElapsedMillis)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ExactInputDialog(
    exerciseName: String,
    unit: ExerciseUnit,
    timeFormat: TimeFormat,
    initialDone: Long,
    initialPlan: Long?,
    doneEnabled: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (done: Long, plan: Long?) -> Unit
) {
    val isTime = unit == ExerciseUnit.TIME
    var doneText by remember { mutableStateOf(if (isTime) "" else formatUnitInput(initialDone, unit)) }
    var planText by remember {
        mutableStateOf(
            if (isTime) "" else initialPlan?.let { formatUnitInput(it, unit) }.orEmpty()
        )
    }
    val doneTime = rememberTimeFieldState(if (isTime) initialDone else null)
    val planTime = rememberTimeFieldState(if (isTime) initialPlan else null)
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
                if (isTime) {
                    Text("Сделано", style = MaterialTheme.typography.labelLarge)
                    TimeFieldsInput(
                        state = doneTime,
                        enabled = doneEnabled,
                        firstFieldFocusRequester = focusRequester,
                        format = timeFormat
                    )
                    Text("План (пусто = нет)", style = MaterialTheme.typography.labelLarge)
                    TimeFieldsInput(state = planTime, format = timeFormat)
                } else {
                    OutlinedTextField(
                        value = doneText,
                        onValueChange = { doneText = filterUnitInput(it, unit) },
                        label = { Text("Сделано (${unit.shortLabel})") },
                        enabled = doneEnabled,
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
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (isTime) {
                        onConfirm(
                            doneTime.toMillis(timeFormat),
                            if (planTime.isBlank(timeFormat)) {
                                null
                            } else {
                                planTime.toMillis(timeFormat)
                            }
                        )
                    } else {
                        onConfirm(
                            parseUnitValue(doneText, unit) ?: 0L,
                            parseUnitValue(planText, unit)
                        )
                    }
                }
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun AddExerciseToDayDialog(
    exercises: List<Exercise>,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Добавить на сегодня") },
        text = {
            if (exercises.isEmpty()) {
                Text("Все активные упражнения уже на экране.")
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    exercises.forEach { exercise ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(exercise.id) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = exercise.name,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = exercise.unit.shortLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}
