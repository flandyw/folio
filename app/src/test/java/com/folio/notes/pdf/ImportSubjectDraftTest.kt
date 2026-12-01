package com.folio.notes.pdf

import com.folio.notes.exam.ExamTags
import com.folio.notes.exam.VceSubject
import org.junit.Assert.assertEquals
import org.junit.Test

class ImportSubjectDraftTest {
    private fun typed(draft: String, exam: ExamTags = ExamTags()) = ImportSubjectDraft.tags(draft, exam)

    @Test fun typingIsShownAsTypedWithoutNormalizing() {
        for (draft in listOf("c", "chem", "Chemistry ", "Philosophy")) {
            assertEquals(draft, ImportSubjectDraft.shown(draft, typed(draft)))
        }
        assertEquals(VceSubject.CHEMISTRY, typed("chem").subject)
        assertEquals("", typed("chem").subjectText)
        assertEquals("Philosophy", typed("Philosophy").subjectText)
    }

    @Test fun matchesAndStoresTheSameTruncatedValue() {
        val long = "x".repeat(70)
        assertEquals("x".repeat(ImportSubjectDraft.MAX_LENGTH), typed(long).subjectText)
        val draft = long.take(ImportSubjectDraft.MAX_LENGTH)
        assertEquals(draft, ImportSubjectDraft.shown(draft, typed(draft)))
    }

    @Test fun applyToAllReplacesAStaleDraftWithTheNewSubject() {
        val mine = typed("chem")
        val applied = mine.copy(subject = VceSubject.MATHS_METHODS, subjectText = "")
        assertEquals("Maths Methods", ImportSubjectDraft.shown("chem", applied))
        val custom = mine.copy(subject = null, subjectText = "Latin")
        assertEquals("Latin", ImportSubjectDraft.shown("chem", custom))
    }

    @Test fun switchingFilesShowsEachFilesOwnSubject() {
        // A fresh file starts its draft from its own label, which always stands for its tags.
        val other = ExamTags(subject = VceSubject.CHEMISTRY)
        assertEquals("Chemistry", ImportSubjectDraft.shown(other.subjectLabel, other))
        // A draft left from another file never shows over this file's subject.
        assertEquals("Chemistry", ImportSubjectDraft.shown("Philosophy", other))
        val blank = ExamTags()
        assertEquals("", ImportSubjectDraft.shown("", blank))
    }
}
