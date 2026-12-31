package com.example.fitlog.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StopwatchStoreCodecTest {

    @Test
    fun `stopwatches survive json round trip`() {
        val stored = listOf(
            StoredStopwatch(
                dayEpochDay = 20_000L,
                exerciseId = 8L,
                startedAtElapsedMillis = 1_500L,
                startedAtWallMillis = 1_700_000_000_000L,
                accumulatedMillis = 2_000L,
                creditedMillis = 2_000L
            ),
            StoredStopwatch(
                dayEpochDay = 20_001L,
                exerciseId = 9L,
                accumulatedMillis = 5_000L,
                creditedMillis = 1_000L
            )
        )

        val raw = encodeStopwatches(stored)

        assertEquals(stored, decodeStopwatches(raw))
    }

    @Test
    fun `empty or corrupted storage decodes safely`() {
        assertTrue(decodeStopwatches(null).isEmpty())
        assertTrue(decodeStopwatches("").isEmpty())
        assertTrue(decodeStopwatches("not json").isEmpty())
        assertTrue(decodeStopwatches("[]").isEmpty())
    }

    @Test
    fun `negative durations are ignored`() {
        val bad = encodeStopwatches(
            listOf(
                StoredStopwatch(1L, 1L, accumulatedMillis = -1L),
                StoredStopwatch(1L, 2L, creditedMillis = -5L),
                StoredStopwatch(1L, 3L, accumulatedMillis = 10L)
            )
        )

        val decoded = decodeStopwatches(bad)

        assertEquals(listOf(3L), decoded.map { it.exerciseId })
    }
}
