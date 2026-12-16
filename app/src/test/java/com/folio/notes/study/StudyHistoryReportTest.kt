package com.folio.notes.study

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyHistoryReportTest {
    private val zone = ZoneId.of("Australia/Melbourne")
    private val subjects = mapOf("eng" to "English", "chem" to "Chemistry")
    private val end = Instant.parse("2026-03-01T22:00:00Z").toEpochMilli()

    @Test fun emptyHistoryStillReportsScopeAndZeroTotals() {
        assertEquals(
            """
            Study History
            Query: Any
            From: Any
            To: Any
            Session type: All

            Total study time: 0 min
            Sessions: 0

            Study time by subject
            No study time.

            Entries
            No matching sessions.
            """.trimIndent(),
            report(emptyList()),
        )
    }

    @Test fun singleSubjectUsesActiveTimeAndPlainTextEntry() {
        val session = session("  Essay\npractice ", "eng", 65).copy(startedAt = end - 90 * 60_000L)
        val text = report(listOf(session))

        assertTrue(text.contains("Total study time: 1 h 5 min\nSessions: 1"))
        assertTrue(text.contains("Study time by subject\n- English: 1 h 5 min\n"))
        assertTrue(text.endsWith("- 2026-03-02 09:00 | Study | Essay practice | English | 1 h 5 min"))
    }

    @Test fun subjectBreakdownSplitsSwitchedSessionsAndExcludesTimedSittings() {
        val switches = focalSubjectSwitchesJson(listOf(
            FocalSubjectSwitch(end - 60 * 60_000L, "eng"),
            FocalSubjectSwitch(end - 35 * 60_000L, "chem"),
        ))
        val mixed = session("Revision", "chem", 60).copy(metadata = """{"subjectSwitches":$switches}""")
        val english = session("Essay", "eng", 15, end - 60 * 60_000L)
        val exam = session("Practice exam", "eng", 90, kind = "exam")
        val text = report(listOf(english, mixed, exam))

        assertTrue(text.contains("Total study time: 1 h 15 min\nSessions: 3"))
        assertTrue(text.contains("Study time by subject\n- English: 40 min\n- Chemistry: 35 min\n"))
        assertTrue(text.contains("| Study | Revision | English, Chemistry | 1 h\n"))
        assertTrue(text.contains("| Exam | Practice exam | English | 1 h 30 min\n"))
    }

    @Test fun copiesEveryMatchWithinTheLocalDateQueryAndTypeFilters() {
        val date = LocalDate.of(2026, 3, 2)
        val matching = List(21) { i -> session("Revision $i", "eng", 3, end + i * 60_000L) }
        val excluded = listOf(
            session("Wrong subject", "chem", 3),
            session("Wrong type", "eng", 3, kind = "sac"),
            session("Too early", "eng", 3, end - 24 * 60 * 60_000L),
            session("Too late", "eng", 3, end + 24 * 60 * 60_000L),
            session("Deleted", "eng", 3).copy(deleted = true),
        )
        val text = studyHistoryReport(matching + excluded, subjects, "  english  ", date, date, zone, StudyHistoryType.STUDY)

        assertTrue(text.contains("Query: english\nFrom: 2026-03-02\nTo: 2026-03-02\nSession type: Study\n"))
        assertTrue(text.contains("Total study time: 1 h 3 min\nSessions: 21"))
        val entries = text.substringAfter("\nEntries\n").lines()
        assertEquals(21, entries.size)
        assertTrue(entries.first().contains("| Revision 20 |"))
        assertTrue(entries.last().contains("| Revision 0 |"))
        excluded.forEach { assertFalse(text.contains(it.title)) }
    }

    @Test fun historyTotalKeepsItsPerSessionMinimumWithoutInflatingSubjectTime() {
        val short = session("Flashcards", "eng", 1).copy(startedAt = end - 10_000L, activeMillis = 10_000L)
        val text = report(listOf(short, short.copy(id = "second")))

        assertTrue(text.contains("Total study time: 2 min\nSessions: 2"))
        assertTrue(text.contains("Study time by subject\n- English: 0 min\n"))
    }

    @Test fun subjectTimeIsRoundedAfterCombiningShortSegmentsAcrossSessions() {
        val mixed = List(3) { i ->
            val sessionEnd = end - i * 120_000L
            val switches = focalSubjectSwitchesJson(listOf(
                FocalSubjectSwitch(sessionEnd - 60_000L, "eng"),
                FocalSubjectSwitch(sessionEnd - 40_000L, "chem"),
            ))
            session("Revision $i", "chem", 1, sessionEnd).copy(metadata = """{"subjectSwitches":$switches}""")
        }

        val text = report(mixed)

        assertTrue(text, text.contains("Study time by subject\n- Chemistry: 2 min\n- English: 1 min\n"))
    }

    private fun report(entries: List<FocalStudyEntry>): String =
        studyHistoryReport(entries, subjects, "", null, null, zone, StudyHistoryType.ALL)

    private fun session(title: String, subject: String, minutes: Long, endedAt: Long = end, kind: String = "study") =
        FocalStudyEntry(
            notebookId = null, title = title, subjectId = subject, kind = kind,
            startedAt = endedAt - minutes * 60_000L, endedAt = endedAt, activeMillis = minutes * 60_000L,
        )
}
