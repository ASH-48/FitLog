package com.example.fitlog.domain.model

/**
 * Упражнение из справочника.
 *
 * @param defaultFromEpochDay дата, с которой начинает действовать правило
 *   «упражнение по умолчанию», если в записи не указан алиас.
 * @param defaultBefore true  — упражнение по умолчанию до [defaultFromEpochDay],
 *                      false — начиная с [defaultFromEpochDay].
 * @param isArchived скрыто с «Сегодня» и из конструктора планов, история сохраняется.
 */
data class Exercise(
    val id: Long,
    val name: String,
    val defaultFromEpochDay: Long? = null,
    val defaultBefore: Boolean? = null,
    val sortOrder: Int = 0,
    val unit: ExerciseUnit = ExerciseUnit.REPS,
    val isArchived: Boolean = false
)
