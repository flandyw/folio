package com.folio.notes.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressInsightsTest {
    private fun exam(id: String, subject: String, completedAt: String, score: Double, max: Double = 100.0) =
        LoggedExam(id, subject, "VCAA", "Exam", 2024, "Paper $id", completedAt, score, max, "{}")

    @Test fun officialDraftDoesNotOverrideAnEditedPaperName() {
        val resource = ExamResource("2024 Mathematical Methods Exam 1", "methods.pdf", "exam", 2024)
        val draft = OfficialExam(OfficialStudy("Mathematical Methods", "", listOf(resource)), resource).draft()
        assertEquals("Exam 1", draft.getString("paper"))
        assertFalse(draft.has("paperType"))
        val renamed = draft.put("paper", "Exam 2")
        val attempt = exam("1", "Mathematical Methods", "2026-03-01", 50.0, 80.0)
            .copy(paper = renamed.getString("paper"), originalJson = renamed.toString())
        assertEquals(PaperType.EXAM_2, attempt.paperType)
    }

    @Test fun oneAttemptHasNoChange() {
        val only = subjectBests(listOf(exam("a", "Methods", "2026-03-01", 72.0))).single()
        assertEquals("a", only.best.id)
        assertEquals("a", only.latest.id)
        assertEquals(1, only.attempts)
        assertNull(only.change)
    }

    @Test fun changeComparesTheLatestTwoAttemptsByDateNotListOrder() {
        val best = subjectBests(listOf(
            exam("late", "Methods", "2026-05-01", 60.0),
            exam("early", "Methods", "2026-03-01", 80.0),
            exam("mid", "Methods", "2026-04-01", 50.0),
        )).single()
        assertEquals("early", best.best.id)
        assertEquals("late", best.latest.id)
        assertEquals(10.0, best.change!!, 1e-9)
    }

    @Test fun mixedDateAndTimestampFormatsSortByDay() {
        val best = subjectBests(listOf(
            exam("b", "Chemistry", "2026-04-02T01:00:00Z", 30.0, 40.0),
            exam("a", "Chemistry", "2026-03-20", 20.0, 40.0),
        )).single()
        assertEquals("b", best.latest.id)
        assertEquals(25.0, best.change!!, 1e-9)
    }

    @Test fun aTiedBestKeepsTheFirstAttemptToReachIt() {
        val best = subjectBests(listOf(
            exam("second", "Physics", "2026-04-01", 45.0, 50.0),
            exam("first", "Physics", "2026-03-01", 90.0),
            exam("third", "Physics", "2026-05-01", 90.0),
        )).single()
        assertEquals("first", best.best.id)
        assertEquals(0.0, best.change!!, 1e-9)
    }

    @Test fun sameDayAttemptsFallBackToTimestampThenId() {
        val best = subjectBests(listOf(
            exam("z", "English", "2026-03-01", 70.0),
            exam("y", "English", "2026-03-01", 60.0),
        )).single()
        assertEquals("z", best.latest.id)
        assertEquals(10.0, best.change!!, 1e-9)
    }

    @Test fun subjectsAreListedAlphabetically() {
        val subjects = subjectBests(listOf(
            exam("1", "physics", "2026-03-01", 50.0),
            exam("2", "Biology", "2026-03-01", 50.0),
            exam("3", "Methods", "2026-03-01", 50.0),
        )).map { it.subject }
        assertEquals(listOf("Biology", "Methods", "physics"), subjects)
    }

    @Test fun reportUsesLocalCompletionDaysAndOrder() {
        val zone = java.util.TimeZone.getDefault()
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/Los_Angeles"))
        try {
            // 07:30 UTC on 2 March is 23:30 on 1 March in Los Angeles, the day before the date-only result.
            val html = progressReport(listOf(
                exam("legacy", "Physics <SL>", "2026-03-02T07:30:00Z", 50.0),
                exam("dated", "Chemistry", "2026-03-02", 60.0),
            ), emptyList(), null)
            assertTrue(html.contains("<td>Physics &lt;SL&gt;</td>"))
            assertTrue(html.contains("<td>2026-03-01</td>"))
            assertTrue(html.indexOf("Chemistry") < html.indexOf("Physics &lt;SL&gt;"))
            assertEquals(listOf("dated", "legacy"), listOf(exam("legacy", "P", "2026-03-02T07:30:00Z", 1.0), exam("dated", "P", "2026-03-02", 1.0))
                .sortedWith(completionOrder.reversed()).map { it.id })
        } finally { java.util.TimeZone.setDefault(zone) }
    }
}
