package com.example.fitlog.domain.model

/** Режим учёта долгов. */
enum class DebtMode {
    /** За всё время: FIFO-очередь не сбрасывается. */
    ALL_TIME,

    /** Понедельный: долги сгорают в понедельник, статусы считаются внутри недели. */
    WEEKLY
}
