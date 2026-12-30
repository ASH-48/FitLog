package com.example.fitlog.data.backup

import androidx.room.withTransaction
import com.example.fitlog.data.local.AppDatabase
import com.example.fitlog.data.local.TimeMigration
import com.example.fitlog.data.local.entity.AliasEntity
import com.example.fitlog.data.local.entity.DayEntity
import com.example.fitlog.data.local.entity.EntryEntity
import com.example.fitlog.data.local.entity.ExerciseEntity
import com.example.fitlog.data.local.entity.PlanRuleEntity
import com.example.fitlog.data.local.entity.PlanWeekDayEntity
import com.example.fitlog.data.repository.toDomain
import com.example.fitlog.data.settings.SettingsRepository
import com.example.fitlog.domain.export.NoteTextExporter
import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.ScheduleMode
import com.example.fitlog.domain.model.TimeFormat
import java.time.Instant
import kotlinx.serialization.json.Json

data class RestoreStats(
    val exercises: Int,
    val days: Int,
    val entries: Int,
    val planRules: Int
)

class BackupRepository(
    private val database: AppDatabase,
    private val settingsRepository: SettingsRepository
) {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    /** Текстовый отчёт в формате блокнота (его понимает NoteParser). */
    suspend fun exportText(): String {
        val exerciseDao = database.exerciseDao()
        val exercises = exerciseDao.getExercises().map { it.toDomain() }
        val exerciseById = exercises.associateBy { it.id }
        val aliases = exerciseDao.getAliases().groupBy({ it.exerciseId }, { it.alias })
        val days = database.dayDao().getAll().map { it.toDomain() }
        val entries = database.entryDao().getAll().map { entry ->
            entry.toDomain(exerciseById[entry.exerciseId])
        }

        return NoteTextExporter.export(
            days = days,
            entries = entries,
            exercises = exercises,
            aliasesByExercise = aliases
        )
    }

    /** Полная резервная копия базы и расписания. */
    suspend fun exportJson(): String {
        val exerciseDao = database.exerciseDao()
        val planDao = database.planDao()

        val backup = BackupFile(
            createdAt = Instant.now().toString(),
            scheduleMode = settingsRepository.settings.value.scheduleMode.name,
            exercises = exerciseDao.getExercises().map {
                BackupExercise(
                    id = it.id,
                    name = it.name,
                    defaultFromEpochDay = it.defaultFromEpochDay,
                    defaultBefore = it.defaultBefore,
                    sortOrder = it.sortOrder,
                    unit = it.unit.name,
                    isArchived = it.isArchived,
                    timeFormat = it.timeFormat.name
                )
            },
            aliases = exerciseDao.getAliases().map { BackupAlias(it.alias, it.exerciseId) },
            days = database.dayDao().getAll().map {
                BackupDay(
                    epochDay = it.epochDay,
                    note = it.note,
                    status = it.status.name,
                    isManualStatus = it.isManualStatus,
                    ambiguousDate = it.ambiguousDate
                )
            },
            entries = database.entryDao().getAll().map {
                BackupEntry(
                    id = it.id,
                    dayEpochDay = it.dayEpochDay,
                    exerciseId = it.exerciseId,
                    rawLine = it.rawLine,
                    done = it.done,
                    planned = it.planned,
                    debtApplied = it.debtApplied,
                    note = it.note,
                    needsReview = it.needsReview
                )
            },
            planRules = planDao.getRules().map {
                BackupPlanRule(it.scope, it.dayOfWeek, it.exerciseId, it.reps)
            },
            planWeekDays = planDao.getWeekDays().map {
                BackupPlanWeekDay(it.dayOfWeek, it.isRestDay)
            }
        )

        return json.encodeToString(BackupFile.serializer(), backup)
    }

    /**
     * Полностью заменяет тренировочные данные содержимым резервной копии.
     * Настройки темы/TikTok не трогаются, режим расписания восстанавливается.
     * Старые копии с единицами SECONDS/MINUTES переводятся в TIME (мс).
     */
    suspend fun restoreFromJson(text: String): RestoreStats {
        val backup = json.decodeFromString(BackupFile.serializer(), text)
        require(backup.version == 1) {
            "Неподдерживаемая версия резервной копии: ${backup.version}"
        }

        val oldUnits = backup.exercises.associate { it.id to it.unit }
        fun multiplierFor(exerciseId: Long?): Long =
            exerciseId?.let { oldUnits[it] }?.let { TimeMigration.multiplierFor(it) } ?: 1L

        database.withTransaction {
            val exerciseDao = database.exerciseDao()
            val dayDao = database.dayDao()
            val entryDao = database.entryDao()
            val planDao = database.planDao()

            entryDao.deleteAll()
            dayDao.deleteAll()
            planDao.deleteAllRules()
            planDao.deleteAllWeekDays()
            exerciseDao.deleteAllAliases()
            exerciseDao.deleteAllExercises()

            exerciseDao.insertExercises(
                backup.exercises.map { item ->
                    val unit = TimeMigration.unitFor(item.unit)
                    val timeFormat = when {
                        item.unit == "SECONDS" || item.unit == "MINUTES" ->
                            TimeMigration.timeFormatFor(item.unit) ?: TimeFormat.MINUTES_SECONDS

                        else -> runCatching { TimeFormat.valueOf(item.timeFormat) }
                            .getOrDefault(TimeFormat.MINUTES_SECONDS)
                    }
                    ExerciseEntity(
                        id = item.id,
                        name = item.name,
                        defaultFromEpochDay = item.defaultFromEpochDay,
                        defaultBefore = item.defaultBefore,
                        sortOrder = item.sortOrder,
                        unit = unit,
                        isArchived = item.isArchived,
                        timeFormat = timeFormat
                    )
                }
            )
            exerciseDao.insertAliases(
                backup.aliases.map { AliasEntity(it.alias, it.exerciseId) }
            )
            dayDao.insertAll(
                backup.days.map {
                    DayEntity(
                        epochDay = it.epochDay,
                        note = it.note,
                        status = runCatching { DayStatus.valueOf(it.status) }
                            .getOrDefault(DayStatus.NONE),
                        isManualStatus = it.isManualStatus,
                        ambiguousDate = it.ambiguousDate
                    )
                }
            )
            entryDao.insertAll(
                backup.entries.map { item ->
                    val multiplier = multiplierFor(item.exerciseId)
                    EntryEntity(
                        id = item.id,
                        dayEpochDay = item.dayEpochDay,
                        exerciseId = item.exerciseId,
                        rawLine = item.rawLine,
                        done = TimeMigration.scaleValue(item.done, multiplier),
                        planned = TimeMigration.scaleValue(item.planned, multiplier),
                        debtApplied = item.debtApplied.map { it * multiplier },
                        note = item.note,
                        needsReview = item.needsReview
                    )
                }
            )
            planDao.insertRules(
                backup.planRules.map { item ->
                    PlanRuleEntity(
                        scope = item.scope,
                        dayOfWeek = item.dayOfWeek,
                        exerciseId = item.exerciseId,
                        reps = item.reps * multiplierFor(item.exerciseId)
                    )
                }
            )
            planDao.insertWeekDays(
                backup.planWeekDays.map {
                    PlanWeekDayEntity(it.dayOfWeek, it.isRestDay)
                }
            )
        }

        runCatching { ScheduleMode.valueOf(backup.scheduleMode) }
            .getOrNull()
            ?.let { settingsRepository.setScheduleMode(it) }

        return RestoreStats(
            exercises = backup.exercises.size,
            days = backup.days.size,
            entries = backup.entries.size,
            planRules = backup.planRules.size
        )
    }
}
