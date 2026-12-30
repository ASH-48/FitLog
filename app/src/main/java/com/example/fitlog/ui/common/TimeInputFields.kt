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
import com.example.fitlog.domain.model.TimeFormatUtils

/** Состояние трёх полей ввода времени: Мин | Сек | Мс. */
@Stable
class TimeFieldState(initialMillis: Long?) {
    var minutes by mutableStateOf("")
    var seconds by mutableStateOf("")
    var millis by mutableStateOf("")

    init {
        setFromMillis(initialMillis)
    }

    fun setFromMillis(value: Long?) {
        val parts = TimeFormatUtils.fieldsFromMillis(value)
        minutes = parts.first
        seconds = parts.second
        millis = parts.third
    }

    fun clear() {
        minutes = ""
        seconds = ""
        millis = ""
    }

    fun isBlank(): Boolean = TimeFormatUtils.fieldsEmpty(minutes, seconds, millis)

    fun toMillis(): Long = TimeFormatUtils.parseFields(minutes, seconds, millis)
}

@Composable
fun rememberTimeFieldState(initialMillis: Long?): TimeFieldState =
    remember { TimeFieldState(initialMillis) }

/**
 * Три компактных поля Мин | Сек | Мс.
 * После ввода двух цифр в «Мин» фокус переходит на «Сек», затем на «Мс».
 */
@Composable
fun TimeFieldsInput(
    state: TimeFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minutesFocusRequester: FocusRequester? = null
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
                val previousLength = state.minutes.length
                val digits = raw.filter(Char::isDigit).take(3)
                state.minutes = TimeFormatUtils.sanitizePart(raw, maxDigits = 3)
                if (digits.length == 2 && previousLength < 2) {
                    secondsFocus.requestFocus()
                }
            },
            label = { Text("Мин") },
            singleLine = true,
            enabled = enabled,
            keyboardOptions = numberKeyboard,
            modifier = Modifier
                .weight(1f)
                .then(
                    if (minutesFocusRequester != null) {
                        Modifier.focusRequester(minutesFocusRequester)
                    } else {
                        Modifier
                    }
                )
        )
        OutlinedTextField(
            value = state.seconds,
            onValueChange = { raw ->
                val previousLength = state.seconds.length
                val digits = raw.filter(Char::isDigit).take(2)
                state.seconds = TimeFormatUtils.sanitizePart(raw, maxDigits = 2, maxValue = 59)
                if (digits.length == 2 && previousLength < 2) {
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
