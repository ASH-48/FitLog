package com.example.fitlog.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.example.fitlog.data.local.entity.PlanRuleEntity
import com.example.fitlog.data.local.entity.PlanWeekDayEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {

    @Query("SELECT * FROM plan_rules")
    fun observeRules(): Flow<List<PlanRuleEntity>>

    @Query("SELECT * FROM plan_week_days")
    fun observeWeekDays(): Flow<List<PlanWeekDayEntity>>

    @Query("SELECT * FROM plan_rules")
    suspend fun getRules(): List<PlanRuleEntity>

    @Query("SELECT * FROM plan_week_days")
    suspend fun getWeekDays(): List<PlanWeekDayEntity>

    @Upsert
    suspend fun upsertRule(rule: PlanRuleEntity)

    @Upsert
    suspend fun upsertWeekDay(day: PlanWeekDayEntity)

    @Query("DELETE FROM plan_rules WHERE scope = :scope AND dayOfWeek = :dayOfWeek AND exerciseId = :exerciseId")
    suspend fun deleteRule(scope: String, dayOfWeek: Int, exerciseId: Long)

    @Query("DELETE FROM plan_rules WHERE scope = :scope AND dayOfWeek = :dayOfWeek")
    suspend fun clearDay(scope: String, dayOfWeek: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRules(rules: List<PlanRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeekDays(days: List<PlanWeekDayEntity>)

    @Query("DELETE FROM plan_rules")
    suspend fun deleteAllRules()

    @Query("DELETE FROM plan_week_days")
    suspend fun deleteAllWeekDays()
}
