package com.example.fitlog.data.repository

import androidx.room.withTransaction
import com.example.fitlog.data.local.AppDatabase
import com.example.fitlog.data.local.Seed
import com.example.fitlog.data.local.entity.AliasEntity
import com.example.fitlog.data.local.entity.DayEntity
import com.example.fitlog.data.local.entity.EntryEntity
import com.example.fitlog.data.local.entity.ExerciseEntity
import com.example.fitlog.domain.model.DayRecord
import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.EntryRecord
import com.example.fitlog.domain.model.EntryRules
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.ExerciseCatalog
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat
import com.example.fitlog.domain.model.resolveExerciseUnitForSave
import com.example.fitlog.domain.parser.ParseResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class ImportStats(
    val days: Int,
    val entries: Int,
    val skippedEntries: Int
)

class WorkoutRepository(private val database: AppDatabase) {

    val days: Flow<List<DayRecord>> =
        database.dayDao().observeDays().map { days -> days.map { it.toDomain() } }

    val entries: Flow<List<EntryRecord>> =
        database.entryDao().observeAllWithExercise().map { rows -> rows.map { it.toDomain() } }

    val exercises: Flow<List<Exercise>> =
        database.exerciseDao().observeAll().map { exercises -> exercises.map { it.toDomain() } }

    /** Алиасы упражнений для диалога редактирования. */
    val aliasesByExercise: Flow<Map<Long, List<String>>> =
        database.exerciseDao().observeAliases().map { aliases ->
            aliases.groupBy({ it.exerciseId }, { it.alias })
        }

    /** Число записей истории по упражнениям: id -> count. */
    val entryCountsByExercise: Flow<Map<Long, Int>> =
        database.entryDao().observeEntryCounts().map { rows ->
            rows.associate { it.exerciseId to it.count }
        }

    /** Создаёт (id == null) или обновляет упражнение и его алиасы. */
    suspend fun saveExercise(
        id: Long?,
        name: String,
        aliasesText: String,
        unit: ExerciseUnit,
        timeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return

        val aliases = aliasesText
            .split(',')
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()

        database.withTransaction {
            val dao = database.exerciseDao()
            val existingId = id?.takeIf { it > 0L }
            val isNew = existingId == null
            val entity = if (existingId == null) {
                ExerciseEntity(
                    id = (dao.maxId() ?: 0L) + 1,
                    name = trimmedName,
                    sortOrder = (dao.maxSortOrder() ?: -1) + 1,
                    unit = unit,
                    timeFormat = timeFormat
                )
            } else {
                val existing = dao.getById(existingId) ?: return@withTransaction
                val hasEntries = dao.countByExerciseId(existingId) > 0
                existing.copy(
                    name = trimmedName,
                    unit = resolveExerciseUnitForSave(existing.unit, unit, hasEntries),
                    timeFormat = timeFormat
                )
            }

            // Важно: создание через @Insert, редактирование строго через @Update.
            // INSERT OR REPLACE удалил бы строку и обнулил entries.exerciseId
            // через ForeignKey.SET_NULL, а также удалил бы алиасы по CASCADE.
            if (isNew) {
                dao.insertExercise(entity)
            } else {
                dao.updateExercise(entity)
            }

            dao.deleteAliasesForExercise(entity.id)
            if (aliases.isNotEmpty()) {
                dao.deleteAliasesByKeys(aliases)
                dao.insertAliases(aliases.map { alias -> AliasEntity(alias, entity.id) })
            }
        }
    }

    suspend fun setExerciseArchived(id: Long, archived: Boolean) {
        database.withTransaction {
            val dao = database.exerciseDao()
            val existing = dao.getById(id) ?: return@withTransaction
            dao.updateExercise(existing.copy(isArchived = archived))
        }
    }

