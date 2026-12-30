package com.example.fitlog.ui.imports

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.parser.ParseResult
import com.example.fitlog.domain.parser.ParsedDay
import com.example.fitlog.domain.parser.ParsedEntry
import com.example.fitlog.domain.parser.UnrecognizedLine
import com.example.fitlog.ui.common.DayDateFormat
import com.example.fitlog.ui.common.formatEntryValues

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(viewModel: ImportViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeMessage()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Импорт") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Text("‹") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            val result = state.result
            if (result != null) {
                Surface(shadowElevation = 8.dp) {
                    Button(
                        onClick = viewModel::import,
                        enabled = !state.isImporting && result.days.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            if (state.isImporting) {
                                "Импортирую…"
                            } else {
                                "Импортировать в базу (${result.entryCount} записей)"
                            }
                        )
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = state.text,
                    onValueChange = viewModel::onTextChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Текст из блокнота") },
                    placeholder = { Text("26.12\n60/60 биц\n27.12 ✅\n45/60 биц") },
                    minLines = 8,
                    maxLines = 16
                )
            }

            item {
                Button(
                    onClick = viewModel::parse,
                    enabled = state.text.isNotBlank() && !state.isParsing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.isParsing) "Разбираю…" else "Разобрать")
                }
            }

            val result = state.result
            if (result != null) {
                item { ImportSummary(result) }

                item {
                    Text(
                        text = "Без алиаса упражнение выбирается по полной дате: " +
                            "до 04.06.2025 включительно — Бицепс с гантелями, " +
                            "с 05.06.2025 — Отжимания.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                if (result.isEmpty) {
                    item {
                        Text(
                            text = "Ничего не удалось разобрать. Проверьте формат строк.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                if (result.days.isNotEmpty()) {
                    item { SectionTitle("Предпросмотр дней") }
                    items(result.days, key = { it.date.toEpochDay() }) { day ->
                        PreviewDayCard(day)
                    }
                }

                if (result.unrecognizedLines.isNotEmpty()) {
                    item { SectionTitle("Нераспознанные строки", isError = true) }
                    items(result.unrecognizedLines) { line ->
                        UnrecognizedCard(line)
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportSummary(result: ParseResult) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Разобрано", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "Дней: ${result.days.size} · записей: ${result.entryCount} · " +
                    "нераспознано: ${result.unrecognizedLines.size}",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun PreviewDayCard(day: ParsedDay) {
    val borderColor = if (day.ambiguousDate) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val containerColor = if (day.ambiguousDate) {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.30f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = day.date.format(DayDateFormat),
                    style = MaterialTheme.typography.titleSmall
                )
                if (day.ambiguousDate) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "⚠ дата без месяца",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(day.status.marker())
            }

            day.note?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            day.entries.forEach { entry -> EntryPreview(entry) }

            if (day.entries.isEmpty()) {
                Text(
                    text = "День-заглушка без записей",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
private fun EntryPreview(entry: ParsedEntry) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = entry.exerciseName ?: "Не распознано",
                style = MaterialTheme.typography.bodyMedium,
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
        if (entry.usedDefaultExercise) {
            Text(
                text = "упражнение по умолчанию",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
private fun UnrecognizedCard(line: UnrecognizedLine) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = line.rawLine,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = line.reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            line.nearDate?.let { date ->
                Text(
                    text = "рядом с ${date.format(DayDateFormat)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, isError: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = if (isError) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    )
}

private fun DayStatus.marker(): String = when (this) {
    DayStatus.CLOSED -> "✅"
    DayStatus.OPEN -> "⭕"
    DayStatus.NONE -> ""
}
