package com.example.fitlog.ui.today

import com.example.fitlog.ui.common.ConfettiKind

/** Состояние выполнения плана для салютов: только упражнения с планом > 0. */
data class CelebrationSnapshot(
    val plannedIds: Set<Long>,
    val completedIds: Set<Long>
) {
    val allPlannedCompleted: Boolean
        get() = plannedIds.isNotEmpty() && completedIds.containsAll(plannedIds)
}

data class CelebrationDecision(
    val event: ConfettiKind?,
    val smallFiredToday: Boolean,
    val bigFiredToday: Boolean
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

/**
 * Решает, какой салют показать при переходе состояния.
 *
 * - previous == null — базовый снимок после загрузки/смены дня, без салюта;
 * - большой фейерверк важнее малого и показывается в момент выполнения всех
 *   запланированных упражнений (один раз за день);
 * - малый салют — один раз за день в момент первого выполнения плана.
 */
internal fun decideCelebration(
    previous: CelebrationSnapshot?,
    current: CelebrationSnapshot,
    smallFiredToday: Boolean,
    bigFiredToday: Boolean
): CelebrationDecision {
    if (previous == null) {
        return CelebrationDecision(null, smallFiredToday, bigFiredToday)
    }
    val newlyCompleted = current.completedIds.any { it !in previous.completedIds }
    val allJustCompleted = current.allPlannedCompleted && !previous.allPlannedCompleted
    if (allJustCompleted && !bigFiredToday) {
        return CelebrationDecision(ConfettiKind.BIG, smallFiredToday = true, bigFiredToday = true)
    }
    if (newlyCompleted && !smallFiredToday) {
        return CelebrationDecision(ConfettiKind.SMALL, smallFiredToday = true, bigFiredToday = bigFiredToday)
    }
    return CelebrationDecision(null, smallFiredToday, bigFiredToday)
}
