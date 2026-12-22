package com.example.fitlog.domain.model

import java.time.LocalDate

/** День тренировок в том виде, в котором он нужен UI. */
data class DayRecord(
    val epochDay: Long,
    val date: LocalDate,
    val note: String?,
    val status: DayStatus,
    val isManualStatus: Boolean,
    val ambiguousDate: Boolean
)
