package com.example.fitlog.ui.today

import com.example.fitlog.domain.model.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodayTimeDisplayTest {

    @Test
    fun `paused stopwatch returns database progress as-is`() {
        assertEquals(
            11_000L,
            liveTimeDoneMillis(
                doneMillis = 11_000L,
                approachElapsedMillis = 6_820L,
                creditedMillis = 0L,
                stopwatchRunning = false
            )
        )
    }

    @Test
    fun `running stopwatch adds full approach delta when nothing credited yet`() {
        assertEquals(
            17_820L,
            liveTimeDoneMillis(
                doneMillis = 11_000L,
                approachElapsedMillis = 6_820L,
                creditedMillis = 0L,
                stopwatchRunning = true
            )
        )
    }

    @Test
    fun `running stopwatch adds only delta since last credited pause`() {
        assertEquals(
            22_820L,
            liveTimeDoneMillis(
                doneMillis = 17_820L,
                approachElapsedMillis = 11_820L,
                creditedMillis = 6_820L,
                stopwatchRunning = true
            )
        )
    }

    @Test
    fun `active delta never negative`() {
        assertEquals(
            11_000L,
            liveTimeDoneMillis(
                doneMillis = 11_000L,
                approachElapsedMillis = 1_000L,
                creditedMillis = 5_000L,
                stopwatchRunning = true
            )
        )
    }

    @Test
    fun `running progress text ticks live stopwatch with plan in exercise format`() {
        assertEquals(
            "00:17.82 / 00:20",
            timeProgressText(
                doneMillis = 17_820L,
                plannedMillis = 20_000L,
                timeFormat = TimeFormat.MINUTES_SECONDS,
                stopwatchRunning = true
            )
        )
        assertEquals(
            "00:17.82 / 00:20.000",
            timeProgressText(
                doneMillis = 17_820L,
                plannedMillis = 20_000L,
                timeFormat = TimeFormat.WITH_MILLIS,
                stopwatchRunning = true
            )
        )
    }

    @Test
    fun `running progress text without plan shows only live stopwatch`() {
        assertEquals(
            "00:17.82",
            timeProgressText(
                doneMillis = 17_820L,
                plannedMillis = null,
                timeFormat = TimeFormat.MINUTES_SECONDS,
                stopwatchRunning = true
            )
        )
    }

    @Test
    fun `paused progress text uses standard exercise format`() {
        assertEquals(
            "00:17 / 00:20",
            timeProgressText(
                doneMillis = 17_820L,
                plannedMillis = 20_000L,
                timeFormat = TimeFormat.MINUTES_SECONDS,
                stopwatchRunning = false
            )
        )
        assertEquals(
            "00:17.820 / 00:20.000",
            timeProgressText(
                doneMillis = 17_820L,
                plannedMillis = 20_000L,
                timeFormat = TimeFormat.WITH_MILLIS,
                stopwatchRunning = false
            )
        )
    }

    @Test
    fun `paused progress text without plan uses standard exercise format`() {
        assertEquals(
            "00:17",
            timeProgressText(
                doneMillis = 17_820L,
                plannedMillis = null,
                timeFormat = TimeFormat.MINUTES_SECONDS,
                stopwatchRunning = false
            )
        )
    }

    @Test
    fun `progress fraction is null without positive plan`() {
        assertNull(progressFraction(5_000L, null))
        assertNull(progressFraction(5_000L, 0L))
        assertNull(progressFraction(5_000L, -10L))
    }

    @Test
    fun `progress fraction reflects live total and is clamped to one`() {
        assertEquals(0.25f, progressFraction(5_000L, 20_000L)!!, 0f)
        assertEquals(0f, progressFraction(0L, 20_000L)!!, 0f)
        assertEquals(1f, progressFraction(25_000L, 20_000L)!!, 0f)
    }
}
