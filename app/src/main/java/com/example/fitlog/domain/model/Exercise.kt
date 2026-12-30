package com.example.fitlog.domain.model

/**
 * Упражнение из справочника.
 *
 * @param defaultFromEpochDay дата, с которой начинает действовать правило
 *   «упражнение по умолчанию», если в записи не указан алиас.
 * @param defaultBefore true  — упражнение по умолчанию до [defaultFromEpochDay],
 *                      false — начиная с [defaultFromEpochDay].
 * @param isArchived скрыто с «Сегодня» и из конструктора планов, история сохраняется.
 * @param timeFormat точность отображения для [ExerciseUnit.TIME].
 */
data class Exercise(
    val id: Long,
    val name: String,
    val defaultFromEpochDay: Long? = null,
    val defaultBefore: Boolean? = null,
    val sortOrder: Int = 0,
    val unit: ExerciseUnit = ExerciseUnit.REPS,
    val isArchived: Boolean = false,
    val timeFormat: TimeFormat = TimeFormat.MINUTES_SECONDS
)