    suspend fun catalog(): ExerciseCatalog {
        // Seed загружается из RoomDatabase.Callback.onCreate асинхронно.
        // Если импорт открыли раньше, чем он завершился, догружаем справочник здесь.
        var exercises = database.exerciseDao().getExercises()
        if (exercises.isEmpty()) {
            Seed.populate(database.exerciseDao(), database.notificationPhraseDao())
            exercises = database.exerciseDao().getExercises()
        }
        val aliases = database.exerciseDao().getAliases().map { it.alias to it.exerciseId }
        return ExerciseCatalog.from(exercises.map { it.toDomain() }, aliases)
    }

    suspend fun setDayStatus(epochDay: Long, status: DayStatus, isManualStatus: Boolean) {
        database.dayDao().insertIfMissing(DayEntity(epochDay = epochDay))
        database.dayDao().updateStatus(epochDay, status, isManualStatus)
    }

    suspend fun addEntry(
        epochDay: Long,
        exerciseId: Long?,
        rawLine: String,
        done: Long?,
        planned: Long?,
        debtApplied: List<Long> = emptyList(),
        note: String? = null
    ) {
        database.withTransaction {
            database.dayDao().insertIfMissing(DayEntity(epochDay = epochDay))
            database.entryDao().insert(
                EntryEntity(
                    dayEpochDay = epochDay,
                    exerciseId = exerciseId,
                    rawLine = rawLine,
                    done = done,
                    planned = planned,
                    debtApplied = debtApplied,
                    note = note
                )
            )
        }
    }

    suspend fun updateEntry(
        entryId: Long,
        exerciseId: Long?,
        rawLine: String,
        done: Long?,
        planned: Long?,
        debtApplied: List<Long>,
        note: String?
    ) {
        database.withTransaction {
            val existing = database.entryDao().getById(entryId) ?: return@withTransaction
            if (EntryRules.isEmptyZero(done, planned)) {
                database.entryDao().deleteById(entryId)
            } else {
                database.entryDao().update(
                    existing.copy(
                        exerciseId = exerciseId,
                        rawLine = rawLine,
                        done = done,
                        planned = planned,
                        debtApplied = debtApplied,
                        note = note
                    )
                )
            }
        }
    }

    suspend fun deleteEntry(entryId: Long) {
        database.entryDao().deleteById(entryId)
    }

    /** Сохраняет новый порядок карточек упражнений (0..n-1). */
    suspend fun reorderExercises(orderedIds: List<Long>) {
        database.withTransaction {
            orderedIds.forEachIndexed { index, exerciseId ->
                database.exerciseDao().updateSortOrder(exerciseId, index)
            }
        }
    }

    /** Быстрое «+N / -N» с экрана «Сегодня»: меняет последнюю запись дня или создаёт её. */
    suspend fun addReps(
        epochDay: Long,
        exerciseId: Long,
        delta: Long,
        plannedIfMissing: Long? = null
    ) {
        database.withTransaction {
            database.dayDao().insertIfMissing(DayEntity(epochDay = epochDay))
            val latest = database.entryDao().getLatestFor(epochDay, exerciseId)
            if (latest == null) {
                if (delta <= 0L) return@withTransaction
                val planned = plannedIfMissing?.takeIf { it > 0L }
                database.entryDao().insert(
                    EntryEntity(
                        dayEpochDay = epochDay,
                        exerciseId = exerciseId,
                        rawLine = buildRawLine(delta, planned, emptyList()),
                        done = delta,
                        planned = planned
                    )
                )
            } else {
                val newDone = ((latest.done ?: 0L) + delta).coerceAtLeast(0L)
                val planned = latest.planned ?: plannedIfMissing?.takeIf { it > 0L }
                if (EntryRules.isEmptyZero(newDone, planned)) {
                    // Ноль без плана не несёт смысла: убираем запись из «Ленты».
                    database.entryDao().deleteById(latest.id)
                } else {
                    database.entryDao().update(
                        latest.copy(
                            done = newDone,
                            planned = planned,
                            rawLine = buildRawLine(newDone, planned, latest.debtApplied)
                        )
                    )
                }
            }
        }
    }

