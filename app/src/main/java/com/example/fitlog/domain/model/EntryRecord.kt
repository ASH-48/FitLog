package com.example.fitlog.domain.model

/** Запись упражнения в дне. */
data class EntryRecord(
    val id: Long,
    val dayEpochDay: Long,
    val exerciseId: Long?,
    val exerciseName: String?,
    val exerciseUnit: ExerciseUnit?,
    val rawLine: String,
    val done: Long?,
    val planned: Long?,
    val debtApplied: List<Long>,
    val note: String?,
    val needsReview: Boolean,
    val exerciseTimeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS
)
