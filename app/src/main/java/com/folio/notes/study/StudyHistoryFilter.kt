package com.folio.notes.study

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal enum class StudyHistoryType(val label: String, val kind: String?) {
    ALL("All", null),
    STUDY("Study", "study"),
    EXAM("Exam", "exam"),
    SAC("SAC", "sac"),
}

internal data class StudyHistoryPage(
    val entries: List<FocalStudyEntry>,
    val totalCount: Int,
    val totalStudyMinutes: Long,
    val days: List<StudyHistoryDay>,
)

internal fun focalFilterHistory(
    entries: List<FocalStudyEntry>,
    subjectNames: Map<String, String>,
    query: String = "",
    from: LocalDate? = null,
    to: LocalDate? = null,
    zone: ZoneId,
    limit: Int,
    type: StudyHistoryType = StudyHistoryType.ALL,
): StudyHistoryPage {
    val search = query.trim()
    val filtered = entries.filter { entry ->
        val date = Instant.ofEpochMilli(entry.endedAt).atZone(zone).toLocalDate()
        entry.completed && !entry.deleted && !focalIsCalendarPlaceholder(entry) &&
            (type.kind == null || entry.kind == type.kind) &&
            (search.isEmpty() || entry.title.contains(search, ignoreCase = true) ||
                focalSessionSubjects(entry).any { (subjectNames[it] ?: it).contains(search, ignoreCase = true) }) &&
            (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to))
    }.sortedByDescending { it.endedAt }
    val page = filtered.take(limit.coerceAtLeast(0))
    val totals = focalHistoryDays(filtered, zone).associate { it.date to it.studyMinutes }
    return StudyHistoryPage(
        entries = page,
        totalCount = filtered.size,
        totalStudyMinutes = totals.values.sum(),
        days = focalHistoryDays(page, zone).map { it.copy(studyMinutes = totals.getValue(it.date)) },
    )
}
