package com.example.fitlog.ui.today

import com.example.fitlog.domain.model.CompletedEntriesMode
import com.example.fitlog.domain.model.Exercise
import com.example.fitlog.domain.model.ExerciseOrderMode
import com.example.fitlog.domain.model.TodayFilterMode
import org.junit.Assert.assertEquals
import org.junit.Test

class TodayListBuilderTest {

    private fun item(
        id: Long,
        name: String,
        sortOrder: Int = id.toInt(),
        done: Long = 0L,
        planned: Long? = null,
        debt: Long = 0L
    ) = TodayExerciseUi(
        exercise = Exercise(id = id, name = name, sortOrder = sortOrder),
        done = done,
        planned = planned,
        planSource = PlanSource.NONE,
        debt = debt,
        tiktokMinutes = 0,
        tiktokPenalty = 0,
        tiktokHasAccess = false,
        isTiktokTarget = false
    )

    private fun ids(list: List<TodayExerciseUi>): List<Long> =
        list.map { it.exercise.id }

    private fun build(
        exercises: List<TodayExerciseUi>,
        filter: TodayFilterMode = TodayFilterMode.ALL,
        extraIds: Set<Long> = emptySet(),
        order: ExerciseOrderMode = ExerciseOrderMode.MANUAL,
        completed: CompletedEntriesMode = CompletedEntriesMode.KEEP,
        showCompleted: Boolean = false
    ) = TodayListBuilder.build(
        exercises = exercises,
        filter = filter,
        extraIds = extraIds,
        order = order,
        completed = completed,
        showCompleted = showCompleted
    )

    @Test
    fun `by plan keeps planned debt progress and extras`() {
        val exercises = listOf(
            item(1, "A", planned = 10),
            item(2, "B", debt = 5),
            item(3, "C", done = 5),
            item(4, "D"),
            item(5, "E")
        )

        val result = build(
            exercises = exercises,
            filter = TodayFilterMode.BY_PLAN,
            extraIds = setOf(5L)
        )

        assertEquals(listOf(1L, 2L, 3L, 5L), ids(result.visible))
    }

    @Test
    fun `all keeps everything`() {
        val exercises = listOf(item(1, "A"), item(2, "B"))
        assertEquals(listOf(1L, 2L), ids(build(exercises).visible))
    }

    @Test
    fun `manual keeps given order`() {
        val exercises = listOf(item(3, "C"), item(1, "A"), item(2, "B"))
        assertEquals(listOf(3L, 1L, 2L), ids(build(exercises).visible))
    }

    @Test
    fun `name sorts alphabetically`() {
        val exercises = listOf(item(1, "Яблоко"), item(2, "Абрикос"), item(3, "Банан"))
        assertEquals(
            listOf(2L, 3L, 1L),
            ids(build(exercises, order = ExerciseOrderMode.NAME).visible)
        )
    }

    @Test
    fun `move down puts completed at the end`() {
        val exercises = listOf(
            item(1, "A", done = 10, planned = 10),
            item(2, "B", done = 5, planned = 10),
            item(3, "C", done = 20, planned = 20)
        )

        val result = build(exercises, completed = CompletedEntriesMode.MOVE_DOWN)

        assertEquals(listOf(2L, 1L, 3L), ids(result.visible))
    }

    @Test
    fun `hide removes completed and reports them`() {
        val exercises = listOf(
            item(1, "A", done = 10, planned = 10),
            item(2, "B", done = 5, planned = 10),
            item(3, "C", done = 20, planned = 20)
        )

        val result = build(exercises, completed = CompletedEntriesMode.HIDE)

        assertEquals(listOf(2L), ids(result.visible))
        assertEquals(listOf(1L, 3L), ids(result.hidden))
    }

    @Test
    fun `hide with show completed puts them at the end`() {
        val exercises = listOf(
            item(1, "A", done = 10, planned = 10),
            item(2, "B", done = 5, planned = 10)
        )

        val result = build(
            exercises,
            completed = CompletedEntriesMode.HIDE,
            showCompleted = true
        )

        assertEquals(listOf(2L, 1L), ids(result.visible))
        assertEquals(emptyList<Long>(), ids(result.hidden))
    }

    @Test
    fun `completed requires closed debt`() {
        val exercises = listOf(item(1, "A", done = 10, planned = 10, debt = 5))

        val result = build(exercises, completed = CompletedEntriesMode.HIDE)

        assertEquals(listOf(1L), ids(result.visible))
        assertEquals(emptyList<Long>(), ids(result.hidden))
    }
}
