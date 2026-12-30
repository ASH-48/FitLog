package com.example.fitlog.domain.model

import java.util.Locale
import kotlin.math.roundToLong

/**
 * Чистые функции для времени в миллисекундах: разложение/сборка
 * для трёх полей ввода и форматирование для экранов.
 */
object TimeFormatUtils {

    data class TimeParts(
        val minutes: Long,
        val seconds: Int,
        val millis: Int
    )

    /** Миллисекунды -> минуты, секунды (0..59), миллисекунды (0..999). */
    fun splitMillis(millis: Long): TimeParts {
        val safe = millis.coerceAtLeast(0L)
        val totalSeconds = safe / 1_000L
        return TimeParts(
            minutes = totalSeconds / 60L,
            seconds = (totalSeconds % 60L).toInt(),
            millis = (safe % 1_000L).toInt()
        )
    }

    /** Минуты/секунды/мс -> миллисекунды; недопустимые значения ограничиваются. */
    fun assembleMillis(minutes: Long, seconds: Int, millis: Int): Long =
        minutes.coerceAtLeast(0L) * 60_000L +
            seconds.coerceIn(0, 59) * 1_000L +
            millis.coerceIn(0, 999)

    /** Строки трёх полей -> миллисекунды; пустое поле = 0. */
    fun parseFields(minutes: String, seconds: String, millis: String): Long {
        val min = minutes.filter(Char::isDigit).toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val sec = seconds.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 59) ?: 0
        val ms = millis.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 999) ?: 0
        return assembleMillis(min, sec, ms)
    }

    fun fieldsEmpty(minutes: String, seconds: String, millis: String): Boolean =
        minutes.isBlank() && seconds.isBlank() && millis.isBlank()

    /** Значение для предзаполнения трёх полей; null -> все поля пустые. */
    fun fieldsFromMillis(millis: Long?): Triple<String, String, String> {
        if (millis == null) return Triple("", "", "")
        val parts = splitMillis(millis)
        return Triple(
            parts.minutes.toString(),
            parts.seconds.toString(),
            parts.millis.toString()
        )
    }

    /** Фильтр ввода одного поля: только цифры, ограничение длины и максимума. */
    fun sanitizePart(text: String, maxDigits: Int, maxValue: Int? = null): String {
        val digits = text.filter(Char::isDigit).take(maxDigits)
        if (digits.isEmpty()) return ""
        val value = digits.toLongOrNull() ?: return ""
        val clamped = if (maxValue != null) value.coerceAtMost(maxValue.toLong()) else value
        return clamped.toString()
    }

    /** Формат значения упражнения на экранах. */
    fun formatTime(millis: Long, format: TimeFormat): String {
        val safe = millis.coerceAtLeast(0L)
        val totalSeconds = safe / 1_000L
        return when (format) {
            TimeFormat.MINUTES_SECONDS -> {
                if (safe >= 3_600_000L) {
                    val hours = totalSeconds / 3_600L
                    val minutes = (totalSeconds % 3_600L) / 60L
                    val seconds = totalSeconds % 60L
                    String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
                } else {
                    val minutes = totalSeconds / 60L
                    val seconds = totalSeconds % 60L
                    String.format(Locale.US, "%02d:%02d", minutes, seconds)
                }
            }

            TimeFormat.WITH_MILLIS -> {
                val minutes = safe / 60_000L
                val seconds = (safe / 1_000L) % 60L
                val millisPart = safe % 1_000L
                String.format(Locale.US, "%02d:%02d.%03d", minutes, seconds, millisPart)
            }
        }
    }

    /** Циферблат секундомера: MM:SS.cc. */
    fun formatStopwatch(millis: Long): String {
        val safe = millis.coerceAtLeast(0L)
        val totalSeconds = safe / 1_000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val centis = (safe % 1_000L) / 10L
        return String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
    }

    /** Значение упражнения для текстового отчёта/заметки. */
    fun formatTimeToken(millis: Long, format: TimeFormat): String =
        formatTime(millis, format)

    /**
     * Число из заметки для TIME:
     *  - "MM:SS" / "H:MM:SS" с необязательными долями (.ммм);
     *  - обычное число — секунды (допускается дробное).
     */
    fun parseTimeTokenToMillis(token: String): Long? {
        val text = token.trim()
        if (text.isEmpty()) return null
        if (text.contains(':')) {
            val parts = text.split(':')
            if (parts.size !in 2..3) return null
            val lastRaw = parts.last().replace(',', '.')
            val lastParts = lastRaw.split('.')
            if (lastParts.size > 2) return null
            val secondsWhole = lastParts[0].toLongOrNull() ?: return null
            if (secondsWhole < 0) return null
            val fracRaw = lastParts.getOrNull(1).orEmpty()
            if (fracRaw.any { !it.isDigit() } || fracRaw.length > 3) return null
            val millisPart = when (fracRaw.length) {
                0 -> 0L
                1 -> fracRaw.toLong() * 100L
                2 -> fracRaw.toLong() * 10L
                else -> fracRaw.toLong()
            }
            val totalSeconds = when (parts.size) {
                2 -> {
                    if (secondsWhole !in 0..59) return null
                    val minutes = parts[0].toLongOrNull() ?: return null
                    if (minutes < 0) return null
                    minutes * 60L + secondsWhole
                }
                else -> {
                    if (secondsWhole !in 0..59) return null
                    val minutes = parts[1].toLongOrNull() ?: return null
                    if (minutes !in 0..59) return null
                    val hours = parts[0].toLongOrNull() ?: return null
                    if (hours < 0) return null
                    hours * 3_600L + minutes * 60L + secondsWhole
                }
            }
            return totalSeconds * 1_000L + millisPart
        }
        val value = text.replace(',', '.').toDoubleOrNull() ?: return null
        if (value < 0) return null
        return (value * 1_000.0).roundToLong()
    }
}
