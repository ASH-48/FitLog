package com.example.fitlog.data.backup

import kotlinx.serialization.Serializable

/**
 * Полная резервная копия. Единицы и статусы хранятся строками,
 * чтобы формат не зависел от переименования enum-ов.
 */
@Serializable
data class BackupFile(
    val version: Int = 1,
    val createdAt: String = "",
    val scheduleMode: String = "NONE",
    val exercises: List<BackupExercise> = emptyList(),
    val aliases: List<BackupAlias> = emptyList(),
    val days: List<BackupDay> = emptyList(),
    val entries: List<BackupEntry> = emptyList(),
    val planRules: List<BackupPlanRule> = emptyList(),
    val planWeekDays: List<BackupPlanWeekDay> = emptyList()
)

@Serializable
data class BackupExercise(
    val id: Long,
    val name: String,
    val defaultFromEpochDay: Long? = null,
    val defaultBefore: Boolean? = null,
    val sortOrder: Int = 0,
    val unit: String = "REPS",
    val isArchived: Boolean = false
)

@Serializable
data class BackupAlias(val alias: String, val exerciseId: Long)

@Serializable
data class BackupDay(
    val epochDay: Long,
    val note: String? = null,
    val status: String = "NONE",
    val isManualStatus: Boolean = false,
    val ambiguousDate: Boolean = false
)

@Serializable
data class BackupEntry(
    val id: Long,
    val dayEpochDay: Long,
    val exerciseId: Long? = null,
    val rawLine: String = "",
    val done: Int? = null,
    val planned: Int? = null,
    val debtApplied: List<Int> = emptyList(),
    val note: String? = null,
    val needsReview: Boolean = false
)

@Serializable
data class BackupPlanRule(
    val scope: String,
    val dayOfWeek: Int,
    val exerciseId: Long,
    val reps: Int
)

@Serializable
data class BackupPlanWeekDay(val dayOfWeek: Int, val isRestDay: Boolean)
