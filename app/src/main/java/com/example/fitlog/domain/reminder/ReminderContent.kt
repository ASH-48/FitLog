package com.example.fitlog.domain.reminder

/** Готовый текст уведомления. */
data class ReminderContent(
    val phrase: String,
    val planLine: String? = null
)

/**
 * Подставляет в мотивационную фразу реальные значения.
 *
 * {план} и {долг} заменяются, а если в фразе не было {план}, но план есть,
 * он добавляется второй строкой для BigTextStyle.
 */
object ReminderPhraseRenderer {

    fun render(phrase: String, planText: String?, debtText: String?): ReminderContent {
        val rendered = phrase
            .replace("{план}", planText ?: "нет плана")
            .replace("{долг}", debtText ?: "долга нет")

        val planLine = if (!phrase.contains("{план}") && planText != null) {
            "На сегодня: $planText"
        } else {
            null
        }

        return ReminderContent(phrase = rendered, planLine = planLine)
    }
}
