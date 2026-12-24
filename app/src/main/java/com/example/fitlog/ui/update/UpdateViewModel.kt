package com.example.fitlog.ui.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlog.BuildConfig
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.data.update.AppUpdateManager
import com.example.fitlog.data.update.UpdateAvailable
import com.example.fitlog.data.update.UpdateCheckResult
import com.example.fitlog.update.CheckForUpdatesUseCase
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UpdateUiState(
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val isChecking: Boolean = false,
    val downloading: Boolean = false,
    val progress: Int? = null,
    val update: UpdateAvailable? = null,
    val showDialog: Boolean = false,
    val downloaded: Boolean = false,
    val message: String? = null
)

internal fun shouldShowUpdateDialog(
    version: String,
    automatic: Boolean,
    forceShow: Boolean,
    dismissedVersion: String?,
    skippedVersion: String
): Boolean = !automatic ||
    forceShow ||
    (version != dismissedVersion && version != skippedVersion)

class UpdateViewModel(
    private val updateManager: AppUpdateManager,
    private val checkForUpdates: CheckForUpdatesUseCase,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(UpdateUiState())
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private var downloadedFile: File? = null
    private var dismissedVersion: String? = null
    private var forceShow = false

    /** Проверка при каждом холодном запуске (без суточного кэша). */
    fun checkOnLaunch() {
        viewModelScope.launch { check(showResultMessage = false, automatic = true) }
    }

    /** Ручная проверка из настроек. */
    fun checkForUpdates() {
        _uiState.update { it.copy(update = null, downloaded = false, progress = null) }
        downloadedFile = null
        viewModelScope.launch { check(showResultMessage = true, automatic = false) }
    }

    /** Открывает диалог по нажатию на push-уведомление. */
    fun openUpdateFromNotification() {
        forceShow = true
        if (_uiState.value.update != null) {
            _uiState.update { it.copy(showDialog = true) }
            forceShow = false
        } else if (!_uiState.value.isChecking) {
            viewModelScope.launch { check(showResultMessage = false, automatic = false) }
        }
    }

    private suspend fun check(showResultMessage: Boolean, automatic: Boolean) {
        _uiState.update { it.copy(isChecking = true, message = null) }

        when (val result = checkForUpdates(notify = true)) {
            is UpdateCheckResult.Available -> {
                val version = result.update.version
                val skipped = settingsRepository.settings.value.skippedUpdateVersion
                _uiState.update {
                    it.copy(
                        isChecking = false,
                        update = result.update,
                        showDialog = shouldShowUpdateDialog(
                            version = version,
                            automatic = automatic,
                            forceShow = forceShow,
                            dismissedVersion = dismissedVersion,
                            skippedVersion = skipped
                        ),
                        message = "Доступна версия $version"
                    )
                }
            }

            UpdateCheckResult.UpToDate -> _uiState.update {
                it.copy(
                    isChecking = false,
                    message = if (showResultMessage) "Установлена последняя версия" else null
                )
            }

            is UpdateCheckResult.Error -> _uiState.update {
                it.copy(
                    isChecking = false,
                    message = if (showResultMessage) result.message else null
                )
            }
        }

        forceShow = false
    }

    /** «Позже»: в рамках сессии больше не показываем, при следующем запуске покажем снова. */
    fun dismissDialog() {
        dismissedVersion = _uiState.value.update?.version
        _uiState.update { it.copy(showDialog = false) }
    }

    /** «Пропустить»: сохраняется в настройках до следующей версии. */
    fun skipVersion() {
        _uiState.value.update?.version?.let { version ->
            settingsRepository.setSkippedUpdateVersion(version)
            dismissedVersion = version
        }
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
}
