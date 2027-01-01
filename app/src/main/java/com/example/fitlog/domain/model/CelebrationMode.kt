package com.example.fitlog.domain.model

/**
 * Режим праздничных эффектов при выполнении плана.
 *
 * @property exerciseMillis длительность эффекта за одно упражнение
 * @property planMillis длительность эффекта за закрытие всего плана на день
 */
enum class CelebrationMode(
    val exerciseMillis: Long,
    val planMillis: Long
) {
    /** Эффекты полностью отключены. */
    NONE(exerciseMillis = 0L, planMillis = 0L),

    /** Лёгкое конфетти: немного небольших частиц. */
    SUBTLE(exerciseMillis = 1_300L, planMillis = 2_000L),

    /** Яркое крупное конфетти. */
    RICH(exerciseMillis = 2_200L, planMillis = 3_500L),

    /** Конфетти за упражнение и многозалповый салют за весь план (по умолчанию). */
    FIREWORKS(exerciseMillis = 2_200L, planMillis = 4_000L)
}
