package com.example.fitlog.data.local.entity

import androidx.room.Entity

/**
 * Правило расписания.
 *
 * @param scope "DAILY" или "WEEKLY".
 * @param dayOfWeek 0 для DAILY, 1..7 (Пн..Вс) для WEEKLY.
 */
@Entity(tableName = "plan_rules", primaryKeys = ["scope", "dayOfWeek", "exerciseId"])
data class PlanRuleEntity(
    val scope: String,
    val dayOfWeek: Int,
    val exerciseId: Long,
    val reps: Long
)
