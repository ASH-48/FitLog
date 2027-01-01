package com.example.fitlog.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.fitlog.domain.model.TimeFormat
import com.example.fitlog.domain.model.TimeFormatUtils

/** Максимум цифр в первом поле: минут или часов может быть больше 99. */
private const val FirstFieldMaxDigits = 4

/**
 * Состояние полей ввода времени.
 *
 * Трёхпольный режим «Мин : Сек : Мс»: [minutes] (всего минут) | [seconds] | [millis].
 * Режим «Час : Мин»: [hours] | [minuteOfHour] (0..59).
 * Режим «Час : Мин : Сек»: [hours] | [minuteOfHour] (0..59) | [seconds] (0..59).
 */
@Stable
class TimeFieldState(initialMillis: Long?) {
    var hours by mutableStateOf("")
    var minuteOfHour by mutableStateOf("")
    var minutes by mutableStateOf("")
    var seconds by mutableStateOf("")
    var millis by mutableStateOf("")

    init {
        setFromMillis(initialMillis)
    }

    fun setFromMillis(value: Long?) {
        val parts = TimeFormatUtils.fieldsFromMillis(value)
        val hms = TimeFormatUtils.hourMinuteSecondFieldsFromMillis(value)
        minutes = parts.first
        millis = parts.third
        hours = hms.first
        minuteOfHour = hms.second
        seconds = hms.third
    }

    fun clear() {
        hours = ""
        minuteOfHour = ""
        minutes = ""
        seconds = ""
        millis = ""
    }

    fun isBlank(): Boolean = TimeFormatUtils.fieldsEmpty(minutes, seconds, millis)

    fun isBlank(format: TimeFormat): Boolean = when (format) {
        TimeFormat.HOURS_MINUTES ->
            TimeFormatUtils.hourMinuteFieldsEmpty(hours, minuteOfHour)

        TimeFormat.HOURS_MINUTES_SECONDS ->
            TimeFormatUtils.hourMinuteSecondFieldsEmpty(hours, minuteOfHour, seconds)

        else -> isBlank()
    }

    fun toMillis(): Long = TimeFormatUtils.parseFields(minutes, seconds, millis)

    fun toMillis(format: TimeFormat): Long = when (format) {
        TimeFormat.HOURS_MINUTES ->
            TimeFormatUtils.parseHourMinuteFields(hours, minuteOfHour)

        TimeFormat.HOURS_MINUTES_SECONDS ->
            TimeFormatUtils.parseHourMinuteSecondFields(hours, minuteOfHour, seconds)

        else -> toMillis()
    }
}

@Composable
fun rememberTimeFieldState(initialMillis: Long?): TimeFieldState =
    remember { TimeFieldState(initialMillis) }

/**
 * Компактные поля времени.
 *
 * - [TimeFormat.HOURS_MINUTES] — два поля «Час» | «Мин» (0..59).
 * - [TimeFormat.HOURS_MINUTES_SECONDS] — три поля «Час» | «Мин» | «Сек» (0..59).
 * - остальные форматы — три поля «Мин» | «Сек» | «Мс».
 *
 * В первом поле можно ввести до 4 цифр (например, 120 минут).
 */
@Composable
fun TimeFieldsInput(
    state: TimeFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    firstFieldFocusRequester: FocusRequester? = null,
    format: TimeFormat = TimeFormat.MINUTES_SECONDS
) {
    when (format) {
        TimeFormat.HOURS_MINUTES -> HourMinuteFieldsInput(
            state = state,
            modifier = modifier,
            enabled = enabled,
            firstFieldFocusRequester = firstFieldFocusRequester
        )

        TimeFormat.HOURS_MINUTES_SECONDS -> HourMinuteSecondFieldsInput(
            state = state,
            modifier = modifier,
            enabled = enabled,
            firstFieldFocusRequester = firstFieldFocusRequester
        )

        else -> MinuteSecondMillisFieldsInput(
            state = state,
            modifier = modifier,
            enabled = enabled,
            firstFieldFocusRequester = firstFieldFocusRequester
        )
    }
}

