package com.example.fitlog.ui.debt

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.fitlog.domain.model.DebtMode
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import com.example.fitlog.domain.usecase.DebtEvent
import com.example.fitlog.domain.usecase.DebtEventKind
import com.example.fitlog.ui.common.DayDateFormat
import com.example.fitlog.ui.common.SnowCapped
import com.example.fitlog.ui.common.formatValueWithUnit
import java.time.LocalDate
import kotlinx.coroutines.flow.receiveAsFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtScreen(
    viewModel: DebtViewModel,
    resetRequests: kotlinx.coroutines.channels.ReceiveChannel<Unit>? = null
) {
    val state by viewModel.uiState.collectAsState()
    var selectedExercise by remember { mutableStateOf<ExerciseDebtUi?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(resetRequests) {
        resetRequests?.let { channel ->
            channel.receiveAsFlow().collect {
                runCatching { listState.animateScrollToItem(0) }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Долги") })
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
                state = listState,
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    TotalDebtCard(
                        totals = state.totalsByUnit,
                        timeFormat = state.totalTimeFormat,
                        debtMode = state.debtMode,
                        winterMode = state.winterMode
                    )
                }
                items(state.debts, key = { it.exerciseId }) { debt ->
                    DebtRow(debtUi = debt, winterMode = state.winterMode, onClick = { selectedExercise = debt })
                }
                item {
                    Text(
                        text = "Долг считается по записям «сделано/план» отдельно для каждого упражнения. " +
                            "Маркеры ✅ и ⭕ на расчёт не влияют. Нажмите на упражнение, чтобы увидеть историю.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }

    selectedExercise?.let { exercise ->
        DebtHistoryDialog(
            exercise = exercise,
            events = state.history[exercise.exerciseId].orEmpty(),
            onDismiss = { selectedExercise = null }
        )
    }
}

@Composable
private fun TotalDebtCard(
    totals: Map<ExerciseUnit, Long>,
    timeFormat: TimeFormat,
    debtMode: DebtMode,
    winterMode: Boolean
) {
    SnowCapped(enabled = winterMode, modifier = Modifier.fillMaxWidth()) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (debtMode == DebtMode.WEEKLY) "Долг недели" else "Общий долг",
                style = MaterialTheme.typography.titleSmall
            )
            if (totals.isEmpty()) {
                Text(
                    text = "0",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            } else if (totals.size == 1) {
                val (unit, value) = totals.entries.single()
                Text(
                    text = formatValueWithUnit(value, unit, timeFormat),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            } else {
                Column {
                    totals.forEach { (unit, value) ->
                        Text(
                            text = formatValueWithUnit(value, unit, timeFormat),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            if (debtMode == DebtMode.WEEKLY) {
                Text(
                    text = "Считается с понедельника по воскресенье",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
    }
}

@Composable
private fun DebtRow(debtUi: ExerciseDebtUi, winterMode: Boolean, onClick: () -> Unit) {
    SnowCapped(enabled = winterMode, modifier = Modifier.fillMaxWidth()) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = debtUi.name,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatValueWithUnit(debtUi.debt, debtUi.unit, debtUi.timeFormat),
                style = MaterialTheme.typography.titleMedium,
                color = if (debtUi.debt > 0L) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
        }
    }
    }
}

@Composable
private fun DebtHistoryDialog(
    exercise: ExerciseDebtUi,
    events: List<DebtEvent>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(exercise.name) },
        text = {
            if (events.isEmpty()) {
                Text("По этому упражнению ещё не было начислений долга.")
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Текущий долг: " +
                            formatValueWithUnit(exercise.debt, exercise.unit, exercise.timeFormat),
                        style = MaterialTheme.typography.titleSmall
                    )
                    events.forEach { event ->
                        DebtEventRow(event, exercise.unit, exercise.timeFormat)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}

@Composable
private fun DebtEventRow(
    event: DebtEvent,
    unit: ExerciseUnit,
    timeFormat: TimeFormat
) {
    val isDeficit = event.kind == DebtEventKind.DEFICIT
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = LocalDate.ofEpochDay(event.dayEpochDay).format(DayDateFormat),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (isDeficit) {
                    "+${formatValueWithUnit(event.amount, unit, timeFormat)}"
                } else {
                    "−${formatValueWithUnit(event.amount, unit, timeFormat)}"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isDeficit) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
        }
        Text(
            text = if (isDeficit) "долг появился" else "погашено тренировкой",
            style = MaterialTheme.typography.bodySmall
        )
        if (event.rawLine.isNotBlank()) {
            Text(
                text = event.rawLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (event.closedDayEpochDays.isNotEmpty()) {
            Text(
                text = "закрыты дни: " + event.closedDayEpochDays.joinToString { day ->
                    LocalDate.ofEpochDay(day).format(DayDateFormat)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = "долг после: ${formatValueWithUnit(event.debtAfter, unit, timeFormat)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline
        )
    }
}
