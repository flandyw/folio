package com.folio.notes.planner

import java.time.LocalDate
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarAgendaTextTest {
    private val day = LocalDate.parse("2026-12-18")

    @Test fun copiesClassesAndOpenItemsFromTheSelectedDay() {
        val plan = Calendar.dayPlan(day, Calendar.Sources(
            tasks = listOf(
                task("Read chapter 4"),
                task("Finished worksheet", status = "completed"),
                task("Overdue practice", date = day.minusDays(1)),
            ),
            events = listOf(Calendar.newEvent("Group project", "event", day, "10:30", "11:00", null, "")),
        ))
        val periods = listOf(Calendar.Period("Period 1", "Chemistry", "Lab", "09:00", "10:00"))

        assertEquals("""
            Agenda for 2026-12-18
            Class · 09:00–10:00 · Chemistry
            Task · Read chapter 4
            Event · 10:30 · Group project
        """.trimIndent(), calendarAgendaText(plan, periods))
    }

    @Test fun anEmptyDayOrADayWithOnlyDoneItemsHasNothingToCopy() {
        val empty = Calendar.dayPlan(day, Calendar.Sources())
        assertNull(calendarAgendaText(empty, emptyList()))

        val doneOnly = Calendar.dayPlan(day, Calendar.Sources(tasks = listOf(task("Finished worksheet", status = "completed"))))
        assertNull(calendarAgendaText(doneOnly, emptyList()))
    }

    @Test fun aDayWithOnlyClassesCanBeCopied() {
        val plan = Calendar.dayPlan(day, Calendar.Sources())
        val periods = listOf(Calendar.Period("Assembly", "", "Hall", "08:30", "09:00"))

        assertEquals("Agenda for 2026-12-18\nClass · 08:30–09:00 · Assembly", calendarAgendaText(plan, periods))
    }

    @Test fun skippedTasksAreNotCopiedAndDoNotEnableCopying() {
        val skipped = task("Skipped practice", status = "skipped")
        val skippedOnly = Calendar.dayPlan(day, Calendar.Sources(tasks = listOf(skipped)))
        val mixed = Calendar.dayPlan(day, Calendar.Sources(tasks = listOf(skipped, task("Read chapter 4"))))

        assertNull(calendarAgendaText(skippedOnly, emptyList()))
        assertEquals("Agenda for 2026-12-18\nTask · Read chapter 4", calendarAgendaText(mixed, emptyList()))
    }

    private fun task(title: String, status: String = "planned", date: LocalDate = day) =
        JSONObject().put("id", title).put("title", title).put("status", status).put("plannedFor", date.toString())
}
