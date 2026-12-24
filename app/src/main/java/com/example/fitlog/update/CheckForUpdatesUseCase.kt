package com.example.fitlog.update

import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.data.update.AppUpdateManager
import com.example.fitlog.data.update.UpdateCheckResult

/**
 * Проверяет релиз и один раз отправляет push о новой версии.
 * Используется и при старте приложения, и фоновым Worker-ом.
 */
class CheckForUpdatesUseCase(
    private val updateManager: AppUpdateManager,
    private val settingsRepository: SettingsRepository,
    private val notifier: UpdateNotifier
) {

    suspend operator fun invoke(notify: Boolean = true): UpdateCheckResult {
        val result = updateManager.checkForUpdate()

        if (notify && result is UpdateCheckResult.Available) {
            val settings = settingsRepository.settings.value
            val version = result.update.version
            val alreadyHandled = version == settings.skippedUpdateVersion ||
                version == settings.lastNotifiedUpdateVersion

            if (!alreadyHandled &&
                notifier.notifyUpdate(version, result.update.changelog)
            ) {
                settingsRepository.setLastNotifiedUpdateVersion(version)
            }
        }

        return result
    }
}
