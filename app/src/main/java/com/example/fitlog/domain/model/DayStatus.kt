package com.example.fitlog.domain.model

/**
 * Ручной визуальный маркер дня:
 * CLOSED = ✅, OPEN = ⭕, NONE = без маркера.
 *
 * Маркер не участвует в расчёте долгов.
 */
enum class DayStatus {
    NONE,
    CLOSED,
    OPEN
}
