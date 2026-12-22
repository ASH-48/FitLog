package com.example.fitlog.domain.model

/** Запись упражнения в дне. */
data class EntryRecord(
    val id: Long,
    val dayEpochDay: Long,
    val exerciseId: Long?,
    val exerciseName: String?,
    val exerciseUnit: ExerciseUnit?,
    val rawLine: String,
    val done: Int?,
    val planned: Int?,
    val debtApplied: List<Int>,
    val note: String?,
    val needsReview: Boolean
)
