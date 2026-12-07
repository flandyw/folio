package com.folio.notes.progress

import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamCompletionFilterTest {
    private val today = LocalDate.of(2026, 1, 10)

    @Test fun last30DaysIncludesTodayAndThePrevious29Days() {
        val filter = ExamCompletionFilter.LAST_30_DAYS
        assertTrue(filter.matches(today, today))
        assertTrue(filter.matches(today.minusDays(29), today))
        assertFalse(filter.matches(today.minusDays(30), today))
    }

    @Test fun last90DaysIncludesTodayAndThePrevious89Days() {
        val filter = ExamCompletionFilter.LAST_90_DAYS
        assertTrue(filter.matches(today, today))
        assertTrue(filter.matches(today.minusDays(89), today))
        assertFalse(filter.matches(today.minusDays(90), today))
    }

    @Test fun thisYearStartsOnNewYearsDay() {
        val filter = ExamCompletionFilter.THIS_YEAR
        val newYear = LocalDate.of(2026, 1, 1)
        assertTrue(filter.matches(newYear, today))
        assertTrue(filter.matches(today, today))
        assertFalse(filter.matches(newYear.minusDays(1), today))
        assertTrue(filter.matches(newYear, newYear))
        assertFalse(filter.matches(newYear.plusDays(1), newYear))
    }

    @Test fun boundedFiltersExcludeFutureAndMissingDates() {
        for (filter in ExamCompletionFilter.entries.filterNot { it == ExamCompletionFilter.ANY_TIME }) {
            assertFalse(filter.label, filter.matches(today.plusDays(1), today))
            assertFalse(filter.label, filter.matches(null, today))
        }
    }

    @Test fun anyTimeDoesNotExcludeFutureOldOrMissingDates() {
        val filter = ExamCompletionFilter.ANY_TIME
        assertTrue(filter.matches(today.plusDays(1), today))
        assertTrue(filter.matches(today.minusYears(2), today))
        assertTrue(filter.matches(null, today))
    }
}
