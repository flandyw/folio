package com.folio.notes.planner

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TimetableWeekPreviewTest {
    private val selected = LocalDate.of(2026, 10, 1)

    private fun config() = JSONObject("""{
        "day1Starts":"2026-09-28",
        "cycleLength":3,
        "entries":[{"dayLabel":1,"periods":[
            {"period":"P2","subject":"Chemistry","location":"Lab","startTime":"10:00","endTime":"11:00"},
            {"period":"P1","subject":"Methods","location":"A1","startTime":"09:00","endTime":"10:00"}
        ]}],
        "holidays":[{"startDate":"2026-09-30","endDate":"2026-09-30"}]
    }""")

    @Test fun weekRunsMondayToSundayAcrossMonthBoundary() {
        val timetable = config()
        val dates = listOf("2026-09-28", "2026-09-29", "2026-09-30", "2026-10-01",
            "2026-10-02", "2026-10-03", "2026-10-04").map(LocalDate::parse)

        dates.forEach { date ->
            assertEquals(dates, timetableWeekPreview(date, timetable).map { it.date })
        }
    }

    @Test fun holidayDoesNotAdvanceCycleAndPeriodsRemainChronological() {
        val timetable = config()
        val before = timetable.toString()
        val week = timetableWeekPreview(selected, timetable)

        assertEquals(listOf(1, 2, null, 3, 1, null, null), week.map { it.cycleDay })
        assertTrue(week[2].periods.isEmpty())
        val rollover = week[4]
        assertEquals(listOf("Methods", "Chemistry"), rollover.periods.map { it.subject })
        assertEquals(listOf("09:00", "10:00"), rollover.periods.map { it.start })
        assertEquals(listOf("10:00", "11:00"), rollover.periods.map { it.end })
        assertEquals(listOf("A1", "Lab"), rollover.periods.map { it.location })
        assertEquals(before, timetable.toString())
    }

    @Test fun weekendToggleChangesCycleDaysAndClasses() {
        val timetable = config()
        val weekendsOff = timetableWeekPreview(selected, timetable).takeLast(2)
        assertTrue(weekendsOff.all { it.cycleDay == null && it.periods.isEmpty() })
        val weekendsOn = timetableWeekPreview(selected, timetable.put("weekendTimetables", true))
        assertEquals(listOf(2, 3), weekendsOn.takeLast(2).map { it.cycleDay })
        val nextMonday = timetableWeekPreview(selected.plusWeeks(1), timetable).first()
        assertEquals(1, nextMonday.cycleDay)
        assertEquals(listOf("Methods", "Chemistry"), nextMonday.periods.map { it.subject })
        val nextMondayWithoutWeekends = timetableWeekPreview(selected.plusWeeks(1), timetable.put("weekendTimetables", false)).first()
        assertEquals(2, nextMondayWithoutWeekends.cycleDay)
        assertTrue(nextMondayWithoutWeekends.periods.isEmpty())
    }

    @Test fun missingOrDisabledTimetableProducesNoPreview() {
        assertTrue(timetableWeekPreview(selected, null).isEmpty())
        assertTrue(timetableWeekPreview(selected, config().put("enabled", false)).isEmpty())
    }

    @Test fun emptyClassDaysStillAppearWithTheirCycleDayWhenApplicable() {
        val timetable = config().put("day1Starts", selected.toString()).apply { remove("entries") }
        val week = timetableWeekPreview(selected, timetable)

        assertEquals(7, week.size)
        assertTrue(week.all { it.periods.isEmpty() })
        assertNull(week.first().cycleDay)
        assertEquals(1, week.single { it.date == selected }.cycleDay)
    }

    @Test fun steppingWeeksCrossesNewYearAndKeepsNoClassDays() {
        val timetable = config()
        val week = timetableWeekPreview(LocalDate.of(2026, 12, 31), timetable)
        assertEquals(LocalDate.of(2026, 12, 28), week.first().date)
        assertEquals(LocalDate.of(2027, 1, 3), week.last().date)
        assertEquals(7, week.size)
        assertTrue(week.takeLast(2).all { it.periods.isEmpty() })
        val next = timetableWeekPreview(LocalDate.of(2026, 12, 31).plusWeeks(1), timetable)
        assertEquals(LocalDate.of(2027, 1, 4), next.first().date)
        val previous = timetableWeekPreview(LocalDate.of(2027, 1, 4).minusWeeks(1), timetable)
        assertEquals(week.map { it.date }, previous.map { it.date })
        val locale = java.util.Locale.getDefault()
        java.util.Locale.setDefault(java.util.Locale.UK)
        try {
            assertEquals("28 Dec 2026 – 3 Jan 2027", timetableWeekRange(week))
            assertEquals("4 Jan – 10 Jan 2027", timetableWeekRange(next))
            assertEquals("", timetableWeekRange(emptyList()))
        } finally { java.util.Locale.setDefault(locale) }
    }
}
