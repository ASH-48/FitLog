package com.example.fitlog.ui.today

import com.example.fitlog.domain.model.CompletedEntriesMode
import com.example.fitlog.domain.model.ExerciseOrderMode
import com.example.fitlog.domain.model.TodayFilterMode

data class TodayListResult(
    val visible: List<TodayExerciseUi>,
    val hidden: List<TodayExerciseUi>
)

/** Чистая логика фильтра, порядка и скрытия выполненных для «Сегодня». */
object TodayListBuilder {

    fun build(
        exercises: List<TodayExerciseUi>,
        filter: TodayFilterMode,
        extraIds: Set<Long>,
        order: ExerciseOrderMode,
        completed: CompletedEntriesMode,
        showCompleted: Boolean
    ): TodayListResult {
        val filtered = exercises.filter { item ->
            filter == TodayFilterMode.ALL ||
                item.exercise.id in extraIds ||
                (item.planned ?: 0L) > 0L ||
                item.debt > 0 ||
                item.done > 0
        }

        val ordered = when (order) {
            ExerciseOrderMode.MANUAL -> filtered
            ExerciseOrderMode.NAME -> filtered.sortedBy { it.exercise.name }
        }

        return when (completed) {
            CompletedEntriesMode.KEEP -> TodayListResult(ordered, emptyList())

            CompletedEntriesMode.MOVE_DOWN -> {
                val (open, done) = ordered.partition { !it.isCompleted }
                TodayListResult(open + done, emptyList())
            }

            CompletedEntriesMode.HIDE -> {
                val (open, done) = ordered.partition { !it.isCompleted }
                if (showCompleted) {
                    TodayListResult(open + done, emptyList())
                } else {
                    TodayListResult(open, done)
                }
            }
        }
    }
}
