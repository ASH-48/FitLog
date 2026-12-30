package com.example.fitlog.domain.model

/**
 * Итоговый план на день с учётом штрафа за TikTok.
 *
 * Штраф прибавляется к целевому упражнению, если оно уже есть в расписании,
 * или добавляет его отдельной записью, если в этот день упражнения в
 * расписании нет (например, выходной). Нулевые и отрицательные пункты
 * отбрасываются.
 */
fun effectiveDayPlan(
    dayPlan: List<PlannedExercise>,
    tiktokPenalty: Int,
    tiktokTargetExerciseId: Long?
): List<PlannedExercise> {
    val base = dayPlan.filter { it.reps > 0L }
    if (tiktokPenalty <= 0 || tiktokTargetExerciseId == null) return base
    val penalty = tiktokPenalty.toLong()
    if (base.any { it.exerciseId == tiktokTargetExerciseId }) {
        return base.map { planned ->
            if (planned.exerciseId == tiktokTargetExerciseId) {
                planned.copy(reps = planned.reps + penalty)
            } else {
                planned
            }
        }
    }
    return base + PlannedExercise(tiktokTargetExerciseId, penalty)
}
