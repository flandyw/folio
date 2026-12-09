package com.folio.notes.planner

import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

internal data class TimetableWeekDay(val date: LocalDate, val cycleDay: Int?, val periods: List<Calendar.Period>)

internal fun JSONObject?.enabledTimetable(): JSONObject? = this?.takeIf { it.optBoolean("enabled", true) }

internal fun timetableWeekPreview(selected: LocalDate, timetable: JSONObject?): List<TimetableWeekDay> {
    val config = timetable.enabledTimetable() ?: return emptyList()
    val monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return List(7) { offset ->
        val date = monday.plusDays(offset.toLong())
        val school = Calendar.periodsOn(date, config)
        TimetableWeekDay(date, school?.first, school?.second.orEmpty())
    }
}

/** "28 Sep – 4 Oct 2026", with both years shown when the week crosses New Year. */
internal fun timetableWeekRange(week: List<TimetableWeekDay>): String {
    val first = week.firstOrNull()?.date ?: return ""
    val last = week.last().date
    val day = java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.getDefault())
    val full = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.getDefault())
    return "${first.format(if (first.year == last.year) day else full)} – ${last.format(full)}"
}
