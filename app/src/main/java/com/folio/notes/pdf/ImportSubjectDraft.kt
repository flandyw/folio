package com.folio.notes.pdf

import com.folio.notes.exam.ExamTags
import com.folio.notes.exam.VceSubject

/**
 * The import panel's subject field: what the user typed, kept apart from the canonical tags so
 * typing is never rewritten, yet replaced when the tags change from outside (Apply to all).
 */
internal object ImportSubjectDraft {
    const val MAX_LENGTH = 60

    /** [exam] with the subject a typed [draft] stands for: a known study, else the text itself. */
    fun tags(draft: String, exam: ExamTags): ExamTags {
        val text = draft.take(MAX_LENGTH)
        val subject = VceSubject.match(text)
        return exam.copy(subject = subject, subjectText = if (subject == null) text else "")
    }

    /** The field's text: [draft] while it still stands for [exam]'s subject, else the canonical label. */
    fun shown(draft: String, exam: ExamTags): String {
        val typed = tags(draft, exam)
        return if (typed.subject == exam.subject && typed.subjectText == exam.subjectText) draft else exam.subjectLabel
    }
}