/** Три поля «Мин» | «Сек» | «Мс». */
@Composable
private fun MinuteSecondMillisFieldsInput(
    state: TimeFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    firstFieldFocusRequester: FocusRequester? = null
) {
    val secondsFocus = remember { FocusRequester() }
    val millisFocus = remember { FocusRequester() }
    val numberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OutlinedTextField(
            value = state.minutes,
            onValueChange = { raw ->
                state.minutes = TimeFormatUtils.sanitizePart(
                    raw,
                    maxDigits = FirstFieldMaxDigits
                )
            },
            label = { Text("Мин") },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = numberKeyboard,
            modifier = Modifier
                .weight(1f)
                .then(
                    if (firstFieldFocusRequester != null) {
                        Modifier.focusRequester(firstFieldFocusRequester)
                    } else {
                        Modifier
                    }
                )
        )
        OutlinedTextField(
            value = state.seconds,
            onValueChange = { raw ->
                val previousLength = state.seconds.length
                val sanitized = TimeFormatUtils.sanitizePart(raw, maxDigits = 2, maxValue = 59)
                state.seconds = sanitized
                if (sanitized.length == 2 && previousLength < 2) {
                    millisFocus.requestFocus()
                }
            },
            label = { Text("Сек") },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = numberKeyboard,
            modifier = Modifier
                .weight(1f)
                .focusRequester(secondsFocus)
        )
        OutlinedTextField(
            value = state.millis,
            onValueChange = { raw ->
                state.millis = TimeFormatUtils.sanitizePart(raw, maxDigits = 3, maxValue = 999)
            },
            label = { Text("Мс") },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = numberKeyboard,
            modifier = Modifier
                .weight(1f)
                .focusRequester(millisFocus)
        )
    }
}

/** Два компактных поля «Час» | «Мин» для формата HOURS_MINUTES. */
@Composable
private fun HourMinuteFieldsInput(
    state: TimeFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    firstFieldFocusRequester: FocusRequester? = null
) {
    val numberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OutlinedTextField(
            value = state.hours,
            onValueChange = { raw ->
                state.hours = TimeFormatUtils.sanitizePart(
                    raw,
                    maxDigits = FirstFieldMaxDigits
                )
            },
            label = { Text("Час") },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = numberKeyboard,
            modifier = Modifier
                .weight(1f)
                .then(
                    if (firstFieldFocusRequester != null) {
                        Modifier.focusRequester(firstFieldFocusRequester)
                    } else {
                        Modifier
                    }
                )
        )
        OutlinedTextField(
            value = state.minuteOfHour,
            onValueChange = { raw ->
                state.minuteOfHour = TimeFormatUtils.sanitizePart(
                    raw,
                    maxDigits = 2,
                    maxValue = 59
                )
            },
            label = { Text("Мин") },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = numberKeyboard,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Три компактных поля «Час» | «Мин» | «Сек» для формата HOURS_MINUTES_SECONDS. */
@Composable
private fun HourMinuteSecondFieldsInput(
    state: TimeFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    firstFieldFocusRequester: FocusRequester? = null
) {
    val secondsFocus = remember { FocusRequester() }
    val numberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OutlinedTextField(
            value = state.hours,
            onValueChange = { raw ->
                state.hours = TimeFormatUtils.sanitizePart(
                    raw,
                    maxDigits = FirstFieldMaxDigits
                )
            },
            label = { Text("Час") },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = numberKeyboard,
            modifier = Modifier
                .weight(1f)
                .then(
                    if (firstFieldFocusRequester != null) {
                        Modifier.focusRequester(firstFieldFocusRequester)
                    } else {
                        Modifier
                    }
                )
        )
        OutlinedTextField(
            value = state.minuteOfHour,
            onValueChange = { raw ->
                val previousLength = state.minuteOfHour.length
                val sanitized = TimeFormatUtils.sanitizePart(
                    raw,
                    maxDigits = 2,
                    maxValue = 59
                )
                state.minuteOfHour = sanitized
                if (sanitized.length == 2 && previousLength < 2) {
                    secondsFocus.requestFocus()
                }
            },
            label = { Text("Мин") },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = numberKeyboard,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = state.seconds,
            onValueChange = { raw ->
                state.seconds = TimeFormatUtils.sanitizePart(
                    raw,
                    maxDigits = 2,
                    maxValue = 59
                )
            },
            label = { Text("Сек") },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = numberKeyboard,
            modifier = Modifier
                .weight(1f)
                .focusRequester(secondsFocus)
        )
    }
}
