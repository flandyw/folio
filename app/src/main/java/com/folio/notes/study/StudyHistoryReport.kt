package com.folio.notes.study

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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

    val subjectMillis = mutableMapOf<String?, Long>()
    page.entries.filter { it.kind == "study" }.forEach { entry ->
        focalSubjectMillis(entry).forEach { (id, millis) ->
            subjectMillis[id] = (subjectMillis[id] ?: 0L) + millis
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
        if (subjectMillis.isEmpty()) add("No study time.")
        subjectMillis.entries.sortedWith(compareByDescending<Map.Entry<String?, Long>> { it.value }.thenBy { subjectName(it.key) })
            .forEach { (id, millis) -> add("- ${subjectName(id)}: ${formatStudyMinutes(studyRoundedMinutes(millis))}") }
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
