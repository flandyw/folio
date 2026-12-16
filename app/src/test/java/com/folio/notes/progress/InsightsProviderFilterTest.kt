package com.folio.notes.progress

import org.junit.Assert.assertEquals
import org.junit.Test

class InsightsProviderFilterTest {
    private val vcaaBiology = exam("1", "Biology", "VCAA", 78.0)
    private val neapBiology = exam("2", "Biology", "Neap", 61.0)
    private val neapChemistry = exam("3", "Chemistry", "Neap", 95.0)
    private val exams = listOf(vcaaBiology, neapBiology, neapChemistry)

    @Test fun insightsUseOnlyResultsMatchingBothFilters() {
        val filtered = filterInsightExams(exams, "Biology", "Neap")

        assertEquals(listOf(neapBiology), filtered)
        assertEquals(neapBiology, subjectBests(filtered).single().best)
        assertEquals(listOf(neapBiology, neapChemistry), filterInsightExams(exams, ALL_SUBJECTS, "Neap"))
    }

    @Test fun allProvidersRestoresResultsWithinTheSelectedSubject() {
        val filtered = filterInsightExams(exams, "Biology", ALL_PROVIDERS)

        assertEquals(listOf(vcaaBiology, neapBiology), filtered)
        assertEquals(vcaaBiology, subjectBests(filtered).single().best)
        assertEquals(exams, filterInsightExams(exams, ALL_SUBJECTS, ALL_PROVIDERS))
    }

    private fun exam(id: String, subject: String, provider: String, score: Double) =
        LoggedExam(id, subject, provider, "$subject practice exam", 2024, "Exam", "2024-11-01", score, 100.0, "{}")
}
