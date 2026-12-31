package com.example.fitlog.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.fitlog.data.local.entity.DayEntity
import com.example.fitlog.domain.model.DayStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface DayDao {

    @Query("SELECT * FROM days ORDER BY epochDay DESC")
    fun observeDays(): Flow<List<DayEntity>>

    @Query("SELECT * FROM days WHERE epochDay = :epochDay")
    suspend fun getDay(epochDay: Long): DayEntity?

    @Query("SELECT * FROM days ORDER BY epochDay")
    suspend fun getAll(): List<DayEntity>

    @Insert
    suspend fun insertAll(days: List<DayEntity>)

    /** Не перезаписывает заметку/статус уже существующего дня. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(day: DayEntity)

    /** Возвращает число обновлённых строк: 0 — дня ещё нет. */
    @Update
    suspend fun update(day: DayEntity): Int

    @Query("UPDATE days SET status = :status, isManualStatus = :isManualStatus WHERE epochDay = :epochDay")
    suspend fun updateStatus(epochDay: Long, status: DayStatus, isManualStatus: Boolean)

    @Query("DELETE FROM days WHERE epochDay = :epochDay")
    suspend fun delete(epochDay: Long)

    @Query("DELETE FROM days")
    suspend fun deleteAll()
}
