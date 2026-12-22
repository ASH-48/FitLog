package com.example.fitlog.data.repository

import com.example.fitlog.data.local.dao.NotificationPhraseDao
import com.example.fitlog.data.local.entity.NotificationPhraseEntity
import kotlinx.coroutines.flow.Flow

class NotificationRepository(private val dao: NotificationPhraseDao) {

    val phrases: Flow<List<NotificationPhraseEntity>> = dao.observeAll()

    suspend fun enabledPhrases(): List<NotificationPhraseEntity> = dao.getEnabled()

    suspend fun add(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.insert(NotificationPhraseEntity(text = trimmed))
    }

    suspend fun update(phrase: NotificationPhraseEntity, text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) dao.update(phrase.copy(text = trimmed))
    }

    suspend fun setEnabled(phrase: NotificationPhraseEntity, enabled: Boolean) {
        dao.update(phrase.copy(isEnabled = enabled))
    }

    suspend fun delete(phrase: NotificationPhraseEntity) {
        dao.delete(phrase)
    }
}
