package com.example.fitlog.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fitlog.ui.common.SnowCapped

@Composable
fun UpdateAvailableDialog(viewModel: UpdateViewModel) {
    val state by viewModel.uiState.collectAsState()
    val update = state.update
    if (!state.showDialog || update == null) return

    AlertDialog(
        onDismissRequest = viewModel::dismissDialog,
        title = { Text("Доступна новая версия ${update.version}") },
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
            Row {
                TextButton(onClick = viewModel::skipVersion) { Text("Пропустить версию") }
                TextButton(onClick = viewModel::dismissDialog) { Text("Позже") }
            }
        }
    )
}

@Composable
fun UpdateSettingsCard(viewModel: UpdateViewModel, winterMode: Boolean = false) {
    val state by viewModel.uiState.collectAsState()

    SnowCapped(enabled = winterMode, modifier = Modifier.fillMaxWidth()) {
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
            OutlinedButton(
                onClick = viewModel::checkForUpdates,
                enabled = !state.isChecking,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                }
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
}
