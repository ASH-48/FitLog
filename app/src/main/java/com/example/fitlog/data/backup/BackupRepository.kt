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

/** Данные бэкапа, уже проверенные и готовые к записи в Room одной транзакцией. */
internal data class RestoredBackup(
    val exercises: List<ExerciseEntity>,
    val aliases: List<AliasEntity>,
    val days: List<DayEntity>,
    val entries: List<EntryEntity>,
    val planRules: List<PlanRuleEntity>,
    val planWeekDays: List<PlanWeekDayEntity>,
    val scheduleMode: ScheduleMode?
)

/**
 * Проверяет ссылочную целостность JSON-копии и преобразует её в сущности Room.
 *
 * Упражнения сохраняют точные `id`, поэтому `entries.exerciseId`,
 * `aliases.exerciseId` и `plan_rules.exerciseId` продолжают указывать на свои
 * упражнения и не превращаются в «Без упражнения». Ссылки на отсутствующие
 * упражнения отклоняются до удаления текущих данных.
 */
internal fun prepareBackupRestore(backup: BackupFile): RestoredBackup {
    val exerciseIds = backup.exercises.map { it.id }.toSet()
    require(exerciseIds.size == backup.exercises.size) {
        "В резервной копии повторяются id упражнений"
    }
    val dayIds = backup.days.map { it.epochDay }.toSet()
    require(dayIds.size == backup.days.size) {
        "В резервной копии повторяются дни"
    }
    val aliasKeys = backup.aliases.map { it.alias }
    require(aliasKeys.size == aliasKeys.toSet().size) {
        "В резервной копии повторяются алиасы"
    }

    fun requireExercise(exerciseId: Long, context: String) {
        require(exerciseId in exerciseIds) {
            "В резервной копии нет упражнения id=$exerciseId ($context)"
        }
    }

    backup.aliases.forEach { requireExercise(it.exerciseId, "алиас «${it.alias}»") }
    backup.planRules.forEach { rule ->
        requireExercise(rule.exerciseId, "правило ${rule.scope}/${rule.dayOfWeek}")
    }
    backup.entries.forEach { entry ->
        require(entry.dayEpochDay in dayIds) {
            "В резервной копии нет дня ${entry.dayEpochDay} для записи ${entry.id}"
        }
        entry.exerciseId?.let { requireExercise(it, "запись ${entry.id}") }
    }

    val oldUnits = backup.exercises.associate { it.id to it.unit }
    fun multiplierFor(exerciseId: Long?): Long =
        exerciseId?.let { oldUnits[it] }?.let { TimeMigration.multiplierFor(it) } ?: 1L

    return RestoredBackup(
        exercises = backup.exercises.map { item ->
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
        },
        aliases = backup.aliases.map { AliasEntity(it.alias, it.exerciseId) },
        days = backup.days.map {
            DayEntity(
                epochDay = it.epochDay,
                note = it.note,
                status = runCatching { DayStatus.valueOf(it.status) }
                    .getOrDefault(DayStatus.NONE),
                isManualStatus = it.isManualStatus,
                ambiguousDate = it.ambiguousDate
            )
        },
        entries = backup.entries.map { item ->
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
        },
        planRules = backup.planRules.map { item ->
            PlanRuleEntity(
                scope = item.scope,
                dayOfWeek = item.dayOfWeek,
                exerciseId = item.exerciseId,
                reps = item.reps * multiplierFor(item.exerciseId)
            )
        },
        planWeekDays = backup.planWeekDays.map {
            PlanWeekDayEntity(it.dayOfWeek, it.isRestDay)
        },
        scheduleMode = runCatching { ScheduleMode.valueOf(backup.scheduleMode) }.getOrNull()
    )
}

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
        val restored = prepareBackupRestore(backup)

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

            // Упражнения вставляются с точными id из копии до записей-ссылок.
            exerciseDao.insertExercises(restored.exercises)
            exerciseDao.insertAliases(restored.aliases)
            dayDao.insertAll(restored.days)
            entryDao.insertAll(restored.entries)
            planDao.insertRules(restored.planRules)
            planDao.insertWeekDays(restored.planWeekDays)
        }

        restored.scheduleMode?.let { settingsRepository.setScheduleMode(it) }

        return RestoreStats(
            exercises = backup.exercises.size,
            days = backup.days.size,
            entries = backup.entries.size,
            planRules = backup.planRules.size
        )
    }
}
