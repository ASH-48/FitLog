package com.example.fitlog.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.fitlog.data.local.entity.AliasEntity
import com.example.fitlog.data.local.entity.ExerciseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {

    @Query("SELECT * FROM exercises ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises ORDER BY sortOrder ASC, id ASC")
    suspend fun getExercises(): List<ExerciseEntity>

    @Query("SELECT * FROM aliases")
    fun observeAliases(): Flow<List<AliasEntity>>

    @Query("SELECT * FROM aliases")
    suspend fun getAliases(): List<AliasEntity>

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(exercises: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAliases(aliases: List<AliasEntity>)

    @Query("UPDATE exercises SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun getById(id: Long): ExerciseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercise(exercise: ExerciseEntity)

    @Update
    suspend fun updateExercise(exercise: ExerciseEntity)

    @Query("DELETE FROM aliases WHERE exerciseId = :exerciseId")
    suspend fun deleteAliasesForExercise(exerciseId: Long)

    @Query("SELECT MAX(id) FROM exercises")
    suspend fun maxId(): Long?

    @Query("SELECT MAX(sortOrder) FROM exercises")
    suspend fun maxSortOrder(): Int?

    @Query("DELETE FROM exercises")
    suspend fun deleteAllExercises()

    @Query("DELETE FROM aliases")
    suspend fun deleteAllAliases()
}
