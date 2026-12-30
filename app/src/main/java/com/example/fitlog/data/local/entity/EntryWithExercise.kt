package com.example.fitlog.data.local.entity

import androidx.room.Embedded
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat

/** Запись вместе с названием, единицей и точностью упражнения (LEFT JOIN). */
data class EntryWithExercise(
    @Embedded val entry: EntryEntity,
    val exerciseName: String?,
    val exerciseUnit: ExerciseUnit?,
    val exerciseTimeFormat: TimeFormat?
)
