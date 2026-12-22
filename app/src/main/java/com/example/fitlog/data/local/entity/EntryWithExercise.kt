package com.example.fitlog.data.local.entity

import androidx.room.Embedded
import com.example.fitlog.domain.model.ExerciseUnit

/** Запись вместе с названием и единицей упражнения (LEFT JOIN). */
data class EntryWithExercise(
    @Embedded val entry: EntryEntity,
    val exerciseName: String?,
    val exerciseUnit: ExerciseUnit?
)
