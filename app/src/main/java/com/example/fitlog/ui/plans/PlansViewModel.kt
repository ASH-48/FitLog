package com.example.fitlog.ui.plans

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlog.data.repository.PlanRepository
import com.example.fitlog.data.repository.WorkoutRepository
import com.example.fitlog.data.backup.BackupRepository
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.domain.model.AppSettings
import com.example.fitlog.domain.model.CelebrationMode
import com.example.fitlog.domain.model.DebtMode
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.PlanSchedule
import com.example.fitlog.domain.model.ScheduleMode
import com.example.fitlog.domain.model.ThemeChoice
import com.example.fitlog.domain.model.TimeFormat
import com.example.fitlog.domain.usage.TikTokUsage
import com.example.fitlog.domain.usage.TikTokUsageProvider
import com.example.fitlog.domain.usecase.CalculateTikTokPenaltyUseCase
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlansUiState(
    val settings: AppSettings = AppSettings(),
    val schedule: PlanSchedule = PlanSchedule(),
    val exercises: List<Exercise> = emptyList(),
    val aliasesByExercise: Map<Long, List<String>> = emptyMap(),
    val exerciseEntryCounts: Map<Long, Int> = emptyMap(),
    val hasUsageAccess: Boolean = false,
    val yesterdayTiktokMinutes: Long = 0,
    val yesterdayTiktokPackages: Set<String> = emptySet(),
    val yesterdayTiktokSessions: Int = 0,
    val yesterdayPenalty: Int = 0,
    val isLoading: Boolean = true
)

private data class TikTokInfo(
    val hasAccess: Boolean = false,
    val minutes: Long = 0,
    val packages: Set<String> = emptySet(),
    val sessionCount: Int = 0
)

