package com.example.fitlog.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = DayEntity::class,
            parentColumns = ["epochDay"],
            childColumns = ["dayEpochDay"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("dayEpochDay"), Index("exerciseId")]
)
data class EntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayEpochDay: Long,
    val exerciseId: Long? = null,
    val rawLine: String,
    val done: Long? = null,
    val planned: Long? = null,
    /** Числа из скобок: (10)(20) -> [10, 20]. */
    val debtApplied: List<Long> = emptyList(),
    val note: String? = null,
    val needsReview: Boolean = false
)
