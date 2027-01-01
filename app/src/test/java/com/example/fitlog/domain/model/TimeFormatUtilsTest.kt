package com.example.fitlog.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimeFormatUtilsTest {

    @Test
    fun `split millis into minutes seconds millis`() {
        assertEquals(
            TimeFormatUtils.TimeParts(0, 0, 0),
            TimeFormatUtils.splitMillis(0L)
        )
        assertEquals(
            TimeFormatUtils.TimeParts(0, 59, 999),
            TimeFormatUtils.splitMillis(59_999L)
        )
        assertEquals(
            TimeFormatUtils.TimeParts(1, 0, 0),
            TimeFormatUtils.splitMillis(60_000L)
        )
        assertEquals(
            TimeFormatUtils.TimeParts(61, 1, 500),
            TimeFormatUtils.splitMillis(3_661_500L)
        )
    }

    @Test
    fun `assemble millis from parts`() {
        assertEquals(0L, TimeFormatUtils.assembleMillis(0, 0, 0))
        assertEquals(59_999L, TimeFormatUtils.assembleMillis(0, 59, 999))
        assertEquals(60_000L, TimeFormatUtils.assembleMillis(1, 0, 0))
        assertEquals(3_661_500L, TimeFormatUtils.assembleMillis(61, 1, 500))
    }

    @Test
    fun `seconds above 59 and millis above 999 are clamped`() {
        assertEquals(59_999L, TimeFormatUtils.assembleMillis(0, 75, 1500))
        assertEquals(59_999L, TimeFormatUtils.parseFields("", "75", "1500"))
    }

    @Test
    fun `parse three fields with empty values as zero`() {
        assertEquals(0L, TimeFormatUtils.parseFields("", "", ""))
        assertEquals(0L, TimeFormatUtils.parseFields("", "0", ""))
        assertEquals(90_250L, TimeFormatUtils.parseFields("1", "30", "250"))
        assertEquals(60_000L, TimeFormatUtils.parseFields("1", "", ""))
    }

    @Test
    fun `fields from millis round trip`() {
        assertEquals(Triple("0", "0", "0"), TimeFormatUtils.fieldsFromMillis(0L))
        assertEquals(Triple("0", "59", "999"), TimeFormatUtils.fieldsFromMillis(59_999L))
        assertEquals(Triple("1", "0", "0"), TimeFormatUtils.fieldsFromMillis(60_000L))
        assertEquals(Triple("61", "1", "500"), TimeFormatUtils.fieldsFromMillis(3_661_500L))
        assertEquals(Triple("", "", ""), TimeFormatUtils.fieldsFromMillis(null))
    }

    @Test
    fun `sanitize part keeps digits and respects limits`() {
        assertEquals("12", TimeFormatUtils.sanitizePart("12a", maxDigits = 2))
        assertEquals("59", TimeFormatUtils.sanitizePart("75", maxDigits = 2, maxValue = 59))
        assertEquals("999", TimeFormatUtils.sanitizePart("9999", maxDigits = 3, maxValue = 999))
        assertEquals("", TimeFormatUtils.sanitizePart("abc", maxDigits = 2))
        assertEquals("120", TimeFormatUtils.sanitizePart("120", maxDigits = 4))
        assertEquals("1234", TimeFormatUtils.sanitizePart("12345", maxDigits = 4))
    }

    @Test
    fun `format minutes seconds without rounding`() {
        assertEquals("00:00", TimeFormatUtils.formatTime(0L, TimeFormat.MINUTES_SECONDS))
        assertEquals("00:59", TimeFormatUtils.formatTime(59_999L, TimeFormat.MINUTES_SECONDS))
        assertEquals("01:00", TimeFormatUtils.formatTime(60_000L, TimeFormat.MINUTES_SECONDS))
        assertEquals("1:01:01", TimeFormatUtils.formatTime(3_661_500L, TimeFormat.MINUTES_SECONDS))
        assertEquals("1:00:00", TimeFormatUtils.formatTime(3_600_000L, TimeFormat.MINUTES_SECONDS))
    }

    @Test
    fun `format with millis`() {
        assertEquals("00:00.000", TimeFormatUtils.formatTime(0L, TimeFormat.WITH_MILLIS))
        assertEquals("00:59.999", TimeFormatUtils.formatTime(59_999L, TimeFormat.WITH_MILLIS))
        assertEquals("01:00.000", TimeFormatUtils.formatTime(60_000L, TimeFormat.WITH_MILLIS))
        assertEquals("61:01.500", TimeFormatUtils.formatTime(3_661_500L, TimeFormat.WITH_MILLIS))
        assertEquals(
            "61:01.500",
            TimeFormatUtils.formatTime(3_661_500L, TimeFormat.MINUTES_SECONDS_MILLIS)
        )
    }

    @Test
    fun `format hours and minutes drops seconds`() {
        assertEquals("00:00", TimeFormatUtils.formatTime(0L, TimeFormat.HOURS_MINUTES))
        assertEquals("00:01", TimeFormatUtils.formatTime(90_000L, TimeFormat.HOURS_MINUTES))
        assertEquals("01:39", TimeFormatUtils.formatTime(5_940_000L, TimeFormat.HOURS_MINUTES))
        assertEquals(
            "01:39",
            TimeFormatUtils.formatTime(5_999_999L, TimeFormat.HOURS_MINUTES)
        )
        assertEquals("25:00", TimeFormatUtils.formatTime(90_000_000L, TimeFormat.HOURS_MINUTES))
    }

    @Test
    fun `format hours minutes seconds always includes hours`() {
        assertEquals("0:01:30", TimeFormatUtils.formatTime(90_000L, TimeFormat.HOURS_MINUTES_SECONDS))
        assertEquals(
            "1:39:00",
            TimeFormatUtils.formatTime(5_940_000L, TimeFormat.HOURS_MINUTES_SECONDS)
        )
    }

    @Test
    fun `two field hour minute input round trips`() {
        assertEquals(5_940_000L, TimeFormatUtils.parseHourMinuteFields("1", "39"))
        assertEquals(0L, TimeFormatUtils.parseHourMinuteFields("", ""))
        assertEquals(59 * 60_000L, TimeFormatUtils.parseHourMinuteFields("0", "75"))
        assertEquals("1" to "39", TimeFormatUtils.hourMinuteFieldsFromMillis(5_940_000L))
        assertEquals("" to "", TimeFormatUtils.hourMinuteFieldsFromMillis(null))
        assertEquals(true, TimeFormatUtils.hourMinuteFieldsEmpty("", ""))
        assertEquals(false, TimeFormatUtils.hourMinuteFieldsEmpty("0", ""))
    }

    @Test
    fun `three field hour minute second input round trips`() {
        assertEquals(
            3_661_000L,
            TimeFormatUtils.parseHourMinuteSecondFields("1", "1", "1")
        )
        assertEquals(0L, TimeFormatUtils.parseHourMinuteSecondFields("", "", ""))
        assertEquals(
            3_599_000L,
            TimeFormatUtils.parseHourMinuteSecondFields("0", "75", "75")
        )
        assertEquals(
            120 * 3_600_000L,
            TimeFormatUtils.parseHourMinuteSecondFields("120", "", "")
        )
        assertEquals(
            Triple("1", "1", "1"),
            TimeFormatUtils.hourMinuteSecondFieldsFromMillis(3_661_500L)
        )
        assertEquals(
            Triple("25", "0", "0"),
            TimeFormatUtils.hourMinuteSecondFieldsFromMillis(90_000_000L)
        )
        assertEquals(
            Triple("", "", ""),
            TimeFormatUtils.hourMinuteSecondFieldsFromMillis(null)
        )
        assertEquals(
            true,
            TimeFormatUtils.hourMinuteSecondFieldsEmpty("", "", "")
        )
        assertEquals(
            false,
            TimeFormatUtils.hourMinuteSecondFieldsEmpty("0", "", "")
        )
    }

    @Test
    fun `parse token respects hours and minutes format`() {
        assertEquals(
            5_940_000L,
            TimeFormatUtils.parseTimeTokenToMillis("01:39", TimeFormat.HOURS_MINUTES)
        )
        // В обычном формате "01:39" — это минуты и секунды.
        assertEquals(99_000L, TimeFormatUtils.parseTimeTokenToMillis("01:39"))
        assertNull(TimeFormatUtils.parseTimeTokenToMillis("01:60", TimeFormat.HOURS_MINUTES))
        assertEquals(
            3_661_500L,
            TimeFormatUtils.parseTimeTokenToMillis("1:01:01.500", TimeFormat.HOURS_MINUTES)
        )
    }

    @Test
    fun `picker hides legacy millis duplicate and keeps four formats`() {
        assertEquals(
            listOf(
                TimeFormat.HOURS_MINUTES,
                TimeFormat.HOURS_MINUTES_SECONDS,
                TimeFormat.MINUTES_SECONDS,
                TimeFormat.MINUTES_SECONDS_MILLIS
            ),
            TimeFormat.pickerValues
        )
        assertEquals(TimeFormat.MINUTES_SECONDS_MILLIS, TimeFormat.forPicker(TimeFormat.WITH_MILLIS))
        assertEquals(
            "Часы : Мин (01:39)",
            TimeFormat.HOURS_MINUTES.title
        )
        assertEquals(
            "Часы : Мин : Сек (1:39:00)",
            TimeFormat.HOURS_MINUTES_SECONDS.title
        )
        assertEquals("Мин : Сек (01:45)", TimeFormat.MINUTES_SECONDS.title)
        assertEquals("Мин : Сек . Мс (01:45.320)", TimeFormat.MINUTES_SECONDS_MILLIS.title)
    }

    @Test
    fun `format stopwatch with centiseconds`() {
        assertEquals("00:00.00", TimeFormatUtils.formatStopwatch(0L))
        assertEquals("01:30.25", TimeFormatUtils.formatStopwatch(90_250L))
        assertEquals("61:01.50", TimeFormatUtils.formatStopwatch(3_661_500L))
    }

    @Test
    fun `parse time token`() {
        assertEquals(90_000L, TimeFormatUtils.parseTimeTokenToMillis("01:30"))
        assertEquals(90_250L, TimeFormatUtils.parseTimeTokenToMillis("01:30.250"))
        assertEquals(3_661_500L, TimeFormatUtils.parseTimeTokenToMillis("1:01:01.500"))
        assertEquals(90_000L, TimeFormatUtils.parseTimeTokenToMillis("90"))
        assertNull(TimeFormatUtils.parseTimeTokenToMillis("01:60"))
        assertNull(TimeFormatUtils.parseTimeTokenToMillis("abc"))
    }
}
