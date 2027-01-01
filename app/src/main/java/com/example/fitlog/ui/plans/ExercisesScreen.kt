package com.example.fitlog.ui.plans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import com.example.fitlog.domain.model.isExerciseUnitLocked
import com.example.fitlog.ui.common.DropdownField

private data class ExerciseEditorTarget(val exercise: Exercise? = null)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisesScreen(viewModel: PlansViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    var editorTarget by remember { mutableStateOf<ExerciseEditorTarget?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Упражнения") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Text("‹") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { editorTarget = ExerciseEditorTarget(null) }) {
                Text("+", style = MaterialTheme.typography.headlineMedium)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 16.dp,
                end = 16.dp,
                bottom = 80.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val ordered = state.exercises.sortedWith(
                compareBy({ it.isArchived }, { it.sortOrder }, { it.id })
            )
            items(ordered, key = { it.id }) { exercise ->
                ExerciseManageRow(
                    exercise = exercise,
                    aliases = state.aliasesByExercise[exercise.id].orEmpty(),
                    onClick = { editorTarget = ExerciseEditorTarget(exercise) }
                )
            }
        }
    }

    editorTarget?.let { target ->
        val unitLocked = target.exercise?.let { exercise ->
            isExerciseUnitLocked(
                exerciseId = exercise.id,
                entryCount = state.exerciseEntryCounts[exercise.id] ?: 0
            )
        } == true
        ExerciseEditorDialog(
            exercise = target.exercise,
            aliases = target.exercise
                ?.let { state.aliasesByExercise[it.id] }
                .orEmpty(),
            unitLocked = unitLocked,
            onDismiss = { editorTarget = null },
            onSave = { name, aliases, unit, timeFormat ->
                viewModel.saveExercise(target.exercise?.id, name, aliases, unit, timeFormat)
                editorTarget = null
            },
            onArchivedChange = target.exercise?.let { exercise ->
                { archived: Boolean -> viewModel.setExerciseArchived(exercise.id, archived) }
            }
        )
    }
}

@Composable
private fun ExerciseManageRow(
    exercise: Exercise,
    aliases: List<String>,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (exercise.isArchived) {
                    Text(
                        text = "архив",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
            Text(
                text = if (exercise.unit == ExerciseUnit.TIME) {
                    "Единица: ${exercise.unit.title} (${exercise.timeFormat.title})"
                } else {
                    "Единица: ${exercise.unit.title}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (aliases.isNotEmpty()) {
                Text(
                    text = "Алиасы: ${aliases.joinToString()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
private fun ExerciseEditorDialog(
    exercise: Exercise?,
    aliases: List<String>,
    unitLocked: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, aliases: String, unit: ExerciseUnit, timeFormat: TimeFormat) -> Unit,
    onArchivedChange: ((Boolean) -> Unit)? = null
) {
    var name by remember { mutableStateOf(exercise?.name.orEmpty()) }
    var aliasesText by remember { mutableStateOf(aliases.joinToString(", ")) }
    var unit by remember { mutableStateOf(exercise?.unit ?: ExerciseUnit.REPS) }
    var timeFormat by remember {
        mutableStateOf(
            TimeFormat.forPicker(exercise?.timeFormat ?: TimeFormat.MINUTES_SECONDS)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (exercise == null) "Новое упражнение" else "Упражнение") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = aliasesText,
                    onValueChange = { aliasesText = it },
                    label = { Text("Сокращения через запятую") },
                    supportingText = { Text("Например: бег, пл") },
                    singleLine = true
                )
                Text("Единица измерения", style = MaterialTheme.typography.labelLarge)
                DropdownField(
                    label = "Единица измерения",
                    selected = unit,
                    options = ExerciseUnit.values().map { it to it.title },
                    onSelect = { if (!unitLocked) unit = it },
                    enabled = !unitLocked
                )
                if (unitLocked) {
                    Text(
                        text = "Единицу нельзя изменить: по упражнению уже есть записи",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (unit == ExerciseUnit.TIME) {
                    Text("Точность времени", style = MaterialTheme.typography.labelLarge)
                    DropdownField(
                        label = "Точность времени",
                        selected = timeFormat,
                        options = TimeFormat.pickerValues.map { it to it.title },
                        onSelect = { timeFormat = it }
                    )
                }
                if (exercise != null && onArchivedChange != null) {
                    TextButton(
                        onClick = {
                            onArchivedChange(!exercise.isArchived)
                            onDismiss()
                        }
                    ) {
                        Text(
                            if (exercise.isArchived) {
                                "Вернуть из архива"
                            } else {
                                "Архивировать"
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, aliasesText, unit, timeFormat) },
                enabled = name.isNotBlank()
            ) {
                Text(if (exercise == null) "Добавить" else "Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}
