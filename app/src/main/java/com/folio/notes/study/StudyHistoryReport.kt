package com.folio.notes.study

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

internal fun studyHistoryReport(
    entries: List<FocalStudyEntry>,
    subjectNames: Map<String, String>,
    query: String,
    from: LocalDate?,
    to: LocalDate?,
    zone: ZoneId,
    type: StudyHistoryType,
): String {
    val page = focalFilterHistory(entries, subjectNames, query, from, to, zone, limit = Int.MAX_VALUE, type = type)
    fun subjectName(id: String?): String = id?.let { (subjectNames[it] ?: it).reportLine() }
        .orEmpty().ifEmpty { "No subject" }

    val subjectMinutes = mutableMapOf<String?, Long>()
    page.entries.filter { it.kind == "study" }.forEach { entry ->
        val minutes = focalHistoryMinutes(entry)
        val subjectMillis = focalSubjectMillis(entry).filterValues { it > 0L }
        val totalMillis = subjectMillis.values.sum()
        if (totalMillis == 0L) {
            subjectMinutes[entry.subjectId] = (subjectMinutes[entry.subjectId] ?: 0L) + minutes
        } else {
            var cumulativeMillis = 0L
            var allocatedMinutes = 0L
            subjectMillis.forEach { (id, millis) ->
                cumulativeMillis += millis
                val roundedMinutes = (minutes * (cumulativeMillis.toDouble() / totalMillis)).roundToLong()
                subjectMinutes[id] = (subjectMinutes[id] ?: 0L) + roundedMinutes - allocatedMinutes
                allocatedMinutes = roundedMinutes
            }
        }
    }
    val time = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm", Locale.ROOT).withZone(zone)
    return buildList {
        add("Study History")
        add("Query: ${query.reportLine().ifEmpty { "Any" }}")
        add("From: ${from ?: "Any"}")
        add("To: ${to ?: "Any"}")
        add("Session type: ${type.label}")
        add("")
        add("Total study time: ${formatStudyMinutes(page.totalStudyMinutes)}")
        add("Sessions: ${page.totalCount}")
        add("")
        add("Study time by subject")
        if (subjectMinutes.isEmpty()) add("No study time.")
        subjectMinutes.entries.sortedWith(compareByDescending<Map.Entry<String?, Long>> { it.value }.thenBy { subjectName(it.key) })
            .forEach { (id, minutes) -> add("- ${subjectName(id)}: ${formatStudyMinutes(minutes)}") }
        add("")
        add("Entries")
        if (page.entries.isEmpty()) add("No matching sessions.")
        page.entries.forEach { entry ->
            val title = entry.title.reportLine().ifEmpty { "Untitled session" }
            val subjects = focalSessionSubjects(entry, now = entry.endedAt).joinToString(", ") { subjectName(it) }.ifEmpty { "No subject" }
            val label = StudyHistoryType.entries.firstOrNull { it.kind == entry.kind }?.label ?: entry.kind
            add("- ${time.format(Instant.ofEpochMilli(entry.endedAt))} | $label | $title | $subjects | ${formatStudyMinutes(focalHistoryMinutes(entry))}")
        }
    }.joinToString("\n")
}

private val reportLineBreaks = Regex("\\R+")

private fun String.reportLine(): String = replace(reportLineBreaks, " ").trim()
