package com.folio.notes.mistakes

import org.junit.Assert.assertEquals
import org.junit.Test

class MistakeCopyTextTest {
    @Test
    fun formatsFullRecordWithAttemptSubjectAndFractionalMarks() {
        assertEquals(
            """
            Subject: Mathematical Methods

            Question: Question 4(b)

            Find the derivative.
            Show your working.

            Marks lost: 1.5 / 3

            Correction:
            Apply the chain rule.

            Explanation:
            The inner derivative was missing.
            """.trimIndent(),
            mistakeCopyText(mistake, attemptSubject = " Mathematical Methods "),
        )
    }

    @Test
    fun omitsBlankAndNullFieldsAndDoesNotCopyTheTotalAlone() {
        val blank = mistake.copy(
            question = " ",
            questionText = null,
            correction = "\n  ",
            explanation = "\t",
            marksLost = null,
            subject = null,
        )

        assertEquals("", mistakeCopyText(blank, attemptSubject = " "))
    }

    @Test
    fun usesSavedSubjectAndFormatsWholeMarksWithoutATotal() {
        val sparse = mistake.copy(questionText = "\n ", marksLost = 2.0, totalMarks = null, explanation = "")

        assertEquals(
            "Subject: Maths\n\nQuestion: Question 4(b)\n\nMarks lost: 2\n\nCorrection:\nApply the chain rule.",
            mistakeCopyText(sparse, attemptSubject = "\t"),
        )
        assertEquals("Marks lost: 0 / 3", mistakeCopyText(sparse.copy(
            subject = null, question = "", marksLost = 0.0, totalMarks = 3.0, correction = "",
        )))
    }

    @Test
    fun removesFormattingWithoutLosingMathOrAddingBlankLines() {
        val rich = mistake.copy(
            subject = null,
            marksLost = null,
            questionText = "\r\n**Differentiate** \\(x^2\\).\r\n\r\n\r\nThen evaluate the result.\n ",
            correction = "\n- Use the *power rule*.\n- Substitute `x = 3`.\n\n",
            explanation = "---",
        )

        assertEquals(
            "Question: Question 4(b)\n\nDifferentiate x^2.\n\nThen evaluate the result.\n\n" +
                "Correction:\n• Use the power rule.\n• Substitute x = 3.",
            mistakeCopyText(rich),
        )
    }

    @Test
    fun preservesFirstLineIndentationInFencedCode() {
        val code = mistake.copy(
            subject = null,
            questionText = "```python\n  \n    if x > 0:\n        print(x)\n  \n```",
            marksLost = null,
            correction = "```\n  \n```",
            explanation = "",
        )

        assertEquals("Question: Question 4(b)\n\n    if x > 0:\n        print(x)", mistakeCopyText(code))
    }

    @Test
    fun keepsMalformedMathLiteralRatherThanDroppingTheQuestionText() {
        assertEquals(
            "Question: Question 4(b)\n\nFind \\(x + 1.",
            mistakeCopyText(mistake.copy(
                subject = null, questionText = "Find \\(x + 1.", marksLost = null, correction = "", explanation = "",
            )),
        )
    }

    private val mistake = ExamTrackMistake(
        id = "mistake", attemptId = "attempt", question = " Question 4(b) ",
        questionText = " Find the derivative.\nShow your working.\n", category = "Calculation",
        explanation = " The inner derivative was missing. ", correction = " Apply the chain rule. ",
        totalMarks = 3.0, marksLost = 1.5, areaOfStudy = null, criterion = null, attachments = emptyList(),
        dueAt = null, reviewHistory = emptyList(), reviewState = null, intervalDays = null, easeFactor = null,
        repetitions = null, lapses = null, lastReviewedAt = null, suspended = false, resolved = false,
        createdAt = "", updatedAt = "", originalJson = "{}", subject = "Maths",
    )
}
