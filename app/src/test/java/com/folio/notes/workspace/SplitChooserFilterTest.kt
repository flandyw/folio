package com.folio.notes.workspace

import com.folio.notes.exam.ExamTags
import com.folio.notes.exam.VceSubject
import com.folio.notes.model.NotePage
import com.folio.notes.model.Notebook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitChooserFilterTest {
    @Test fun pdfFilterUsesAnyPageWithAPdfIndex() {
        val pdf = Notebook(title = "Worksheet", pages = listOf(NotePage(), NotePage(pdfIndex = 0, loaded = false)))
        val plain = Notebook(title = "Not a PDF")

        val choices = SplitChooser.choices(listOf(plain, pdf), emptyList(), null,
            filter = SplitChooserFilter(pdfsOnly = true))

        assertEquals(listOf(pdf), choices.recent)
    }

    @Test fun subjectsUseDisplayLabelsAndOnlyEligibleNotebooks() {
        val physics = Notebook(title = "One", exam = ExamTags(subject = VceSubject.PHYSICS, subjectText = "Ignored"))
        val custom = Notebook(title = "Two", exam = ExamTags(subjectText = " Dance "), updated = 2)
        val duplicate = Notebook(title = "Three", exam = ExamTags(subjectText = "dance"), updated = 1)
        val unrelated = Notebook(title = "Four", exam = ExamTags(subjectText = "Dance History"))
        val music = Notebook(title = "Five", exam = ExamTags(subjectText = "Music"), musicScoreId = "score")
        val blank = Notebook(title = "Six", exam = ExamTags(subjectText = " "))
        val notes = listOf(physics, custom, duplicate, unrelated, music, blank)

        assertEquals(listOf("Dance", "Dance History", "Physics"), SplitChooser.subjects(notes))
        assertEquals(listOf(physics), SplitChooser.choices(notes, emptyList(), null,
            filter = SplitChooserFilter(subject = "Physics")).recent)
        assertEquals(listOf(custom, duplicate), SplitChooser.choices(notes, emptyList(), null,
            filter = SplitChooserFilter(subject = "DANCE")).recent)
    }

    @Test fun subjectsWithTurkishDottedIShareOneChipAndMatchEitherCase() {
        val lower = Notebook(title = "One", exam = ExamTags(subjectText = "Bilişim"), updated = 2)
        val upper = Notebook(title = "Two", exam = ExamTags(subjectText = "BİLİŞİM"), updated = 1)
        val notes = listOf(lower, upper)

        assertEquals(listOf("Bilişim"), SplitChooser.subjects(notes))
        for (note in notes) {
            assertEquals(notes, SplitChooser.choices(notes, emptyList(), null,
                filter = SplitChooserFilter(subject = note.exam.subjectText)).recent)
        }
    }

    @Test fun filtersIntersectSearchAndEligibilityWithoutChangingGrouping() {
        val current = Notebook(title = "Review current", exam = ExamTags(subjectText = "Dance"),
            pages = listOf(NotePage(pdfIndex = 0)))
        val tab = current.copy(id = "tab", title = "Open", tags = listOf("Review"))
        val secondTab = tab.copy(id = "second-tab")
        val older = current.copy(id = "older", title = "Older", pages = listOf(NotePage(title = "Review", pdfIndex = 0)), updated = 1)
        val newer = current.copy(id = "newer", title = "Newer review", updated = 2)
        val noPdf = current.copy(id = "no-pdf", pages = listOf(NotePage()))
        val otherSubject = current.copy(id = "other-subject", exam = ExamTags(subject = VceSubject.PHYSICS))
        val noMatch = current.copy(id = "no-match", title = "Lecture")
        val practice = current.copy(id = "practice", mistakePractice = true)
        val score = current.copy(id = "score", musicScoreId = "music")
        val notes = listOf(current, tab, secondTab, older, newer, noPdf, otherSubject, noMatch, practice, score)
        val tabs = listOf(current, secondTab, tab, tab, score).mapIndexed { index, note ->
            EditorTab("tab-$index", note.id, note.pages.first().id, note.title)
        }
        val filter = SplitChooserFilter(pdfsOnly = true, subject = "Dance")

        assertEquals(SplitChoices(current, listOf(secondTab, tab), listOf(newer, older)),
            SplitChooser.choices(notes, tabs, current.id, "review", filter))
        assertTrue(SplitChooser.choices(notes, tabs, current.id, "absent", filter).isEmpty)
    }
}
