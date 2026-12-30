package com.example.fitlog.data.repository

import com.example.fitlog.data.local.entity.DayEntity
import com.example.fitlog.data.local.entity.EntryEntity
import com.example.fitlog.data.local.entity.EntryWithExercise
import com.example.fitlog.data.local.entity.ExerciseEntity
import com.example.fitlog.domain.model.DayRecord
import com.example.fitlog.domain.model.EntryRecord
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.TimeFormat
import java.time.LocalDate

fun ExerciseEntity.toDomain(): Exercise = Exercise(
    id = id,
    name = name,
    defaultFromEpochDay = defaultFromEpochDay,
    defaultBefore = defaultBefore,
    sortOrder = sortOrder,
    unit = unit,
    isArchived = isArchived,
    timeFormat = timeFormat
)

fun DayEntity.toDomain(): DayRecord = DayRecord(
    epochDay = epochDay,
    date = LocalDate.ofEpochDay(epochDay),
    note = note,
    status = status,
    isManualStatus = isManualStatus,
    ambiguousDate = ambiguousDate
)

fun EntryWithExercise.toDomain(): EntryRecord = EntryRecord(
    id = entry.id,
    dayEpochDay = entry.dayEpochDay,
    exerciseId = entry.exerciseId,
    exerciseName = exerciseName,
    exerciseUnit = exerciseUnit,
    rawLine = entry.rawLine,
    done = entry.done,
    planned = entry.planned,
    debtApplied = entry.debtApplied,
    note = entry.note,
    needsReview = entry.needsReview,
    exerciseTimeFormat = exerciseTimeFormat ?: TimeFormat.MINUTES_SECONDS
)

/** Запись без JOIN, когда упражнение уже загружено отдельно. */
fun EntryEntity.toDomain(exercise: Exercise?): EntryRecord = EntryRecord(
    id = id,
    dayEpochDay = dayEpochDay,
    exerciseId = exerciseId,
    exerciseName = exercise?.name,
    exerciseUnit = exercise?.unit,
    rawLine = rawLine,
    done = done,
    planned = planned,
    debtApplied = debtApplied,
    note = note,
    needsReview = needsReview,
    exerciseTimeFormat = exercise?.timeFormat ?: TimeFormat.MINUTES_SECONDS
)
