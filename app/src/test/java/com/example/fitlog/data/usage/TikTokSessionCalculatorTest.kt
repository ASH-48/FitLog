package com.example.fitlog.data.usage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokSessionCalculatorTest {

    private val windowStart = minutes(0)
    private val windowEnd = minutes(24 * 60)

    private fun minutes(value: Long): Long = value * 60_000L

    private fun event(
        minute: Long,
        kind: AppUsageEvent.Kind,
        packageName: String = "com.zhiliaoapp.musically",
        className: String = "MainActivity"
    ) = AppUsageEvent(
        timestampMillis = minutes(minute),
        packageName = packageName,
        className = className,
        kind = kind
    )

    private fun calculate(events: List<AppUsageEvent>): TikTokSessionStats =
        TikTokSessionCalculator.calculate(events, windowStart, windowEnd)

    @Test
    fun `simple session is counted`() {
        val result = calculate(
            listOf(
                event(10 * 60, AppUsageEvent.Kind.RESUMED),
                event(10 * 60 + 30, AppUsageEvent.Kind.PAUSED)
            )
        )
        assertEquals(minutes(30), result.foregroundMillis)
        assertEquals(1, result.sessionCount)
    }

    @Test
    fun `several sessions are summed`() {
        val result = calculate(
            listOf(
                event(9 * 60, AppUsageEvent.Kind.RESUMED),
                event(9 * 60 + 10, AppUsageEvent.Kind.PAUSED),
                event(20 * 60, AppUsageEvent.Kind.RESUMED),
                event(20 * 60 + 5, AppUsageEvent.Kind.PAUSED)
            )
        )
        assertEquals(minutes(15), result.foregroundMillis)
        assertEquals(2, result.sessionCount)
    }

    @Test
    fun `session crossing midnight is clipped to the day`() {
        val result = calculate(
            listOf(
                event(23 * 60 + 30, AppUsageEvent.Kind.RESUMED),
                event(24 * 60 + 30, AppUsageEvent.Kind.PAUSED)
            )
        )
        assertEquals(minutes(30), result.foregroundMillis)
    }

    @Test
    fun `session started before the day is clipped from midnight`() {
        val result = calculate(
            listOf(
                event(-60, AppUsageEvent.Kind.RESUMED),
                event(30, AppUsageEvent.Kind.PAUSED)
            )
        )
        assertEquals(minutes(30), result.foregroundMillis)
    }

    @Test
    fun `screen off closes the session`() {
        val result = calculate(
            listOf(
                event(10 * 60, AppUsageEvent.Kind.RESUMED),
                event(10 * 60 + 10, AppUsageEvent.Kind.SCREEN_OFF),
                event(10 * 60 + 30, AppUsageEvent.Kind.PAUSED)
            )
        )
        assertEquals(minutes(10), result.foregroundMillis)
    }

    @Test
    fun `switching screens inside tiktok keeps the session open`() {
        val result = calculate(
            listOf(
                event(10 * 60, AppUsageEvent.Kind.RESUMED, className = "FeedActivity"),
                event(10 * 60 + 5, AppUsageEvent.Kind.RESUMED, className = "ProfileActivity"),
                event(10 * 60 + 10, AppUsageEvent.Kind.PAUSED, className = "FeedActivity"),
                event(10 * 60 + 20, AppUsageEvent.Kind.PAUSED, className = "ProfileActivity")
            )
        )
        assertEquals(minutes(20), result.foregroundMillis)
        assertEquals(1, result.sessionCount)
    }

    @Test
    fun `duplicate resume for same screen does not restart session`() {
        val result = calculate(
            listOf(
                event(10 * 60, AppUsageEvent.Kind.RESUMED),
                event(10 * 60 + 5, AppUsageEvent.Kind.RESUMED),
                event(10 * 60 + 20, AppUsageEvent.Kind.PAUSED)
            )
        )
        assertEquals(minutes(20), result.foregroundMillis)
    }

    @Test
    fun `screen off then new session counts separately`() {
        val result = calculate(
            listOf(
                event(10 * 60, AppUsageEvent.Kind.RESUMED),
                event(10 * 60 + 10, AppUsageEvent.Kind.SCREEN_OFF),
                event(10 * 60 + 20, AppUsageEvent.Kind.RESUMED),
                event(10 * 60 + 30, AppUsageEvent.Kind.PAUSED)
            )
        )
        assertEquals(minutes(20), result.foregroundMillis)
        assertEquals(2, result.sessionCount)
    }

    @Test
    fun `other applications are ignored`() {
        val result = calculate(
            listOf(
                event(10 * 60, AppUsageEvent.Kind.RESUMED, packageName = "com.example.other"),
                event(10 * 60 + 30, AppUsageEvent.Kind.PAUSED, packageName = "com.example.other")
            )
        )
        assertEquals(0L, result.foregroundMillis)
    }

    @Test
    fun `pause without resume is ignored`() {
        val result = calculate(listOf(event(10 * 60, AppUsageEvent.Kind.PAUSED)))
        assertEquals(0L, result.foregroundMillis)
    }

    @Test
    fun `open session is closed at the end of the day`() {
        val result = calculate(listOf(event(23 * 60, AppUsageEvent.Kind.RESUMED)))
        assertEquals(minutes(60), result.foregroundMillis)
    }

    @Test
    fun `lite version is counted and reported`() {
        val result = calculate(
            listOf(
                event(
                    11 * 60,
                    AppUsageEvent.Kind.RESUMED,
                    packageName = "com.zhiliaoapp.musically.go"
                ),
                event(
                    11 * 60 + 5,
                    AppUsageEvent.Kind.PAUSED,
                    packageName = "com.zhiliaoapp.musically.go"
                )
            )
        )
        assertEquals(minutes(5), result.foregroundMillis)
        assertEquals(setOf("com.zhiliaoapp.musically.go"), result.packages)
    }

    @Test
    fun `tiktok packages are matched by substring`() {
        assertTrue(isTikTokPackage("com.zhiliaoapp.musically"))
        assertTrue(isTikTokPackage("com.zhiliaoapp.musically.go"))
        assertTrue(isTikTokPackage("com.ss.android.ugc.trill"))
        assertTrue(isTikTokPackage("com.example.tiktok.clone"))
        assertFalse(isTikTokPackage("com.example.other"))
    }
}
