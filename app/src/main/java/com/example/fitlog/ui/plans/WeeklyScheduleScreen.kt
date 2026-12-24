package com.example.fitlog.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fitlog.domain.model.DayPlan
import com.example.fitlog.domain.model.PlanScope
import java.time.DayOfWeek

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyScheduleScreen(viewModel: PlansViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    var editorTarget by remember { mutableStateOf<PlanEditorTarget?>(null) }
    var showClearWeekConfirm by remember { mutableStateOf(false) }
    val hasAnyWeeklyExercises = state.schedule.weekly.values.any { it.exercises.isNotEmpty() }

    if (showClearWeekConfirm) {
        ClearPlanConfirmDialog(
            onDismiss = { showClearWeekConfirm = false },
            onConfirm = { viewModel.clearWeeklyPlan() }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Расписание недели") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Text("‹") }
                },
                actions = {
                    if (hasAnyWeeklyExercises) {
                        IconButton(onClick = { showClearWeekConfirm = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Очистить план")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(DayOfWeek.values().toList()) { dayOfWeek ->
                val dayPlan = state.schedule.weekly[dayOfWeek] ?: DayPlan(dayOfWeek)
                DayPlanCard(
                    title = dayOfWeek.russianName(),
                    exercises = state.exercises,
                    plan = dayPlan.exercises,
                    showRestDay = true,
                    isRestDay = dayPlan.isRestDay,
                    winterMode = state.settings.winterMode,
                    onClearPlan = { viewModel.clearWeeklyDay(dayOfWeek.value) },
                    onRestDayChange = { viewModel.setRestDay(dayOfWeek, it) },
                    onAdd = {
                        editorTarget = PlanEditorTarget(
                            scope = PlanScope.WEEKLY,
                            dayOfWeek = dayOfWeek.value,
                            title = dayOfWeek.russianName()
                        )
                    },
                    onEdit = { planned ->
                        editorTarget = PlanEditorTarget(
                            scope = PlanScope.WEEKLY,
                            dayOfWeek = dayOfWeek.value,
                            title = dayOfWeek.russianName(),
                            existing = planned
                        )
                    },
                    onDelete = { exerciseId ->
                        viewModel.deleteRule(PlanScope.WEEKLY, dayOfWeek.value, exerciseId)
                    }
                )
            }
        }
    }

    editorTarget?.let { target ->
        PlanExerciseDialog(
            target = target,
            exercises = if (target.existing == null) {
                state.exercises.filter { !it.isArchived }
            } else {
                state.exercises
            },
            onDismiss = { editorTarget = null },
            onConfirm = { exerciseId, reps ->
                viewModel.upsertRule(target.scope, target.dayOfWeek, exerciseId, reps)
                editorTarget = null
            }
        )
    }
}
