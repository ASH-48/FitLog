package com.example.fitlog.domain.model

/**
 * Единицу измерения нельзя менять у существующего упражнения, по которому
 * уже есть записи: иначе старые числа (повторы, метры) исказятся при показе
 * по новой единице (например, 50 повторов стали бы 50 мс).
 */
fun isExerciseUnitLocked(exerciseId: Long?, entryCount: Int): Boolean =
    exerciseId != null && exerciseId > 0L && entryCount > 0

/** Защита на уровне репозитория: при истории сохраняется прежняя единица. */
fun resolveExerciseUnitForSave(
    existingUnit: ExerciseUnit,
    requestedUnit: ExerciseUnit,
    hasEntries: Boolean
): ExerciseUnit = if (hasEntries) existingUnit else requestedUnit
