package com.example.fitlog.ui.plans

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.domain.model.AppSettings
import com.example.fitlog.domain.model.DebtMode
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.PlanScope
import com.example.fitlog.domain.model.ScheduleMode
import com.example.fitlog.domain.model.CelebrationMode
import com.example.fitlog.domain.model.ThemeChoice
import com.example.fitlog.ui.common.DropdownField
import com.example.fitlog.ui.common.SnowCapped
import com.example.fitlog.ui.common.formatDuration
import com.example.fitlog.ui.common.parseProfileAge
import com.example.fitlog.ui.common.profileAgeLabel
import com.example.fitlog.ui.common.readTextFromUri
import com.example.fitlog.ui.common.sanitizeAgeInput
import com.example.fitlog.ui.common.writeTextToUri
import com.example.fitlog.ui.update.UpdateSettingsCard
import com.example.fitlog.ui.update.UpdateViewModel
import java.time.LocalDate
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansScreen(
    viewModel: PlansViewModel,
    updateViewModel: UpdateViewModel,
    resetRequests: kotlinx.coroutines.channels.ReceiveChannel<Unit>? = null,
    onOpenImport: () -> Unit,
    onOpenWeeklySchedule: () -> Unit,
    onOpenExercises: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var showClearConfirmation by remember { mutableStateOf(false) }
    var dailyEditor by remember { mutableStateOf<PlanEditorTarget?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(resetRequests) {
        resetRequests?.let { channel ->
            channel.receiveAsFlow().collect {
                runCatching { listState.animateScrollToItem(0) }
            }
        }
    }

    val createTextLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = viewModel.buildTextExport()
                val saved = context.writeTextToUri(uri, text)
                snackbarHostState.showSnackbar(
                    if (saved) "Текст сохранён" else "Не удалось сохранить файл"
                )
            }
        }
    }

    val createJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.buildJsonExport()
                val saved = context.writeTextToUri(uri, json)
                snackbarHostState.showSnackbar(
                    if (saved) "Резервная копия сохранена" else "Не удалось сохранить файл"
                )
            }
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = context.readTextFromUri(uri)
                if (text == null) {
                    snackbarHostState.showSnackbar("Не удалось прочитать файл")
                } else {
                    pendingRestoreJson = text
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Настройки") },
                actions = {
                    IconButton(onClick = onOpenAbout) {
                        Text("?", style = MaterialTheme.typography.titleLarge)
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ProfileCard(
                    settings = state.settings,
                    onSave = viewModel::updateProfile
                )
            }
            item { SectionHeader("Тема оформления") }
            item {
                ThemePicker(current = state.settings.theme, onSelect = viewModel::setTheme)
            }
            item {
                DropdownField(
                    label = "Эффекты выполнения",
                    selected = state.settings.celebrationMode,
                    options = listOf(
                        CelebrationMode.NONE to "Нет",
                        CelebrationMode.SUBTLE to "Поменьше",
                        CelebrationMode.RICH to "Побольше",
                        CelebrationMode.FIREWORKS to "Конфетти и салюты"
                    ),
                    onSelect = viewModel::setCelebrationMode
                )
            }
            item {
                Text(
                    text = when (state.settings.celebrationMode) {
                        CelebrationMode.NONE ->
                            "Праздничные эффекты при выполнении плана отключены"
                        CelebrationMode.SUBTLE ->
                            "Лёгкое конфетти при выполнении упражнения и всего плана"
                        CelebrationMode.RICH ->
                            "Яркое конфетти при выполнении упражнения, " +
                                "большой залп за закрытие всего плана на день"
                        CelebrationMode.FIREWORKS ->
                            "Конфетти за упражнение и многозалповый салют " +
                                "за закрытие всего плана на день"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            item {
                SnowCapped(enabled = state.settings.winterMode, modifier = Modifier.fillMaxWidth()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Зимний режим ❄️",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Падающий снег и сугробы на карточках",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                        Switch(
                            checked = state.settings.winterMode,
                            onCheckedChange = viewModel::setWinterMode
                        )
                    }
                }
                }
            }

            item { SectionHeader("Учёт долгов") }
            item {
                DropdownField(
                    label = "Режим учёта",
                    selected = state.settings.debtMode,
                    options = listOf(
                        DebtMode.ALL_TIME to "За всё время (накопительный)",
                        DebtMode.WEEKLY to "Понедельный (сброс в понедельник)"
                    ),
                    onSelect = viewModel::setDebtMode
                )
            }
            item {
                Text(
                    text = when (state.settings.debtMode) {
                        DebtMode.ALL_TIME ->
                            "Долги не сгорают в конце недели и накапливаются за всё время, " +
                                "пока не будут закрыты перевыполнением плана"
                        DebtMode.WEEKLY ->
                            "В понедельном режиме долги сгорают в понедельник, " +
                                "а статусы дней считаются внутри каждой недели"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            item { SectionHeader("Расписание планов") }
            item {
                DropdownField(
                    label = "Расписание",
                    selected = state.settings.scheduleMode,
                    options = listOf(
                        ScheduleMode.NONE to "Без автоплана",
                        ScheduleMode.DAILY to "Единый план на все дни",
                        ScheduleMode.WEEKLY to "По дням недели (Пн–Вс)"
                    ),
                    onSelect = viewModel::setScheduleMode
                )
            }

            if (state.settings.scheduleMode == ScheduleMode.WEEKLY) {
                val restDays = state.schedule.weekly.values.count { it.isRestDay }
                item {
                    SnowCapped(enabled = state.settings.winterMode, modifier = Modifier.fillMaxWidth()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenWeeklySchedule)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Настроить расписание недели",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Активных дней: ${7 - restDays}, выходных: $restDays",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                            Text(">")
                        }
                    }
                    }
                }
            }

            if (state.settings.scheduleMode == ScheduleMode.DAILY) {
                item {
                    DayPlanCard(
                        title = "Каждый день",
                        exercises = state.exercises,
                        plan = state.schedule.daily,
                        showRestDay = false,
                        isRestDay = false,
                        winterMode = state.settings.winterMode,
                        onClearPlan = { viewModel.clearDailyPlan() },
                        onRestDayChange = {},
                        onAdd = {
                            dailyEditor = PlanEditorTarget(
                                scope = PlanScope.DAILY,
                                dayOfWeek = 0,
                                title = "Каждый день"
                            )
                        },
                        onEdit = { planned ->
                            dailyEditor = PlanEditorTarget(
                                scope = PlanScope.DAILY,
                                dayOfWeek = 0,
                                title = "Каждый день",
                                existing = planned
                            )
                        },
                        onDelete = { exerciseId ->
                            viewModel.deleteRule(PlanScope.DAILY, 0, exerciseId)
                        }
                    )
                }
            }

            item {
                SnowCapped(enabled = state.settings.winterMode, modifier = Modifier.fillMaxWidth()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenExercises)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Управление упражнениями (${state.exercises.size})",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        Text(">")
                    }
                }
                }
            }

            item {
                SnowCapped(enabled = state.settings.winterMode, modifier = Modifier.fillMaxWidth()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenNotifications)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Уведомления и мотивация",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        Text(">")
                    }
                }
                }
            }

            item { SectionHeader("Штраф за TikTok") }
            item {
                TikTokSettingsCard(
                    settings = state.settings,
                    exercises = state.exercises.filter { !it.isArchived },
                    hasUsageAccess = state.hasUsageAccess,
                    yesterdayMinutes = state.yesterdayTiktokMinutes,
                    yesterdayPackages = state.yesterdayTiktokPackages,
                    yesterdaySessions = state.yesterdayTiktokSessions,
                    yesterdayPenalty = state.yesterdayPenalty,
                    onEnabledChange = viewModel::setTikTokEnabled,
                    onTargetChange = viewModel::setTikTokTarget,
                    onRepsPerHourChange = viewModel::setTikTokRepsPerHour,
                    onOpenSettings = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }
                    },
                    onRefresh = viewModel::refreshTikTok
                )
            }

            item { SectionHeader("Резервное копирование") }
            item {
                BackupCard(
                    winterMode = state.settings.winterMode,
                    onCopyText = {
                        scope.launch {
                            val text = viewModel.buildTextExport()
                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(ClipData.newPlainText("FitLog", text))
                            snackbarHostState.showSnackbar("Текст скопирован в буфер обмена")
                        }
                    },
                    onImportText = onOpenImport,
                    onSaveText = {
                        createTextLauncher.launch("fitlog-${LocalDate.now()}.txt")
                    },
                    onSaveJson = {
                        createJsonLauncher.launch("fitlog-backup-${LocalDate.now()}.json")
                    },
                    onRestoreJson = {
                        openJsonLauncher.launch(
                            arrayOf("application/json", "text/plain", "application/octet-stream")
                        )
                    }
                )
            }

            item {
                UpdateSettingsCard(updateViewModel, state.settings.winterMode)
            }

            item {
                Button(
                    onClick = { showClearConfirmation = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                ) {
                    Text("Очистить базу")
                }
            }
        }
    }

    dailyEditor?.let { target ->
        PlanExerciseDialog(
            target = target,
            exercises = if (target.existing == null) {
                state.exercises.filter { !it.isArchived }
            } else {
                state.exercises
            },
            onDismiss = { dailyEditor = null },
            onConfirm = { exerciseId, reps ->
                viewModel.upsertRule(target.scope, target.dayOfWeek, exerciseId, reps)
                dailyEditor = null
            }
        )
    }

    pendingRestoreJson?.let { jsonText ->
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            title = { Text("Восстановить из JSON?") },
            text = {
                Text(
                    "Текущие дни, записи, упражнения, алиасы и расписание будут " +
                        "заменены данными из резервной копии."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestoreJson = null
                        scope.launch {
                            val message = viewModel.restoreFromJson(jsonText)
                            snackbarHostState.showSnackbar(message)
                        }
                    }
                ) { Text("Восстановить") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreJson = null }) { Text("Отмена") }
            }
        )
    }

    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text("Очистить базу?") },
            text = {
                Text(
                    "Будут удалены все дни и записи тренировок. " +
                        "Справочник упражнений и алиасов останется."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAll()
                        showClearConfirmation = false
                    }
                ) { Text("Очистить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmation = false }) { Text("Отмена") }
            }
        )
    }
}

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun ProfileCard(
    settings: AppSettings,
    onSave: (String, Int?) -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { editing = true }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = settings.userName.trim().take(1).uppercase().ifBlank { "?" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Профиль",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline
                )
                Text(
                    text = settings.userName.ifBlank { "Без имени" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = profileAgeLabel(settings.userAge),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "✎",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (editing) {
        ProfileEditDialog(
            initialName = settings.userName,
            initialAge = settings.userAge,
            onDismiss = { editing = false },
            onConfirm = { name, age ->
                onSave(name, age)
                editing = false
            }
        )
    }
}

@Composable
private fun ProfileEditDialog(
    initialName: String,
    initialAge: Int?,
    onDismiss: () -> Unit,
    onConfirm: (String, Int?) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var ageText by remember { mutableStateOf(initialAge?.toString().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Профиль") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Имя") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words
                    )
                )
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { ageText = sanitizeAgeInput(it) },
                    label = { Text("Возраст (необязательно)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim(), parseProfileAge(ageText)) },
                enabled = name.isNotBlank()
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun BackupCard(
    winterMode: Boolean,
    onCopyText: () -> Unit,
    onImportText: () -> Unit,
    onSaveText: () -> Unit,
    onSaveJson: () -> Unit,
    onRestoreJson: () -> Unit
) {
    SnowCapped(enabled = winterMode, modifier = Modifier.fillMaxWidth()) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Текстовый отчёт", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Формат блокнота: даты, упражнения с единицами и заметки",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
            OutlinedButton(onClick = onCopyText, modifier = Modifier.fillMaxWidth()) {
                Text("Скопировать текст")
            }
            OutlinedButton(onClick = onSaveText, modifier = Modifier.fillMaxWidth()) {
                Text("Сохранить .txt")
            }
            OutlinedButton(onClick = onImportText, modifier = Modifier.fillMaxWidth()) {
                Text("Импорт из блокнота")
            }

            HorizontalDivider()

            Text("Полная резервная копия", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "JSON: упражнения с порядком и единицами, алиасы, дни, записи " +
                    "и расписание планов",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
            OutlinedButton(onClick = onSaveJson, modifier = Modifier.fillMaxWidth()) {
                Text("Сохранить .json")
            }
            OutlinedButton(onClick = onRestoreJson, modifier = Modifier.fillMaxWidth()) {
                Text("Восстановить из JSON")
            }
        }
    }
    }
}

@Composable
private fun TikTokSettingsCard(
    settings: AppSettings,
    exercises: List<Exercise>,
    hasUsageAccess: Boolean,
    yesterdayMinutes: Long,
    yesterdayPackages: Set<String>,
    yesterdaySessions: Int,
    yesterdayPenalty: Int,
    onEnabledChange: (Boolean) -> Unit,
    onTargetChange: (Long) -> Unit,
    onRepsPerHourChange: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit
) {
    SnowCapped(enabled = settings.winterMode, modifier = Modifier.fillMaxWidth()) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Штраф за TikTok",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = settings.tiktokPenaltyEnabled,
                    onCheckedChange = onEnabledChange
                )
            }

            if (settings.tiktokPenaltyEnabled) {
                Text("Упражнение для штрафа", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    exercises.forEach { exercise ->
                        FilterChip(
                            selected = settings.tiktokTargetExerciseId == exercise.id,
                            onClick = { onTargetChange(exercise.id) },
                            label = { Text(exercise.name) }
                        )
                    }
                }

                var repsText by remember {
                    mutableStateOf(settings.tiktokRepsPerHour.toString())
                }
                OutlinedTextField(
                    value = repsText,
                    onValueChange = { value ->
                        repsText = value.filter(Char::isDigit)
                        repsText.toIntOrNull()?.let(onRepsPerHourChange)
                    },
                    label = { Text("Повторений за 1 час") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (hasUsageAccess) {
                            "Доступ к статистике есть"
                        } else {
                            "Нет доступа к статистике"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onOpenSettings) {
                        Text(if (hasUsageAccess) "Настройки" else "Разрешить")
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Вчера в TikTok: ${formatDuration(yesterdayMinutes)}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRefresh) { Text("Проверить") }
                }

                if (hasUsageAccess) {
                    Text(
                        text = "Пакеты: ${yesterdayPackages.joinToString().ifEmpty { "не найдены" }} · " +
                            "сессий: $yesterdaySessions",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                Text(
                    text = "Штраф: +$yesterdayPenalty повторений",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
    }
}

private data class ThemeOption(
    val choice: ThemeChoice,
    val label: String,
    val swatch: Color
)

private val themeOptions = listOf(
    ThemeOption(ThemeChoice.SYSTEM, "Система", Color(0xFF6750A4)),
    ThemeOption(ThemeChoice.DARK_PURPLE, "Аметист", Color(0xFFBB86FC)),
    ThemeOption(ThemeChoice.GRAPHITE, "Графит", Color(0xFF90A4AE)),
    ThemeOption(ThemeChoice.BLUE, "Синяя", Color(0xFF0D47A1)),
    ThemeOption(ThemeChoice.EMERALD, "Изумрудная", Color(0xFF2E7D32)),
    ThemeOption(ThemeChoice.ORANGE, "Оранжевая", Color(0xFFE65100))
)

@Composable
private fun ThemePicker(current: ThemeChoice, onSelect: (ThemeChoice) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        themeOptions.chunked(3).forEach { rowOptions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowOptions.forEach { option ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelect(option.choice) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(option.swatch)
                                .border(
                                    width = if (current == option.choice) 3.dp else 1.dp,
                                    color = if (current == option.choice) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (current == option.choice) {
                                Text("✓", color = Color.White)
                            }
                        }
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
                repeat(3 - rowOptions.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
