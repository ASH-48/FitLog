package com.example.fitlog.data.local

import androidx.room.TypeConverter
import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat

class Converters {

    @TypeConverter
    fun fromLongList(value: List<Long>): String = value.joinToString(separator = ",")

    @TypeConverter
    fun toLongList(value: String): List<Long> =
        value.split(',')
            .mapNotNull { it.trim().toLongOrNull() }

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

    @TypeConverter
    fun fromTimeFormat(value: TimeFormat): String = value.name

    @TypeConverter
    fun toTimeFormat(value: String): TimeFormat =
        runCatching { TimeFormat.valueOf(value) }.getOrDefault(TimeFormat.MINUTES_SECONDS)
}