    /** Точный ввод с экрана «Сегодня»: «Сделано» и опциональный «План». */
    suspend fun setEntryValues(epochDay: Long, exerciseId: Long, done: Long, planned: Long?) {
        database.withTransaction {
            database.dayDao().insertIfMissing(DayEntity(epochDay = epochDay))
            val latest = database.entryDao().getLatestFor(epochDay, exerciseId)
            if (latest == null) {
                if (EntryRules.isEmptyZero(done, planned)) return@withTransaction
                database.entryDao().insert(
                    EntryEntity(
                        dayEpochDay = epochDay,
                        exerciseId = exerciseId,
                        rawLine = buildRawLine(done, planned, emptyList()),
                        done = done,
                        planned = planned
                    )
                )
            } else if (EntryRules.isEmptyZero(done, planned)) {
                database.entryDao().deleteById(latest.id)
            } else {
                database.entryDao().update(
                    latest.copy(
                        done = done,
                        planned = planned,
                        rawLine = buildRawLine(done, planned, latest.debtApplied)
                    )
                )
            }
        }
    }

    /** Удаляет все дни и записи, справочник упражнений остаётся. */
    suspend fun clearAll() {
        database.withTransaction {
            database.entryDao().deleteAll()
            database.dayDao().deleteAll()
        }
    }

    suspend fun import(result: ParseResult): ImportStats = database.withTransaction {
        var daysTouched = 0
        var entriesInserted = 0
        var skippedEntries = 0

        result.days.forEach { parsedDay ->
            val epochDay = parsedDay.date.toEpochDay()
            val existing = database.dayDao().getDay(epochDay)

            val explicitStatus = parsedDay.status != DayStatus.NONE
            val manualStatus = when {
                explicitStatus -> parsedDay.status
                existing?.isManualStatus == true -> existing.status
                else -> DayStatus.NONE
            }
            val isManualStatus = explicitStatus || existing?.isManualStatus == true

            val dayEntity = DayEntity(
                epochDay = epochDay,
                note = mergeNotes(existing?.note, parsedDay.note),
                status = manualStatus,
                isManualStatus = isManualStatus,
                ambiguousDate = (existing?.ambiguousDate == true) || parsedDay.ambiguousDate
            )
            // Обновляем день на месте (@Update), чтобы не удалить его и не
            // снести записи entries каскадом ForeignKey.CASCADE.
            if (database.dayDao().update(dayEntity) == 0) {
                database.dayDao().insertIfMissing(dayEntity)
            }
            daysTouched++

            val entries = parsedDay.entries.mapNotNull { parsedEntry ->
                val exerciseId = parsedEntry.exerciseId
                if (exerciseId == null) {
                    skippedEntries++
                    return@mapNotNull null
                }
                EntryEntity(
                    dayEpochDay = epochDay,
                    exerciseId = exerciseId,
                    rawLine = parsedEntry.rawLine,
                    done = parsedEntry.done,
                    planned = parsedEntry.planned,
                    debtApplied = parsedEntry.debtApplied
                )
            }
            if (entries.isNotEmpty()) {
                database.entryDao().insertAll(entries)
                entriesInserted += entries.size
            }
        }

        ImportStats(
            days = daysTouched,
            entries = entriesInserted,
            skippedEntries = skippedEntries
        )
    }

    private fun mergeNotes(existing: String?, incoming: String?): String? {
        val parts = listOfNotNull(
            existing?.takeIf { it.isNotBlank() },
            incoming?.takeIf { it.isNotBlank() }
        ).distinct()
        return parts.joinToString("; ").ifBlank { null }
    }

    private fun buildRawLine(done: Long?, planned: Long?, debtApplied: List<Long>): String = buildString {
        append(done ?: 0L)
        if (planned != null) append('/').append(planned)
        debtApplied.forEach { append(" (").append(it).append(')') }
    }
}
