package com.folio.notes.progress

import java.time.LocalDate

internal enum class ExamCompletionFilter(val label: String) {
    ANY_TIME("Any time"),
    LAST_30_DAYS("Last 30 days"),
    LAST_90_DAYS("Last 90 days"),
    THIS_YEAR("This year");

    fun matches(date: LocalDate?, today: LocalDate): Boolean {
        if (date == null || date > today) return this == ANY_TIME
        return when (this) {
            ANY_TIME -> true
            LAST_30_DAYS -> date >= today.minusDays(29)
            LAST_90_DAYS -> date >= today.minusDays(89)
            THIS_YEAR -> date.year == today.year
        }
    }
}
