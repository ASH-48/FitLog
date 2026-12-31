package com.example.fitlog.di

import android.content.Context
import com.example.fitlog.data.backup.BackupRepository
import com.example.fitlog.data.local.AppDatabase
import com.example.fitlog.data.repository.NotificationRepository
import com.example.fitlog.data.repository.PlanRepository
import com.example.fitlog.data.repository.WorkoutRepository
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.data.settings.StopwatchStore
import com.example.fitlog.data.update.AppUpdateManager
import com.example.fitlog.data.usage.ScreenTimeTracker
import com.example.fitlog.domain.usecase.CalculateDebtUseCase
import com.example.fitlog.domain.usecase.CalculateTikTokPenaltyUseCase
import com.example.fitlog.domain.usecase.ImportTextUseCase
import com.example.fitlog.remind.ReminderContentFactory
import com.example.fitlog.remind.ReminderNotifier
import com.example.fitlog.remind.ReminderScheduler
import com.example.fitlog.update.CheckForUpdatesUseCase
import com.example.fitlog.update.UpdateCheckWorker
import com.example.fitlog.update.UpdateNotifier
import java.time.Duration
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Простой ручной DI-контейнер приложения. */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext
    private val database: AppDatabase = AppDatabase.getInstance(appContext)
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val settingsRepository = SettingsRepository(appContext)
    val stopwatchStore = StopwatchStore(appContext)
    val appUpdateManager = AppUpdateManager(appContext)
    val updateNotifier = UpdateNotifier(appContext)
    val checkForUpdatesUseCase = CheckForUpdatesUseCase(
        updateManager = appUpdateManager,
        settingsRepository = settingsRepository,
        notifier = updateNotifier
    )
    val workoutRepository = WorkoutRepository(database)
    val screenTimeTracker = ScreenTimeTracker(appContext)
    val calculateDebtUseCase = CalculateDebtUseCase()
    val calculateTikTokPenaltyUseCase = CalculateTikTokPenaltyUseCase()
    val planRepository = PlanRepository(
        database = database,
        settingsRepository = settingsRepository,
        calculatePenalty = calculateTikTokPenaltyUseCase
    )
    val importTextUseCase = ImportTextUseCase(
        catalogProvider = { workoutRepository.catalog() }
    )
    val backupRepository = BackupRepository(database, settingsRepository)
    val notificationRepository = NotificationRepository(database.notificationPhraseDao())
    val reminderNotifier = ReminderNotifier(appContext)
    val reminderScheduler = ReminderScheduler(appContext, settingsRepository)
    val reminderContentFactory = ReminderContentFactory(
        workoutRepository = workoutRepository,
        planRepository = planRepository,
        settingsRepository = settingsRepository,
        calculateDebt = calculateDebtUseCase,
        calculatePenalty = calculateTikTokPenaltyUseCase,
        notificationRepository = notificationRepository
    )

    /** Счётчик запросов «открыть Сегодня» из уведомления. */
    val openTodayRequests = MutableStateFlow(0)

    fun requestOpenToday() {
        openTodayRequests.update { it + 1 }
    }

    /** Счётчик запросов «открыть диалог обновления» из push-уведомления. */
    val openUpdateRequests = MutableStateFlow(0)

    fun requestOpenUpdate() {
        openUpdateRequests.update { it + 1 }
    }

    /** Досоздаёт пропущенные плановые дни (в т.ч. после смены даты). */
    fun fillMissedPlansNow() {
        applicationScope.launch {
            planRepository.fillMissedPlans(screenTimeTracker)
        }
    }

    init {
        applicationScope.launch {
            // Досоздаём пропущенные плановые дни при запуске приложения.
            planRepository.fillMissedPlans(screenTimeTracker)
            reminderNotifier.ensureChannel()
            if (settingsRepository.settings.value.notificationsEnabled) {
                reminderScheduler.schedule()
            }
        }
        applicationScope.launch {
            // Процесс может жить через полночь: закрываем вчерашний день сами.
            while (isActive) {
                val now = ZonedDateTime.now()
                val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
                val waitMillis = Duration.between(now, nextMidnight).toMillis() + 1_000L
                delay(waitMillis.coerceAtLeast(1_000L))
                planRepository.fillMissedPlans(screenTimeTracker)
            }
        }
        updateNotifier.ensureChannel()
        UpdateCheckWorker.schedule(appContext)
    }
}
