package com.example.fitlog.ui.today

import org.junit.Assert.assertEquals
import org.junit.Test

class StopwatchRestoreTest {

    @Test
    fun `paused stopwatch is restored as-is`() {
        val state = StopwatchState(accumulatedMillis = 12_000L, creditedMillis = 10_000L)

        val restored = restoreStopwatchState(
            state = state,
            nowElapsedMillis = 99_000L,
            nowWallMillis = 5_000_000L
        )

        assertEquals(state, restored)
    }

    @Test
    fun `running stopwatch keeps start on same boot`() {
        val state = StopwatchState(
            startedAtElapsedMillis = 1_000L,
            startedAtWallMillis = 1_700_000_000_000L,
            accumulatedMillis = 5_000L,
            creditedMillis = 2_000L
        )

        val restored = restoreStopwatchState(
            state = state,
            nowElapsedMillis = 4_000L,
            nowWallMillis = 1_700_000_003_000L
        )

        assertEquals(state, restored)
    }

    @Test
    fun `reboot fallback uses wall clock delta and re-anchors elapsed timer`() {
        val state = StopwatchState(
            startedAtElapsedMillis = 100_000L,
            startedAtWallMillis = 1_000_000L,
            accumulatedMillis = 5_000L,
            creditedMillis = 2_000L
        )

        val restored = restoreStopwatchState(
            state = state,
            nowElapsedMillis = 3_000L,
            nowWallMillis = 1_030_000L
        )

        // 5 c accumulated before start + 30 c by wall clock while app was killed.
        assertEquals(35_000L, restored.accumulatedMillis)
        assertEquals(3_000L, restored.startedAtElapsedMillis)
        assertEquals(1_030_000L, restored.startedAtWallMillis)
        assertEquals(2_000L, restored.creditedMillis)
    }

    @Test
    fun `reboot with higher uptime is detected by wall clock mismatch`() {
        val state = StopwatchState(
            startedAtElapsedMillis = 1_000L,
            startedAtWallMillis = 1_000_000L
        )

        val restored = restoreStopwatchState(
            state = state,
            nowElapsedMillis = 10_000L,
            nowWallMillis = 1_120_000L
        )

        assertEquals(120_000L, restored.accumulatedMillis)
        assertEquals(10_000L, restored.startedAtElapsedMillis)
        assertEquals(1_120_000L, restored.startedAtWallMillis)
    }

    @Test
    fun `running state without wall timestamp still restores`() {
        val state = StopwatchState(startedAtElapsedMillis = 5_000L, accumulatedMillis = 1_000L)

        val sameBoot = restoreStopwatchState(state, nowElapsedMillis = 8_000L, nowWallMillis = 1L)
        assertEquals(state, sameBoot)

        val afterReset = restoreStopwatchState(state, nowElapsedMillis = 2_000L, nowWallMillis = 1L)
        assertEquals(1_000L, afterReset.accumulatedMillis)
        assertEquals(2_000L, afterReset.startedAtElapsedMillis)
    }
}
