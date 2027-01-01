package com.example.fitlog.ui.today

import com.example.fitlog.domain.model.CelebrationMode

/** Состояние выполнения плана для салюта: только упражнения с планом > 0. */
data class CelebrationSnapshot(
    val plannedIds: Set<Long>,
    val completedIds: Set<Long>
) {
    val allPlannedCompleted: Boolean
        get() = plannedIds.isNotEmpty() && completedIds.containsAll(plannedIds)
}

/** Тип повода для эффекта при закрытии плана. */
enum class CelebrationReason { EXERCISE, FULL_PLAN }

/**
 * Параметры эффекта, который нужно показать: конфетти и/или салют.
 * Ничего не показывается, когда режим эффекта — [CelebrationMode.NONE]
 * или перехода «не выполнено → выполнено» не было.
 */
data class CelebrationEffect(
    val confettiMillis: Long?,
    val confettiParticles: Int,
    val fireworksMillis: Long?
)

internal fun celebrationSnapshot(exercises: List<TodayExerciseUi>): CelebrationSnapshot {
    val planned = exercises.filter { (it.planned ?: 0L) > 0L }
    val plannedIds = planned.map { it.exercise.id }.toSet()
    val completedIds = planned
        .filter { it.done >= (it.planned ?: 0L) }
        .map { it.exercise.id }
        .toSet()
    return CelebrationSnapshot(plannedIds = plannedIds, completedIds = completedIds)
}

/** Частиц конфетти за упражнение/весь план в зависимости от режима. */
internal fun confettiParticleCount(mode: CelebrationMode, reason: CelebrationReason): Int =
    when (mode) {
        CelebrationMode.NONE -> 0
        CelebrationMode.SUBTLE -> if (reason == CelebrationReason.FULL_PLAN) 40 else 36
        CelebrationMode.RICH -> if (reason == CelebrationReason.FULL_PLAN) 150 else 88
        CelebrationMode.FIREWORKS -> if (reason == CelebrationReason.FULL_PLAN) 110 else 88
    }

/**
 * Решает, какой эффект показать при переходе состояния.
 *
 * - previous == null — базовый снимок после загрузки/смены дня: без эффекта
 *   (защита от повторного срабатывания уже выполненного);
 * - полный план закрыт — эффект для [CelebrationReason.FULL_PLAN]
 *   (в режиме FIREWORKS — многозалповый салют поверх конфетти);
 * - отдельное упражнение закрыто — эффект для [CelebrationReason.EXERCISE].
 *
 * Блокировки «один раз в день» нет: если пользователь уменьшил счётчик
 * (например, через «-5») и снова добил до плана — эффект запускается заново.
 */
internal fun decideCelebration(
    previous: CelebrationSnapshot?,
    current: CelebrationSnapshot,
    mode: CelebrationMode
): CelebrationEffect? {
    if (previous == null || mode == CelebrationMode.NONE) return null
    val allJustCompleted = current.allPlannedCompleted && !previous.allPlannedCompleted
    val newlyCompleted = current.completedIds.any { it !in previous.completedIds }
    val reason = when {
        allJustCompleted -> CelebrationReason.FULL_PLAN
        newlyCompleted -> CelebrationReason.EXERCISE
        else -> return null
    }
    val confettiMillis = when (reason) {
        CelebrationReason.FULL_PLAN -> mode.planMillis
        CelebrationReason.EXERCISE -> mode.exerciseMillis
    }
    val fireworksMillis = if (
        reason == CelebrationReason.FULL_PLAN &&
        mode == CelebrationMode.FIREWORKS
    ) {
        mode.planMillis
    } else {
        null
    }
    return CelebrationEffect(
        confettiMillis = confettiMillis,
        confettiParticles = confettiParticleCount(mode, reason),
        fireworksMillis = fireworksMillis
    )
}
