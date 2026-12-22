package com.example.fitlog.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Настройки дня недели для режима WEEKLY. */
@Entity(tableName = "plan_week_days")
data class PlanWeekDayEntity(
    @PrimaryKey val dayOfWeek: Int,
    val isRestDay: Boolean = false
)
