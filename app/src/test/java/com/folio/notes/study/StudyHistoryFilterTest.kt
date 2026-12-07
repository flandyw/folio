package com.folio.notes.study

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StudyHistoryFilterTest {
    private val zone = ZoneId.of("Australia/Melbourne")
    private val day = LocalDate.of(2026, 10, 4)
    private fun entry(title: String, date: LocalDate = day, minutes: Long = 10) = FocalStudyEntry(
        notebookId = null, title = title, subjectId = "maths", kind = "study",
        startedAt = date.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        endedAt = date.atStartOfDay(zone).toInstant().toEpochMilli(), activeMillis = minutes * 60_000)
    private fun filter(entries: List<FocalStudyEntry>, query: String = "", from: LocalDate? = null,
                       to: LocalDate? = null, limit: Int = 20, type: StudyHistoryType = StudyHistoryType.ALL) = focalFilterHistory(
        entries, mapOf("maths" to "Mathematics"), query, from, to, zone, limit, type)

    @Test fun searchesTitleAndSubjectIgnoringCaseAndWhitespace() {
        val entries = listOf(entry("Algebra"), entry("Reading").copy(subjectId = null))
        assertEquals(listOf("Algebra"), filter(entries, " ALG ").entries.map { it.title })
        assertEquals(listOf("Algebra"), filter(entries, "mAtHeMaTiCs").entries.map { it.title })
        assertEquals(2, filter(entries, "  ").totalCount)
        assertEquals(0, filter(entries, "unknown").totalCount)
        assertEquals(10L, filter(entries, " ALG ").totalStudyMinutes)
        assertEquals(10L, filter(entries, "mAtHeMaTiCs").totalStudyMinutes)
        assertEquals(20L, filter(entries, "  ").totalStudyMinutes)
    }

    @Test fun boundsAreInclusiveAndUseCompletionDateInLocalZone() {
        val entries = listOf(entry("before", day.minusDays(1)), entry("on"), entry("after", day.plusDays(1)))
        assertEquals(listOf("on"), filter(entries, from = day, to = day).entries.map { it.title })
        assertEquals(2, filter(entries, from = day).totalCount)
        assertEquals(2, filter(entries, to = day).totalCount)
        assertEquals(0, filter(entries, from = day.plusDays(1), to = day).totalCount)
        val late = entry("late").copy(endedAt = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1)
        assertEquals(1, filter(listOf(late), from = day, to = day).totalCount)
        assertEquals(10L, filter(entries, from = day, to = day).totalStudyMinutes)
        assertEquals(20L, filter(entries, from = day).totalStudyMinutes)
        assertEquals(20L, filter(entries, to = day).totalStudyMinutes)
    }

    @Test fun searchesEverySubjectCoveredByASession() {
        val original = entry("Revision")
        val session = original.copy(subjectId = "eng",
            intervals = listOf(FocalStudyInterval(original.startedAt, original.endedAt)), metadata = """
            {"subjectSwitches":[
                {"at":"2026-10-02T14:00:00Z","subjectId":"maths"},
                {"at":"2026-10-03T02:00:00Z","subjectId":"eng"}
            ]}
        """.trimIndent())
        val subjects = mapOf("maths" to "Mathematics", "eng" to "English")

        for (query in listOf("Mathematics", "English")) {
            val result = focalFilterHistory(listOf(session), subjects, query, zone = zone, limit = 20)
            assertEquals(listOf(session), result.entries)
            assertEquals(1, result.totalCount)
        }
    }

    @Test fun filtersBeforePaginationAndTotalsCoverAllMatchesNotJustPage() {
        val entries = listOf(entry("other", day.plusDays(1))) + (1..25).map { entry("match $it", minutes = 2) }
        val first = filter(entries, "match", limit = 20)
        assertEquals(20, first.entries.size)
        assertEquals(25, first.totalCount)
        assertEquals(50L, first.days.single().studyMinutes)
        assertEquals(25, filter(entries, "match", limit = 40).entries.size)
        assertEquals(0, filter(entries, "missing").days.size)
        assertEquals(0, filter(emptyList()).totalCount)
        assertTrue(filter(entries, limit = -1).entries.isEmpty())
    }

    @Test fun excludesUnfinishedDeletedAndExamTimeFromStudyTotals() {
        val done = entry("done")
        val result = filter(listOf(done, done.copy(completed = false), done.copy(deleted = true),
            entry("exam").copy(kind = "exam")))
        assertEquals(2, result.totalCount)
        assertEquals(10L, result.days.single().studyMinutes)
        assertEquals(10L, result.totalStudyMinutes)
        assertEquals(0L, filter(listOf(entry("exam").copy(kind = "exam"))).totalStudyMinutes)
    }

    @Test fun totalStudyMinutesIncludesDaysNotOnTheCurrentPage() {
        val entries = (1..25).map { entry("Revision $it", minutes = 2) } +
            entry("Revision yesterday", day.minusDays(1), minutes = 15)
        val first = filter(entries, "revision", limit = 20)
        val full = filter(entries, "revision", limit = 40)
        val noPage = filter(entries, "revision", limit = 0)
        assertEquals(listOf(day), first.days.map { it.date })
        assertEquals(26, full.entries.size)
        assertTrue(noPage.entries.isEmpty())
        assertEquals(65L, first.totalStudyMinutes)
        assertEquals(first.totalStudyMinutes, full.totalStudyMinutes)
        assertEquals(first.totalStudyMinutes, noPage.totalStudyMinutes)
    }

    @Test fun totalStudyMinutesIsZeroWhenNothingMatches() {
        assertEquals(0L, filter(listOf(entry("Reading")), "missing").totalStudyMinutes)
        assertEquals(0L, filter(emptyList()).totalStudyMinutes)
    }

    @Test fun importedCalendarBlocksDoNotCountAsSessionsOrStudyTime() {
        val calendarBlock = entry("Calendar block", minutes = 40).copy(
            remotePayload = """{"integrations":{"notion":{"kind":"event"}}}""",
        )
        val result = filter(listOf(entry("Revision"), calendarBlock))
        assertEquals(1, result.totalCount)
        assertEquals(10L, result.totalStudyMinutes)
    }

    @Test fun typeCombinesWithSearchDatesAndEligibility() {
        val study = entry("Revision")
        val exam = entry("Practice paper", minutes = 60).copy(kind = "exam")
        val sac = entry("Assessment", minutes = 45).copy(kind = "sac")
        val other = entry("Other").copy(kind = "other")
        val entries = listOf(study, exam, sac, other,
            exam.copy(title = "Wrong subject", subjectId = null),
            entry("Wrong date", day.plusDays(1)).copy(kind = "exam"),
            exam.copy(deleted = true), sac.copy(completed = false))
        val expected = mapOf(
            StudyHistoryType.ALL to listOf(study, exam, sac, other),
            StudyHistoryType.STUDY to listOf(study),
            StudyHistoryType.EXAM to listOf(exam),
            StudyHistoryType.SAC to listOf(sac),
        )
        expected.forEach { (type, matches) ->
            val result = filter(entries, "mathematics", from = day, to = day, type = type)
            val minutes = if (study in matches) 10L else 0L
            assertEquals(matches, result.entries)
            assertEquals(matches.size, result.totalCount)
            assertEquals(matches, result.days.single().entries)
            assertEquals(minutes, result.days.single().studyMinutes)
            assertEquals(minutes, result.totalStudyMinutes)
        }
    }

    @Test fun typeFiltersBeforePaginationAndStudyTotals() {
        val study = (1..25).map { entry("Revision $it", minutes = 2) }
        val exam = entry("Newer exam", day.plusDays(1)).copy(kind = "exam")
        val sameDaySac = entry("Same day SAC").copy(kind = "sac", endedAt = study.first().endedAt + 1)
        val result = filter(study + exam + sameDaySac, type = StudyHistoryType.STUDY)
        assertEquals(25, result.totalCount)
        assertEquals(study.take(20), result.entries)
        assertEquals(50L, result.days.single().studyMinutes)
        assertEquals(50L, result.totalStudyMinutes)
    }
}