class PlansViewModel(
    private val settingsRepository: SettingsRepository,
    private val planRepository: PlanRepository,
    private val workoutRepository: WorkoutRepository,
    private val backupRepository: BackupRepository,
    private val usageProvider: TikTokUsageProvider,
    private val calculatePenalty: CalculateTikTokPenaltyUseCase
) : ViewModel() {

    private val tiktokInfo = MutableStateFlow(TikTokInfo())

    private val exercisesWithCounts = combine(
        workoutRepository.exercises,
        workoutRepository.entryCountsByExercise
    ) { exercises, counts -> exercises to counts }

    val uiState: StateFlow<PlansUiState> = combine(
        settingsRepository.settings,
        planRepository.schedule,
        exercisesWithCounts,
        workoutRepository.aliasesByExercise,
        tiktokInfo
    ) { settings, schedule, exercisesData, aliases, tiktok ->
        val (exercises, entryCounts) = exercisesData
        PlansUiState(
            settings = settings,
            schedule = schedule,
            exercises = exercises,
            aliasesByExercise = aliases,
            exerciseEntryCounts = entryCounts,
            hasUsageAccess = tiktok.hasAccess,
            yesterdayTiktokMinutes = tiktok.minutes,
            yesterdayTiktokPackages = tiktok.packages,
            yesterdayTiktokSessions = tiktok.sessionCount,
            yesterdayPenalty = calculatePenalty(tiktok.minutes, settings.tiktokRepsPerHour),
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlansUiState()
    )

    init {
        refreshTikTok()
    }

    fun refreshTikTok() {
        viewModelScope.launch {
            val hasAccess = usageProvider.hasAccess()
            val usage = if (hasAccess) {
                usageProvider.usageOn(LocalDate.now().minusDays(1))
            } else {
                TikTokUsage(minutes = 0)
            }
            tiktokInfo.value = TikTokInfo(
                hasAccess = hasAccess,
                minutes = usage.minutes,
                packages = usage.packages,
                sessionCount = usage.sessionCount
            )
        }
    }

    fun setDebtMode(mode: DebtMode) {
        settingsRepository.setDebtMode(mode)
    }

    fun setScheduleMode(mode: ScheduleMode) {
        settingsRepository.setScheduleMode(mode)
        fillMissedPlans()
    }

    fun setRestDay(dayOfWeek: DayOfWeek, isRestDay: Boolean) {
        viewModelScope.launch {
            planRepository.setRestDay(dayOfWeek, isRestDay)
            planRepository.fillMissedPlans(usageProvider)
        }
    }

    fun upsertRule(scope: String, dayOfWeek: Int, exerciseId: Long, reps: Long) {
        viewModelScope.launch {
            planRepository.upsertRule(scope, dayOfWeek, exerciseId, reps)
            planRepository.fillMissedPlans(usageProvider)
        }
    }

    fun deleteRule(scope: String, dayOfWeek: Int, exerciseId: Long) {
        viewModelScope.launch {
            planRepository.deleteRule(scope, dayOfWeek, exerciseId)
            planRepository.fillMissedPlans(usageProvider)
        }
    }

    fun clearDailyPlan() {
        viewModelScope.launch {
            planRepository.clearDailyPlan()
            planRepository.fillMissedPlans(usageProvider)
        }
    }

    fun clearWeeklyDay(dayOfWeek: Int) {
        viewModelScope.launch {
            planRepository.clearWeeklyDay(dayOfWeek)
            planRepository.fillMissedPlans(usageProvider)
        }
    }

    fun clearWeeklyPlan() {
        viewModelScope.launch {
            planRepository.clearWeeklyPlan()
            planRepository.fillMissedPlans(usageProvider)
        }
    }

    fun setTikTokEnabled(enabled: Boolean) {
        settingsRepository.setTikTokPenaltyEnabled(enabled)
        fillMissedPlans(recheckYesterday = true)
    }

    fun setTikTokTarget(exerciseId: Long) {
        settingsRepository.setTikTokTargetExercise(exerciseId)
        fillMissedPlans(recheckYesterday = true)
    }

    fun setTikTokRepsPerHour(reps: Int) {
        settingsRepository.setTikTokRepsPerHour(reps)
        fillMissedPlans(recheckYesterday = true)
    }

    fun setTheme(theme: ThemeChoice) {
        settingsRepository.setTheme(theme)
    }

    fun setCelebrationMode(mode: CelebrationMode) {
        settingsRepository.setCelebrationMode(mode)
    }

    fun setWinterMode(enabled: Boolean) {
        settingsRepository.setWinterMode(enabled)
    }

    fun updateProfile(name: String, age: Int?) {
        settingsRepository.setUserProfile(name, age)
    }

    // ------------------------------------------------------- экспорт/бэкап

    suspend fun buildTextExport(): String = withContext(Dispatchers.IO) {
        backupRepository.exportText()
    }

    suspend fun buildJsonExport(): String = withContext(Dispatchers.IO) {
        backupRepository.exportJson()
    }

    suspend fun restoreFromJson(jsonText: String): String = withContext(Dispatchers.IO) {
        runCatching { backupRepository.restoreFromJson(jsonText) }.fold(
            onSuccess = { stats ->
                "Восстановлено: упражнений ${stats.exercises}, дней ${stats.days}, записей ${stats.entries}"
            },
            onFailure = { error ->
                "Ошибка восстановления: ${error.message ?: error.javaClass.simpleName}"
            }
        )
    }

    fun saveExercise(
        id: Long?,
        name: String,
        aliases: String,
        unit: ExerciseUnit,
        timeFormat: TimeFormat
    ) {
        viewModelScope.launch {
            workoutRepository.saveExercise(id, name, aliases, unit, timeFormat)
        }
    }

    fun setExerciseArchived(id: Long, archived: Boolean) {
        viewModelScope.launch {
            workoutRepository.setExerciseArchived(id, archived)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            workoutRepository.clearAll()
        }
    }

    private fun fillMissedPlans(recheckYesterday: Boolean = false) {
        viewModelScope.launch {
            planRepository.fillMissedPlans(usageProvider, recheckYesterday)
        }
    }
}
