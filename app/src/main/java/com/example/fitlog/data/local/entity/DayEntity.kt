package com.example.fitlog.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.fitlog.domain.model.DayStatus

@Entity(tableName = "days")
data class DayEntity(
    @PrimaryKey val epochDay: Long,
    val note: String? = null,
    val status: DayStatus = DayStatus.NONE,
    /** true, если статус выставлен вручную (или явно в тексте заметки). */
    @ColumnInfo(defaultValue = "0")
    val isManualStatus: Boolean = false,
    val ambiguousDate: Boolean = false
)
