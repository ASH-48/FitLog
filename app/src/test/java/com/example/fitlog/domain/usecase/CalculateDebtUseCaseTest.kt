package com.example.fitlog.domain.usecase

import com.example.fitlog.domain.model.DayStatus
import com.example.fitlog.domain.model.DebtMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalculateDebtUseCaseTest {

    private val useCase = CalculateDebtUseCase()

    private fun entry(
        id: Long,
        day: Long,
        exerciseId: Long = 1,
        done: Long?,
        planned: Long?,
        applied: List<Long> = emptyList(),
        rawLine: String = ""
    ) = DebtEntry(
        id = id,
        dayEpochDay = day,
        exerciseId = exerciseId,
        done = done,
        planned = planned,
        debtApplied = applied,
        rawLine = rawLine
    )

    @Test
    fun `under performance increases debt`() {
        val result = useCase(listOf(entry(1, 1, done = 45, planned = 60)))
        assertEquals(15L, result.byExercise[1])
        assertEquals(15L, result.total)
    }

    @Test
    fun `excess without brackets repays debt automatically`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 45, planned = 60), // долг 15
                entry(2, 2, done = 100, planned = 40) // excess 60 -> applied 15
            )
        )
        assertEquals(0L, result.byExercise[1])
    }

    @Test
    fun `automatic repayment is reported in appliedByDay`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 45, planned = 60), // долг 15
                entry(2, 2, done = 100, planned = 40) // excess 60 -> applied 15
            )
        )
        assertEquals(15L, result.appliedByDay[2]?.get(1))
    }

    @Test
    fun `explicit bracket repayment is reported in appliedByDay`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 100),
                entry(2, 2, done = 100, planned = 40, applied = listOf(10))
            )
        )
        assertEquals(10L, result.appliedByDay[2]?.get(1))
    }

    @Test
    fun `day with both shortfall and repayment reports actual applied amount`() {
        val result = useCase(
            listOf(
                entry(1, 1, exerciseId = 1, done = 0, planned = 10),
                entry(2, 1, exerciseId = 2, done = 0, planned = 20),
                entry(3, 2, exerciseId = 1, done = 50, planned = 20),
                entry(4, 2, exerciseId = 2, done = 0, planned = 10)
            )
        )
        assertEquals(10L, result.appliedByDay[2]?.get(1))
        assertEquals(0L, result.byExercise[1])
        assertEquals(30L, result.byExercise[2]) // 20 + 10
    }

    @Test
    fun `explicit brackets limit automatic repayment`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 100), // долг 100
                entry(2, 2, done = 100, planned = 40, applied = listOf(10)) // excess 60, скобки 10
            )
        )
        assertEquals(90L, result.byExercise[1])
    }

    @Test
    fun `automatic repayment closes deficit days FIFO`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 30),
                entry(2, 2, done = 0, planned = 20),
                entry(3, 3, done = 100, planned = 40) // excess 60 -> applied 50
            )
        )
        assertEquals(DayStatus.CLOSED, result.autoDayStatuses[1])
        assertEquals(DayStatus.CLOSED, result.autoDayStatuses[2])
        assertEquals(0L, result.byExercise[1])
    }

    @Test
    fun `excess with brackets reduces debt`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 45, planned = 60), // долг 15
                entry(2, 2, done = 80, planned = 40, applied = listOf(30))
            )
        )
        assertEquals(0L, result.byExercise[1])
    }

    @Test
    fun `applied is capped by excess`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 100), // долг 100
                entry(2, 2, done = 50, planned = 40, applied = listOf(30)) // excess 10
            )
        )
        assertEquals(90L, result.byExercise[1])
    }

    @Test
    fun `applied is capped by current debt`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 5), // долг 5
                entry(2, 2, done = 100, planned = 40, applied = listOf(30))
            )
        )
        assertEquals(0L, result.byExercise[1])
        assertTrue(result.byExercise.values.all { it >= 0L })
    }

    @Test
    fun `multiple brackets are summed`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 100),
                entry(2, 2, done = 80, planned = 40, applied = listOf(20, 20))
            )
        )
        assertEquals(60L, result.byExercise[1])
    }

    @Test
    fun `entry without plan repays debt with all done`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 20), // долг 20
                entry(2, 2, done = 50, planned = null) // свободный excess 50 -> applied 20
            )
        )
        assertEquals(0L, result.byExercise[1])
        assertEquals(20L, result.appliedByDay[2]?.get(1))
        assertEquals(DayStatus.CLOSED, result.autoDayStatuses[1])
    }

    @Test
    fun `entry with zero plan repays debt as free excess`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 30), // долг 30
                entry(2, 2, done = 10, planned = 0)
            )
        )
        assertEquals(20L, result.byExercise[1])
        assertEquals(10L, result.appliedByDay[2]?.get(1))
        assertEquals(DayStatus.OPEN, result.autoDayStatuses[1])
    }

    @Test
    fun `partial no plan repayment keeps old day open`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 30),
                entry(2, 2, done = 12, planned = null)
            )
        )
        assertEquals(18L, result.byExercise[1])
        assertEquals(12L, result.appliedByDay[2]?.get(1))
        assertEquals(DayStatus.OPEN, result.autoDayStatuses[1])
    }

    @Test
    fun `no plan progress changes old day status from open to closed`() {
        val deficit = entry(1, 1, done = 0, planned = 30)

        val partial = useCase(
            listOf(deficit, entry(2, 2, done = 10, planned = null))
        )
        assertEquals(DayStatus.OPEN, partial.autoDayStatuses[1])

        val full = useCase(
            listOf(deficit, entry(2, 2, done = 30, planned = null))
        )
        assertEquals(DayStatus.CLOSED, full.autoDayStatuses[1])
        assertEquals(0L, full.byExercise[1] ?: 0)
        assertEquals(30L, full.appliedByDay[2]?.get(1))
    }

    @Test
    fun `no plan excess with brackets is limited by brackets`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 100), // долг 100
                entry(2, 2, done = 100, planned = null, applied = listOf(10))
            )
        )
        assertEquals(90L, result.byExercise[1])
        assertEquals(10L, result.appliedByDay[2]?.get(1))
        assertEquals(DayStatus.OPEN, result.autoDayStatuses[1])
    }

    @Test
    fun `no plan excess beyond debt does not carry over to future deficit`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 10), // долг 10
                entry(2, 2, done = 100, planned = null), // applied 10, остаток 90 сгорает
                entry(3, 3, done = 0, planned = 20) // новый долг 20
            )
        )
        assertEquals(20L, result.byExercise[1])
        assertEquals(10L, result.appliedByDay[2]?.get(1))
        assertEquals(DayStatus.CLOSED, result.autoDayStatuses[1])
        assertEquals(DayStatus.OPEN, result.autoDayStatuses[3])
    }

    @Test
    fun `entry without done does not change debt`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 20),
                entry(2, 2, done = null, planned = 50)
            )
        )
        assertEquals(20L, result.byExercise[1])
    }

    @Test
    fun `debt is calculated independently per exercise`() {
        val result = useCase(
            listOf(
                entry(1, 1, exerciseId = 1, done = 0, planned = 10),
                entry(2, 1, exerciseId = 2, done = 0, planned = 20),
                entry(3, 2, exerciseId = 1, done = 5, planned = 20)
            )
        )
        assertEquals(25L, result.byExercise[1])
        assertEquals(20L, result.byExercise[2])
        assertEquals(45L, result.total)
    }

    @Test
    fun `entries are processed chronologically regardless of input order`() {
        val entries = listOf(
            entry(3, 3, done = 100, planned = 40, applied = listOf(30)),
            entry(2, 2, done = 0, planned = 50),
            entry(1, 1, done = 45, planned = 60)
        )

        // Хронологически: 15 -> 65 -> applied = min(30, 60, 65) = 30 => 35.
        val result = useCase(entries)
        assertEquals(35L, result.byExercise[1])
    }

    @Test
    fun `real example from notes`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 45, planned = 60), // 15
                entry(2, 2, done = 0, planned = 50), // 65
                entry(3, 3, done = 50, planned = 40, applied = listOf(10)), // 55
                entry(4, 4, done = 110, planned = 40, applied = listOf(55)) // 0
            )
        )
        assertEquals(0L, result.byExercise[1])
    }

    @Test
    fun `equal done and planned changes nothing`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 10, planned = 20),
                entry(2, 2, done = 40, planned = 40)
            )
        )
        assertEquals(10L, result.byExercise[1])
    }

    // ------------------------------------------------------- FIFO-статусы

    @Test
    fun `day with unmet plan gets open status`() {
        val result = useCase(listOf(entry(1, 1, done = 0, planned = 50)))

        assertEquals(DayStatus.OPEN, result.autoDayStatuses[1])
    }

    @Test
    fun `day with met plan has no auto status`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 40, planned = 40),
                entry(2, 2, done = 60, planned = 20)
            )
        )

        assertTrue(result.autoDayStatuses.isEmpty())
    }

    @Test
    fun `day is closed when its deficit is fully repaid`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 50),
                entry(2, 2, done = 100, planned = 40, applied = listOf(50))
            )
        )

        assertEquals(DayStatus.CLOSED, result.autoDayStatuses[1])
    }

    @Test
    fun `day stays open when its deficit is partially repaid`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 50),
                entry(2, 2, done = 100, planned = 40, applied = listOf(20))
            )
        )

        assertEquals(DayStatus.OPEN, result.autoDayStatuses[1])
    }

    @Test
    fun `repayment closes oldest deficits first`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 30),
                entry(2, 2, done = 0, planned = 20),
                entry(3, 3, done = 100, planned = 40, applied = listOf(40))
            )
        )

        assertEquals(DayStatus.CLOSED, result.autoDayStatuses[1])
        assertEquals(DayStatus.OPEN, result.autoDayStatuses[2])
        assertEquals(10L, result.byExercise[1])
    }

    @Test
    fun `day with several exercises is open while any deficit remains`() {
        val result = useCase(
            listOf(
                entry(1, 1, exerciseId = 1, done = 0, planned = 10),
                entry(2, 1, exerciseId = 2, done = 0, planned = 20),
                entry(3, 2, exerciseId = 1, done = 100, planned = 90, applied = listOf(10))
            )
        )

        assertEquals(DayStatus.OPEN, result.autoDayStatuses[1])
    }

    @Test
    fun `history contains deficit and repayment events`() {
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = 30, rawLine = "0/30"),
                entry(2, 2, done = 130, planned = 90, applied = listOf(30), rawLine = "130/90 (30)")
            )
        )

        val events = result.history[1].orEmpty()
        assertEquals(2, events.size)
        assertEquals(DebtEventKind.DEFICIT, events[0].kind)
        assertEquals(30L, events[0].amount)
        assertEquals(DebtEventKind.REPAYMENT, events[1].kind)
        assertEquals(30L, events[1].amount)
        assertEquals(listOf(1L), events[1].closedDayEpochDays)
    }

    // ------------------------------------------------------ понедельный режим

    @Test
    fun `weekly mode burns previous week debt`() {
        val monday1 = LocalDate.of(2026, 1, 5)
        val monday2 = LocalDate.of(2026, 1, 12)
        val entries = listOf(
            entry(1, monday1.toEpochDay(), done = 0, planned = 30),
            entry(2, monday2.toEpochDay(), done = 0, planned = 10),
            entry(3, monday2.plusDays(1).toEpochDay(), done = 100, planned = 40)
        )

        val weekly = useCase(entries, DebtMode.WEEKLY, until = monday2.plusDays(1))
        assertEquals(0L, weekly.byExercise[1])
        assertEquals(DayStatus.OPEN, weekly.autoDayStatuses[monday1.toEpochDay()])
        assertEquals(DayStatus.CLOSED, weekly.autoDayStatuses[monday2.toEpochDay()])

        val allTime = useCase(entries)
        assertEquals(DayStatus.CLOSED, allTime.autoDayStatuses[monday1.toEpochDay()])
    }

    @Test
    fun `weekly mode returns only current week debt`() {
        val monday1 = LocalDate.of(2026, 1, 5)
        val monday2 = LocalDate.of(2026, 1, 12)
        val entries = listOf(entry(1, monday1.toEpochDay(), done = 0, planned = 50))

        val weekly = useCase(entries, DebtMode.WEEKLY, until = monday2)
        assertEquals(0L, weekly.byExercise[1] ?: 0)
        assertEquals(DayStatus.OPEN, weekly.autoDayStatuses[monday1.toEpochDay()])

        val allTime = useCase(entries)
        assertEquals(50L, allTime.byExercise[1])
    }

    @Test
    fun `weekly mode respects until inside current week`() {
        val monday = LocalDate.of(2026, 1, 5)
        val entries = listOf(
            entry(1, monday.toEpochDay(), done = 0, planned = 20),
            entry(2, monday.plusDays(2).toEpochDay(), done = 100, planned = 40)
        )

        val untilTuesday = useCase(entries, DebtMode.WEEKLY, until = monday.plusDays(1))
        assertEquals(20L, untilTuesday.byExercise[1])

        val untilWednesday = useCase(entries, DebtMode.WEEKLY, until = monday.plusDays(2))
        assertEquals(0L, untilWednesday.byExercise[1])
    }

    @Test
    fun `weekly mode does not carry sunday deficit into monday`() {
        val sunday = LocalDate.of(2026, 1, 11)
        val monday = LocalDate.of(2026, 1, 12)
        val entries = listOf(
            entry(1, sunday.toEpochDay(), done = 0, planned = 10),
            entry(2, monday.toEpochDay(), done = 100, planned = 40)
        )

        val weekly = useCase(entries, DebtMode.WEEKLY, until = monday)
        assertEquals(0L, weekly.byExercise[1])
        assertEquals(DayStatus.OPEN, weekly.autoDayStatuses[sunday.toEpochDay()])
    }

    @Test
    fun `weekly mode keeps new year week together`() {
        val monday = LocalDate.of(2026, 12, 28)
        val thursday = LocalDate.of(2026, 12, 31)
        val friday = LocalDate.of(2027, 1, 1)
        val sunday = LocalDate.of(2027, 1, 3)
        val nextMonday = LocalDate.of(2027, 1, 4)
        val entries = listOf(
            entry(1, monday.toEpochDay(), done = 0, planned = 30),
            entry(2, friday.toEpochDay(), done = 10, planned = null)
        )

        // 28.12.2026 - 03.01.2027 — одна календарная неделя.
        val onDec31 = useCase(entries, DebtMode.WEEKLY, until = thursday)
        assertEquals(30L, onDec31.byExercise[1])

        val onJan1 = useCase(entries, DebtMode.WEEKLY, until = friday)
        assertEquals(20L, onJan1.byExercise[1])
        assertEquals(10L, onJan1.appliedByDay[friday.toEpochDay()]?.get(1))

        val onSunday = useCase(entries, DebtMode.WEEKLY, until = sunday)
        assertEquals(20L, onSunday.byExercise[1])
        assertEquals(DayStatus.OPEN, onSunday.autoDayStatuses[monday.toEpochDay()])

        // С понедельника 04.01.2027 долг прошлой недели сгорает.
        val nextWeek = useCase(entries, DebtMode.WEEKLY, until = nextMonday)
        assertEquals(0L, nextWeek.byExercise[1] ?: 0L)
    }

    @Test
    fun `weekly status can be closed before sunday`() {
        val monday = LocalDate.of(2026, 1, 5)
        val entries = listOf(
            entry(1, monday.toEpochDay(), done = 0, planned = 30),
            entry(2, monday.plusDays(1).toEpochDay(), done = 100, planned = 40)
        )

        val weekly = useCase(entries, DebtMode.WEEKLY, until = monday.plusDays(1))
        assertEquals(DayStatus.CLOSED, weekly.autoDayStatuses[monday.toEpochDay()])
    }

    @Test
    fun `weekly mode no plan progress repays debt inside same week`() {
        val monday = LocalDate.of(2026, 1, 5)
        val tuesday = monday.plusDays(1)
        val deficit = entry(1, monday.toEpochDay(), done = 0, planned = 30)

        val partial = useCase(
            listOf(deficit, entry(2, tuesday.toEpochDay(), done = 20, planned = null)),
            DebtMode.WEEKLY,
            until = tuesday
        )
        assertEquals(10L, partial.byExercise[1])
        assertEquals(20L, partial.appliedByDay[tuesday.toEpochDay()]?.get(1))
        assertEquals(DayStatus.OPEN, partial.autoDayStatuses[monday.toEpochDay()])

        val full = useCase(
            listOf(deficit, entry(2, tuesday.toEpochDay(), done = 30, planned = null)),
            DebtMode.WEEKLY,
            until = tuesday
        )
        assertEquals(0L, full.byExercise[1] ?: 0)
        assertEquals(30L, full.appliedByDay[tuesday.toEpochDay()]?.get(1))
        assertEquals(DayStatus.CLOSED, full.autoDayStatuses[monday.toEpochDay()])
    }

    @Test
    fun `weekly mode does not repay previous week debt on no plan day`() {
        val sunday = LocalDate.of(2026, 1, 11)
        val monday = sunday.plusDays(1)
        val weekly = useCase(
            listOf(
                entry(1, sunday.toEpochDay(), done = 0, planned = 10),
                entry(2, monday.toEpochDay(), done = 10, planned = null)
            ),
            DebtMode.WEEKLY,
            until = monday
        )

        assertEquals(0L, weekly.byExercise[1] ?: 0)
        assertEquals(null, weekly.appliedByDay[monday.toEpochDay()]?.get(1))
        assertEquals(DayStatus.OPEN, weekly.autoDayStatuses[sunday.toEpochDay()])
    }

    @Test
    fun `debt larger than Int max keeps exact millis`() {
        val big = 3_000_000_000L
        val result = useCase(
            listOf(
                entry(1, 1, done = 0, planned = big),
                entry(2, 2, done = 500_000_000L, planned = null)
            )
        )

        assertEquals(big - 500_000_000L, result.byExercise[1])
        assertEquals(big - 500_000_000L, result.total)
        assertEquals(500_000_000L, result.appliedByDay[2]?.get(1))
        assertEquals(DayStatus.OPEN, result.autoDayStatuses[1])
    }
}
