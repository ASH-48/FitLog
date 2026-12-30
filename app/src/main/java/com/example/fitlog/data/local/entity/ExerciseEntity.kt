package com.example.fitlog.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.fitlog.domain.model.ExerciseUnit
import com.example.fitlog.domain.model.TimeFormat

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: Long,
    val name: String,
    /**
     * Дата, с которой действует правило «упражнение по умолчанию».
     * Хранится как epochDay, чтобы не зависеть от java.time в SQLite.
     */
    val defaultFromEpochDay: Long? = null,
    /**
     * true  — упражнение по умолчанию до [defaultFromEpochDay],
     * false — начиная с [defaultFromEpochDay].
     */
    val defaultBefore: Boolean? = null,
    val sortOrder: Int = 0,
    @ColumnInfo(defaultValue = "'REPS'")
    val unit: ExerciseUnit = ExerciseUnit.REPS,
    @ColumnInfo(defaultValue = "0")
    val isArchived: Boolean = false,
    @ColumnInfo(defaultValue = "'MINUTES_SECONDS'")
    val timeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS
)
