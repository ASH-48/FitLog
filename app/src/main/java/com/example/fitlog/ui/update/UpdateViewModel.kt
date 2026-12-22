package com.example.fitlog.ui.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlog.BuildConfig
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.data.update.AppUpdateManager
import com.example.fitlog.data.update.UpdateAvailable
import com.example.fitlog.data.update.UpdateCheckResult
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UpdateUiState(
    val repo: String = "",
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val isChecking: Boolean = false,
    val downloading: Boolean = false,
    val progress: Int? = null,
    val update: UpdateAvailable? = null,
    val showDialog: Boolean = false,
    val downloaded: Boolean = false,
    val message: String? = null
)

class UpdateViewModel(
    private val updateManager: AppUpdateManager,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        UpdateUiState(repo = settingsRepository.settings.value.githubRepo)
    )
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private var downloadedFile: File? = null

    /** Тихая проверка не чаще раза в сутки. */
    fun checkSilentlyIfDue() {
        val settings = settingsRepository.settings.value
        val now = System.currentTimeMillis()
        if (now - settings.lastUpdateCheckMillis < DAY_MILLIS) return
        if (settings.githubRepo.substringBefore('/') == AppUpdateManager.DEFAULT_OWNER) return

        settingsRepository.setLastUpdateCheck(now)
        viewModelScope.launch { check(showResultMessage = false) }
    }

    /** Ручная проверка из настроек; [repo] сохраняется перед запросом. */
    fun checkForUpdates(repo: String) {
        settingsRepository.setGithubRepo(repo)
        settingsRepository.setLastUpdateCheck(System.currentTimeMillis())

        _uiState.update {
            it.copy(
                repo = repo.trim(),
                update = null,
                downloaded = false,
                progress = null
            )
        }
        downloadedFile = null

        viewModelScope.launch { check(showResultMessage = true) }
    }

    private suspend fun check(showResultMessage: Boolean) {
        _uiState.update { it.copy(isChecking = true, message = null) }

        when (val result = updateManager.checkForUpdate()) {
            is UpdateCheckResult.Available -> _uiState.update {
                it.copy(
                    isChecking = false,
                    update = result.update,
                    showDialog = true,
                    message = null
                )
            }

            UpdateCheckResult.UpToDate -> _uiState.update {
                it.copy(
                    isChecking = false,
                    message = if (showResultMessage) "Обновлений нет" else null
                )
            }

            is UpdateCheckResult.Error -> _uiState.update {
                it.copy(
                    isChecking = false,
                    message = if (showResultMessage) result.message else null
                )
            }
        }
    }

    fun dismissDialog() {
        _uiState.update { it.copy(showDialog = false) }
    }

    fun downloadAndInstall() {
        val update = _uiState.value.update ?: return

        if (_uiState.value.downloaded) {
            installOrRequestPermission()
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(downloading = true, progress = 0, message = null) }

            runCatching {
                updateManager.downloadUpdate(update.downloadUrl) { progress ->
                    _uiState.update { it.copy(progress = progress) }
                }
            }.onSuccess { file ->
                downloadedFile = file
                _uiState.update {
                    it.copy(downloading = false, downloaded = true, progress = 100)
                }
                installOrRequestPermission()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        downloading = false,
                        message = "Ошибка загрузки: ${error.message ?: "нет сети"}"
                    )
                }
            }
        }
    }

    private fun installOrRequestPermission() {
        val file = downloadedFile
        if (file == null) {
            _uiState.update { it.copy(message = "APK ещё не скачан") }
            return
        }

        if (updateManager.canInstallPackages()) {
            runCatching { updateManager.installApk(file) }
                .onSuccess { _uiState.update { it.copy(showDialog = false) } }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(message = "Не удалось открыть установщик: ${error.message}")
                    }
                }
        } else {
            updateManager.openInstallPermissionSettings()
            _uiState.update {
                it.copy(
                    message = "Разрешите установку приложений из этого источника, " +
                        "затем нажмите «Установить» снова"
                )
            }
        }
    }

    companion object {
        private const val DAY_MILLIS = 24 * 60 * 60 * 1000L
    }
}
