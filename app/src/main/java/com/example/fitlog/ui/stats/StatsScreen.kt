package com.example.fitlog.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.ui.common.DayDateFormat
import com.example.fitlog.ui.common.DropdownField
import com.example.fitlog.ui.common.SnowCapped
import com.example.fitlog.ui.common.ShortDayDateFormat
import com.example.fitlog.ui.common.formatUnitValue
import com.example.fitlog.ui.common.formatValueWithUnit
import com.example.fitlog.ui.debt.DebtContent
import com.example.fitlog.ui.debt.DebtHistoryDialog
import com.example.fitlog.ui.debt.DebtViewModel
import com.example.fitlog.ui.debt.ExerciseDebtUi
import java.time.LocalDate
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.receiveAsFlow

private const val SUB_TAB_STATS = 0
private const val SUB_TAB_DEBTS = 1

/**
 * Раздел «два в одном»: подвкладка «Статистика» (графики, рекорды,
 * лучший день) и подвкладка «Долги» (активные долги и хронология).
 * Повторный тап по вкладке нижней навигации возвращает на «Статистику»
 * и прокручивает список в начало.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    statsViewModel: StatsViewModel,
    debtViewModel: DebtViewModel,
    resetRequests: ReceiveChannel<Unit>? = null
) {
    val state by statsViewModel.uiState.collectAsState()
    val debtState by debtViewModel.uiState.collectAsState()
    var selectedDebt by remember { mutableStateOf<ExerciseDebtUi?>(null) }
    var subTab by rememberSaveable { mutableStateOf(SUB_TAB_STATS) }
    val statsListState = rememberLazyListState()
    val debtListState = rememberLazyListState()

    LaunchedEffect(resetRequests) {
        resetRequests?.let { channel ->
            channel.receiveAsFlow().collect {
                subTab = SUB_TAB_STATS
                runCatching { statsListState.animateScrollToItem(0) }
                runCatching { debtListState.animateScrollToItem(0) }
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Статистика") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                SegmentedButton(
                    selected = subTab == SUB_TAB_STATS,
                    onClick = { subTab = SUB_TAB_STATS },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    label = { Text("Статистика", maxLines = 1) }
                )
                SegmentedButton(
                    selected = subTab == SUB_TAB_DEBTS,
                    onClick = { subTab = SUB_TAB_DEBTS },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    label = { Text("Долги", maxLines = 1) }
                )
            }
            when (subTab) {
                SUB_TAB_STATS -> StatsContent(
                    state = state,
                    viewModel = statsViewModel,
                    listState = statsListState
                )
                else -> DebtContent(
                    state = debtState,
                    listState = debtListState,
                    onSelectExercise = { selectedDebt = it }
                )
            }
        }
    }

    selectedDebt?.let { exercise ->
        DebtHistoryDialog(
            exercise = exercise,
            events = debtState.history[exercise.exerciseId].orEmpty(),
            onDismiss = { selectedDebt = null }
        )
    }
}

@Composable
private fun StatsContent(
    state: StatsUiState,
    viewModel: StatsViewModel,
    listState: androidx.compose.foundation.lazy.LazyListState
) {
    if (state.isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PeriodChipsRow(state, onPeriodSelect = viewModel::setPeriod)
                if (state.showPeriodNavigation) {
                    PeriodNavigationRow(
                        label = state.periodLabel,
                        canGoNext = state.canGoNextPeriod,
                        onPrevious = viewModel::goToPreviousPeriod,
                        onNext = viewModel::goToNextPeriod
                    )
                }
            }
        }
        item { ChartCard(state, viewModel) }
        item { BestDayCard(state) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryCard(
                    title = "Активных дней",
                    value = state.activeDays.toString(),
                    modifier = Modifier.weight(1f),
                    winterMode = state.winterMode
                )
                SummaryCard(
                    title = "Серия дней подряд",
                    value = "${state.streakDays}",
                    modifier = Modifier.weight(1f),
                    winterMode = state.winterMode
                )
            }
        }
        item {
            Text(
                text = "Личные рекорды за период",
                style = MaterialTheme.typography.titleMedium
            )
        }
        if (state.records.isEmpty()) {
            item {
                Text(
                    text = "Нет активных упражнений",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        } else {
            items(state.records, key = { it.exercise.id }) { record ->
                RecordCard(record)
            }
        }
    }
}

@Composable
private fun PeriodChipsRow(state: StatsUiState, onPeriodSelect: (StatsPeriod) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StatsPeriod.entries.forEach { period ->
            val selected = state.period == period
            Surface(
                onClick = { onPeriodSelect(period) },
                shape = RoundedCornerShape(8.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                contentColor = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                )
            ) {
                Text(
                    text = period.label,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun PeriodNavigationRow(
    label: String,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onPrevious) {
            Text(
                text = "‹",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onNext, enabled = canGoNext) {
            Text(
                text = "›",
                style = MaterialTheme.typography.titleLarge,
                color = if (canGoNext) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            )
        }
    }
}

@Composable
private fun BestDayCard(state: StatsUiState) {
    SnowCapped(enabled = state.winterMode, modifier = Modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Самый спортивный день",
                    style = MaterialTheme.typography.titleSmall
                )
                val best = state.bestDay
                if (best == null) {
                    Text(
                        text = "За период нет тренировок",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else {
                    Text(
                        text = LocalDate.ofEpochDay(best.dayEpochDay).format(DayDateFormat),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Упражнений выполнено: ${best.completedPlanCount} · " +
                            "записей: ${best.activeEntryCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    winterMode: Boolean
) {
    SnowCapped(enabled = winterMode, modifier = modifier) {
        Card(modifier = modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ChartCard(state: StatsUiState, viewModel: StatsViewModel) {
    val chartExercise = state.exercises.firstOrNull { it.id == state.chartExerciseId }
    val unit = chartExercise?.unit
    val timeFormat = chartExercise?.timeFormat
        ?: com.example.fitlog.domain.model.TimeFormat.MINUTES_SECONDS

    // По умолчанию выбран самый свежий день справа; сбрасывается при смене периода/упражнения.
    var selectedBar by remember(state.chartDays) { mutableStateOf(state.chartDays.lastOrNull()) }

    val axisValueLabel: (Long) -> String = if (unit == null) {
        { value -> value.toString() }
    } else {
        { value -> formatUnitValue(value, unit, timeFormat) }
    }
    val detailValueLabel: (Long) -> String = when (unit) {
        null -> { value -> "выполнено записей: $value" }
        else -> { value -> formatValueWithUnit(value, unit, timeFormat) }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            val chartOptions: List<Pair<Long?, String>> = buildList {
                add(null to "Все упражнения")
                state.exercises.forEach { add(it.id to it.name) }
            }
            DropdownField(
                label = "Упражнение",
                selected = state.chartExerciseId,
                options = chartOptions,
                onSelect = viewModel::setChartExercise
            )
            Spacer(Modifier.height(10.dp))
            val hint = selectedBar?.let { bar ->
                val date = LocalDate.ofEpochDay(bar.dayEpochDay).format(DayDateFormat)
                "$date · ${detailValueLabel(bar.value)}"
            } ?: "Нажмите на столбец, чтобы увидеть точное значение"
            Text(
                text = hint,
                style = MaterialTheme.typography.labelMedium,
                color = if (selectedBar == null) {
                    MaterialTheme.colorScheme.outline
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.fillMaxWidth(),
                textAlign = if (selectedBar == null) TextAlign.Start else TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            if (state.chartDays.isEmpty()) {
                Text(
                    text = "Нет данных за период",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                StatsBarChart(
                    days = state.chartDays,
                    axisValueLabel = axisValueLabel,
                    dateLabel = { day -> LocalDate.ofEpochDay(day).format(ShortDayDateFormat) },
                    selectedDayEpochDay = selectedBar?.dayEpochDay,
                    onBarTap = { bar -> selectedBar = bar }
                )
            }
        }
    }
}

@Composable
private fun RecordCard(record: ExerciseRecordUi) {
    val exercise = record.exercise
    val unit = exercise.unit
    val timeFormat = exercise.timeFormat
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                if (record.record.bestDayEpochDay != null) {
                    Text(
                        text = LocalDate.ofEpochDay(record.record.bestDayEpochDay)
                            .format(ShortDayDateFormat),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            if (record.record.bestValue <= 0L) {
                Text(
                    text = "За период нет данных",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            } else {
                Text(
                    text = "Рекорд за день: " +
                        formatValueWithUnit(record.record.bestValue, unit, timeFormat),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Всего за период: " +
                        formatValueWithUnit(record.record.total, unit, timeFormat),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
