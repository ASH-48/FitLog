package com.example.fitlog.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun UpdateAvailableDialog(viewModel: UpdateViewModel) {
    val state by viewModel.uiState.collectAsState()
    val update = state.update
    if (!state.showDialog || update == null) return

    AlertDialog(
        onDismissRequest = viewModel::dismissDialog,
        title = { Text("Доступна версия ${update.version}") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = update.changelog.ifBlank { "Описание изменений не указано." },
                    style = MaterialTheme.typography.bodyMedium
                )
                if (state.downloading || state.downloaded) {
                    val progress = state.progress ?: 0
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "$progress%",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                state.message?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = viewModel::downloadAndInstall,
                enabled = !state.downloading
            ) {
                Text(
                    when {
                        state.downloading -> "Скачивание…"
                        state.downloaded -> "Установить"
                        else -> "Обновить сейчас"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismissDialog) { Text("Позже") }
        }
    )
}

@Composable
fun UpdateSettingsCard(viewModel: UpdateViewModel) {
    val state by viewModel.uiState.collectAsState()
    var repoText by remember(state.repo) { mutableStateOf(state.repo) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Обновление приложения", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Текущая версия: v${state.currentVersion}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
            OutlinedTextField(
                value = repoText,
                onValueChange = { repoText = it },
                label = { Text("GitHub-репозиторий (owner/repo)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = { viewModel.checkForUpdates(repoText) },
                enabled = !state.isChecking,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.isChecking) "Проверяю…" else "Проверить обновления")
            }
            state.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
