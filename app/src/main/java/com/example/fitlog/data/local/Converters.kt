package com.example.fitlog.data.local

import androidx.room.TypeConverter
import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.ExerciseUnit

class Converters {

    @TypeConverter
    fun fromIntList(value: List<Int>): String = value.joinToString(separator = ",")

    @TypeConverter
    fun toIntList(value: String): List<Int> =
        value.split(',')
            .mapNotNull { it.trim().toIntOrNull() }

    @TypeConverter
    fun fromDayStatus(value: DayStatus): String = value.name

    @TypeConverter
    fun toDayStatus(value: String): DayStatus =
        runCatching { DayStatus.valueOf(value) }.getOrDefault(DayStatus.NONE)

    @TypeConverter
    fun fromExerciseUnit(value: ExerciseUnit): String = value.name

    @TypeConverter
    fun toExerciseUnit(value: String): ExerciseUnit =
        runCatching { ExerciseUnit.valueOf(value) }.getOrDefault(ExerciseUnit.REPS)
}
