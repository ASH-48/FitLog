package com.example.fitlog.ui.common

/** Оставляет в поле возраста только цифры (до трёх знаков). */
fun sanitizeAgeInput(input: String): String = input.filter(Char::isDigit).take(3)

/** Возраст из текстового поля: пусто или вне диапазона 1..120 → null. */
fun parseProfileAge(input: String): Int? =
    input.filter(Char::isDigit).toIntOrNull()?.takeIf { it in 1..120 }

fun profileAgeLabel(age: Int?): String =
    age?.let { "Возраст: $it" } ?: "Возраст не указан"
