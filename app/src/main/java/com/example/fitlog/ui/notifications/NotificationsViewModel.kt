package com.example.fitlog.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlog.data.local.entity.NotificationPhraseEntity
import com.example.fitlog.data.repository.NotificationRepository
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.domain.model.AppSettings
import com.example.fitlog.domain.reminder.ReminderContent
import com.example.fitlog.domain.usage.TikTokUsageProvider
import com.example.fitlog.remind.ReminderContentFactory
import com.example.fitlog.remind.ReminderNotifier
import com.example.fitlog.remind.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotificationsUiState(
    val phrases: List<NotificationPhraseEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val isLoading: Boolean = true
)

class NotificationsViewModel(
    private val notificationRepository: NotificationRepository,
    private val settingsRepository: SettingsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val reminderNotifier: ReminderNotifier,
    private val reminderContentFactory: ReminderContentFactory,
    private val usageProvider: TikTokUsageProvider
) : ViewModel() {

    val uiState: StateFlow<NotificationsUiState> = combine(
        notificationRepository.phrases,
        settingsRepository.settings
    ) { phrases, settings ->
        NotificationsUiState(phrases = phrases, settings = settings, isLoading = false)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NotificationsUiState()
    )

    fun setEnabled(enabled: Boolean) {
        settingsRepository.setNotificationsEnabled(enabled)
        if (enabled) reminderScheduler.schedule() else reminderScheduler.cancel()
    }

    fun setTime(hour: Int, minute: Int) {
        settingsRepository.setReminderTime(hour, minute)
        rescheduleIfEnabled()
    }

    fun setRemindOnRestDays(enabled: Boolean) {
        settingsRepository.setRemindOnRestDays(enabled)
        rescheduleIfEnabled()
    }

    fun setPhraseEnabled(phrase: NotificationPhraseEntity, enabled: Boolean) {
        viewModelScope.launch {
            notificationRepository.setEnabled(phrase, enabled)
        }
    }

    fun addPhrase(text: String) {
        viewModelScope.launch {
            notificationRepository.add(text)
        }
    }

    fun updatePhrase(phrase: NotificationPhraseEntity, text: String) {
        viewModelScope.launch {
            notificationRepository.update(phrase, text)
        }
    }

    fun deletePhrase(phrase: NotificationPhraseEntity) {
        viewModelScope.launch {
            notificationRepository.delete(phrase)
        }
    }

    fun sendTest() {
        viewModelScope.launch {
            val content = reminderContentFactory.create(
                usageProvider = usageProvider,
                force = true
            ) ?: ReminderContent(phrase = "Пора тренироваться!")
            reminderNotifier.notifyTest(content)
        }
    }

    private fun rescheduleIfEnabled() {
        if (settingsRepository.settings.value.notificationsEnabled) {
            reminderScheduler.schedule()
        }
    }
}
