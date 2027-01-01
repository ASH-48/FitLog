package com.example.fitlog.ui.plans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.PlannedExercise
import com.example.fitlog.domain.model.TimeFormat
import com.example.fitlog.ui.common.SnowCapped
import com.example.fitlog.ui.common.TimeFieldsInput
import com.example.fitlog.ui.common.filterUnitInput
import com.example.fitlog.ui.common.formatUnitInput
import com.example.fitlog.ui.common.formatValueWithUnit
import com.example.fitlog.ui.common.parseUnitValue
import com.example.fitlog.ui.common.rememberTimeFieldState
import java.time.DayOfWeek

internal data class PlanEditorTarget(
    val scope: String,
    val dayOfWeek: Int,
    val title: String,
    val existing: PlannedExercise? = null
)

/** Диалог подтверждения очистки плана. */
@Composable
internal fun ClearPlanConfirmDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Очистить план?") },
        text = { Text("Все упражнения из этого расписания будут удалены.") },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm()
                    onDismiss()
                }
            ) { Text("Очистить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
internal fun DayPlanCard(
    title: String,
    exercises: List<Exercise>,
    plan: List<PlannedExercise>,
    showRestDay: Boolean,
    isRestDay: Boolean,
    winterMode: Boolean = false,
    onClearPlan: (() -> Unit)? = null,
    onRestDayChange: (Boolean) -> Unit,
    onAdd: () -> Unit,
    onEdit: (PlannedExercise) -> Unit,
    onDelete: (Long) -> Unit
) {
    var showClearConfirm by remember { mutableStateOf(false) }

    if (showClearConfirm && onClearPlan != null) {
        ClearPlanConfirmDialog(
            onDismiss = { showClearConfirm = false },
            onConfirm = onClearPlan
        )
    }

    SnowCapped(enabled = winterMode, modifier = Modifier.fillMaxWidth()) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (onClearPlan != null && plan.isNotEmpty()) {
                    IconButton(onClick = { showClearConfirm = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Очистить план")
                    }
                }
                if (showRestDay) {
                    Text("Отдых", style = MaterialTheme.typography.labelSmall)
                    Switch(checked = isRestDay, onCheckedChange = onRestDayChange)
                }
            }

            if (isRestDay) {
                Text(
                    text = "Выходной: план не задаётся, долг не начисляется.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            } else {
                plan.forEach { planned ->
                    val exercise = exercises.firstOrNull { it.id == planned.exerciseId }
                    val name = exercise?.name ?: "Упражнение ${planned.exerciseId}"
                    val unit = exercise?.unit ?: ExerciseUnit.REPS
                    val timeFormat = exercise?.timeFormat ?: TimeFormat.MINUTES_SECONDS
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEdit(planned) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatValueWithUnit(planned.reps, unit, timeFormat),
                            style = MaterialTheme.typography.titleSmall
                        )
                        IconButton(onClick = { onDelete(planned.exerciseId) }) {
                            Text("×")
                        }
                    }
                }

                if (plan.isEmpty()) {
                    Text(
                        text = "Нет упражнений",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                    Text("+ Добавить упражнение")
                }
            }
        }
    }
    }
}

@Composable
internal fun PlanExerciseDialog(
    target: PlanEditorTarget,
    exercises: List<Exercise>,
    onDismiss: () -> Unit,
    onConfirm: (exerciseId: Long, reps: Long) -> Unit
) {
    var exerciseId by remember {
        mutableStateOf(target.existing?.exerciseId ?: exercises.firstOrNull()?.id)
    }
    val selectedExercise = exercises.firstOrNull { it.id == exerciseId }
    val selectedUnit = selectedExercise?.unit ?: ExerciseUnit.REPS
    val selectedTimeFormat = selectedExercise?.timeFormat ?: TimeFormat.MINUTES_SECONDS
    val isTime = selectedUnit == ExerciseUnit.TIME
    var repsText by remember {
        mutableStateOf(
            if (isTime) "" else target.existing?.reps
                ?.let { formatUnitInput(it, selectedUnit) }
                .orEmpty()
        )
    }
    val repsTime = rememberTimeFieldState(
        if (isTime) target.existing?.reps else null
    )
    var expanded by remember { mutableStateOf(false) }

    val parsedValue: Long? = if (isTime) {
        if (repsTime.isBlank(selectedTimeFormat)) {
            null
        } else {
            repsTime.toMillis(selectedTimeFormat)
        }
    } else {
        parseUnitValue(repsText, selectedUnit)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(target.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    OutlinedButton(
                        onClick = { expanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            selectedExercise?.name ?: "Выбрать упражнение"
                        )
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        exercises.forEach { exercise ->
                            DropdownMenuItem(
                                text = { Text(exercise.name) },
                                onClick = {
                                    if (exerciseId != exercise.id) {
                                        exerciseId = exercise.id
                                        repsText = ""
                                        repsTime.clear()
                                    }
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                if (isTime) {
                    Text(
                        text = when (selectedTimeFormat) {
                            TimeFormat.HOURS_MINUTES -> "Значение (Час : Мин)"
                            TimeFormat.HOURS_MINUTES_SECONDS -> "Значение (Час : Мин : Сек)"
                            else -> "Значение (Мин : Сек : Мс)"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                    TimeFieldsInput(state = repsTime, format = selectedTimeFormat)
                } else {
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { repsText = filterUnitInput(it, selectedUnit) },
                        label = {
                            Text(
                                text = "Значение (${selectedUnit.shortLabel})",
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (selectedUnit == ExerciseUnit.KILOMETERS) {
                                KeyboardType.Decimal
                            } else {
                                KeyboardType.Number
                            }
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    exerciseId?.let { id ->
                        parsedValue?.let { reps ->
                            onConfirm(id, reps)
                        }
                    }
                },
                enabled = exerciseId != null && (parsedValue ?: 0L) > 0L
            ) {
                Text(if (target.existing == null) "Добавить" else "Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

internal fun DayOfWeek.russianName(): String = when (this) {
    DayOfWeek.MONDAY -> "Понедельник"
    DayOfWeek.TUESDAY -> "Вторник"
    DayOfWeek.WEDNESDAY -> "Среда"
    DayOfWeek.THURSDAY -> "Четверг"
    DayOfWeek.FRIDAY -> "Пятница"
    DayOfWeek.SATURDAY -> "Суббота"
    DayOfWeek.SUNDAY -> "Воскресенье"
}
