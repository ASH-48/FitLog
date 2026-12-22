package com.example.fitlog.domain.usecase

/**
 * Штрафные повторения за время в TikTok.
 *
 * raw = минуты × повторов_в_час / 60 (округление вниз),
 * затем результат округляется ВВЕРХ до кратного 5:
 * 101 мин при 10/час -> raw 16 -> 20.
 */
class CalculateTikTokPenaltyUseCase {

    operator fun invoke(minutes: Long, repsPerHour: Int): Int {
        if (minutes <= 0 || repsPerHour <= 0) return 0
        val rawPenalty = ((minutes * repsPerHour) / 60).toInt()
        if (rawPenalty <= 0) return 0
        return ((rawPenalty + 4) / 5) * 5
    }
}
