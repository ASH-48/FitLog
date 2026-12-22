package com.example.fitlog.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.fitlog.data.local.entity.NotificationPhraseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationPhraseDao {

    @Query("SELECT * FROM notification_phrases ORDER BY id")
    fun observeAll(): Flow<List<NotificationPhraseEntity>>

    @Query("SELECT * FROM notification_phrases WHERE isEnabled = 1 ORDER BY id")
    suspend fun getEnabled(): List<NotificationPhraseEntity>

    @Query("SELECT COUNT(*) FROM notification_phrases")
    suspend fun count(): Int

    @Insert
    suspend fun insert(phrase: NotificationPhraseEntity): Long

    @Insert
    suspend fun insertAll(phrases: List<NotificationPhraseEntity>)

    @Update
    suspend fun update(phrase: NotificationPhraseEntity)

    @Delete
    suspend fun delete(phrase: NotificationPhraseEntity)
}
