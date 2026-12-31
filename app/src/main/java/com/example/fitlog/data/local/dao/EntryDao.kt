package com.example.fitlog.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.fitlog.data.local.entity.EntryEntity
import com.example.fitlog.data.local.entity.EntryWithExercise
import kotlinx.coroutines.flow.Flow

data class ExerciseEntryCount(val exerciseId: Long, val count: Int)

@Dao
interface EntryDao {

    @Query(
        """
        SELECT entries.*, exercises.name AS exerciseName, exercises.unit AS exerciseUnit,
               exercises.timeFormat AS exerciseTimeFormat
        FROM entries
        LEFT JOIN exercises ON exercises.id = entries.exerciseId
        ORDER BY entries.dayEpochDay ASC, entries.id ASC
        """
    )
    fun observeAllWithExercise(): Flow<List<EntryWithExercise>>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun getById(id: Long): EntryEntity?

    @Query(
        "SELECT * FROM entries WHERE dayEpochDay = :epochDay AND exerciseId = :exerciseId " +
            "ORDER BY id DESC LIMIT 1"
    )
    suspend fun getLatestFor(epochDay: Long, exerciseId: Long): EntryEntity?

    @Query("SELECT * FROM entries WHERE dayEpochDay = :epochDay ORDER BY id")
    suspend fun getForDay(epochDay: Long): List<EntryEntity>

    @Query("SELECT * FROM entries ORDER BY dayEpochDay, id")
    suspend fun getAll(): List<EntryEntity>

    @Query(
        "SELECT exerciseId, COUNT(*) AS count FROM entries " +
            "WHERE exerciseId IS NOT NULL GROUP BY exerciseId"
    )
    fun observeEntryCounts(): Flow<List<ExerciseEntryCount>>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM entries " +
            "WHERE dayEpochDay = :dayEpochDay AND exerciseId = :exerciseId)"
    )
    suspend fun existsForDayAndExercise(dayEpochDay: Long, exerciseId: Long): Boolean

    /**
     * Атомарно добавляет запись, только если за этот день по упражнению
     * ещё нет ни одной записи. Защищает автозаполнение от дублей.
     */
    @Transaction
    suspend fun insertIfAbsentForDay(entry: EntryEntity): Boolean {
        val exerciseId = entry.exerciseId ?: return false
        if (existsForDayAndExercise(entry.dayEpochDay, exerciseId)) return false
        insert(entry)
        return true
    }

    @Query("SELECT MAX(dayEpochDay) FROM entries")
    suspend fun maxDayEpochDay(): Long?

    @Insert
    suspend fun insert(entry: EntryEntity): Long

    @Insert
    suspend fun insertAll(entries: List<EntryEntity>)

    @Update
    suspend fun update(entry: EntryEntity)

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM entries")
    suspend fun deleteAll()
}
