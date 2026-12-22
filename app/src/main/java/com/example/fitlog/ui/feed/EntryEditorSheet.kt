package com.example.fitlog.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.ui.common.DayDateFormat
import com.example.fitlog.ui.common.DropdownField
import com.example.fitlog.ui.common.filterUnitInput
import com.example.fitlog.ui.common.formatUnitInput
import com.example.fitlog.ui.common.parseUnitValue
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.delay

data class EntryDraft(
    val epochDay: Long,
    val exerciseId: Long?,
    val done: Int?,
    val planned: Int?,
    val debtApplied: List<Int> = emptyList(),
    val note: String? = null
)

sealed interface EntryEditorMode {
    data object Add : EntryEditorMode
    data class Edit(val entryId: Long) : EntryEditorMode
}

/**
 * Единый BottomSheet для добавления и редактирования записи.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryEditorSheet(
    mode: EntryEditorMode,
    initial: EntryDraft,
    exercises: List<Exercise>,
    onDismiss: () -> Unit,
    onSave: (EntryDraft) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialExerciseId = initial.exerciseId ?: exercises.firstOrNull()?.id
    val initialUnit = exercises.firstOrNull { it.id == initialExerciseId }?.unit
        ?: ExerciseUnit.REPS

    var date by remember { mutableStateOf(LocalDate.ofEpochDay(initial.epochDay)) }
    var exerciseId by remember { mutableStateOf(initialExerciseId) }
    var doneText by remember {
        mutableStateOf(initial.done?.let { formatUnitInput(it, initialUnit) }.orEmpty())
    }
    var plannedText by remember {
        mutableStateOf(initial.planned?.let { formatUnitInput(it, initialUnit) }.orEmpty())
    }
    var bracketsText by remember {
        mutableStateOf(
            initial.debtApplied.sum()
                .takeIf { it > 0 }
                ?.let { formatUnitInput(it, initialUnit) }
                .orEmpty()
        )
    }
    var noteText by remember { mutableStateOf(initial.note.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val unit = exercises.firstOrNull { it.id == exerciseId }?.unit ?: ExerciseUnit.REPS
    val done = parseUnitValue(doneText, unit)
    val planned = parseUnitValue(plannedText, unit)

    val doneFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // Даём BottomSheet доехать до места, иначе фокус теряется.
        delay(350)
        doneFocusRequester.requestFocus()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (mode is EntryEditorMode.Add) "Новая запись" else "Редактирование записи",
                style = MaterialTheme.typography.titleLarge
            )

            // ---- дата -----------------------------------------------------
            if (mode is EntryEditorMode.Add) {
                val today = LocalDate.now()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = { date = date.minusDays(1) }) { Text("‹") }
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
                    IconButton(onClick = { date = date.plusDays(1) }) { Text("›") }
                    IconButton(onClick = { showDatePicker = true }) { Text("📅") }
                }
            } else {
                Text(
                    text = "Дата: ${date.format(DayDateFormat)}",
                    style = MaterialTheme.typography.titleSmall
                )
            }

            // ---- упражнение -----------------------------------------------
            val selectableExercises = exercises.filter {
                !it.isArchived || it.id == exerciseId
            }
            DropdownField(
                label = "Упражнение",
                selected = exerciseId ?: -1L,
                options = selectableExercises.map { it.id to it.name },
                onSelect = { exerciseId = it }
            )

            // ---- сделано / план -------------------------------------------
            val keyboardType = if (unit == ExerciseUnit.KILOMETERS) {
                KeyboardType.Decimal
            } else {
                KeyboardType.Number
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = doneText,
                    onValueChange = { doneText = filterUnitInput(it, unit) },
                    label = { Text("Сделано (${unit.shortLabel})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(doneFocusRequester)
                )
                OutlinedTextField(
                    value = plannedText,
                    onValueChange = { plannedText = filterUnitInput(it, unit) },
                    label = {
                        Text(
                            text = "План (${unit.shortLabel})",
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    trailingIcon = {
                        if (plannedText.isNotEmpty()) {
                            IconButton(onClick = { plannedText = "" }) { Text("×") }
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // ---- заметка ---------------------------------------------------
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Заметка") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // ---- скобки из старых импортированных записей --------------------
            if (mode is EntryEditorMode.Edit) {
                OutlinedTextField(
                    value = bracketsText,
                    onValueChange = { bracketsText = filterUnitInput(it, unit) },
                    label = { Text("Скобки долга (${unit.shortLabel}, сумма)") },
                    supportingText = { Text("Опционально, для старых импортированных записей") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (unit == ExerciseUnit.KILOMETERS) {
                            KeyboardType.Decimal
                        } else {
                            KeyboardType.Number
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // ---- действия --------------------------------------------------
            Button(
                onClick = {
                    val applied = if (mode is EntryEditorMode.Edit) {
                        parseUnitValue(bracketsText, unit)
                            ?.takeIf { it > 0 }
                            ?.let { listOf(it) }
                            .orEmpty()
                    } else {
                        emptyList()
                    }
                    onSave(
                        EntryDraft(
                            epochDay = date.toEpochDay(),
                            exerciseId = exerciseId,
                            done = done,
                            planned = planned,
                            debtApplied = applied,
                            note = noteText.takeIf { it.isNotBlank() }
                        )
                    )
                },
                enabled = exerciseId != null && (done != null || planned != null),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (mode is EntryEditorMode.Add) "Добавить" else "Сохранить")
            }

            if (onDelete != null) {
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Удалить запись", color = MaterialTheme.colorScheme.error)
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = date
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            date = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Отмена") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
