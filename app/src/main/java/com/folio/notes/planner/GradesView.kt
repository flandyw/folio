package com.folio.notes.planner

import com.folio.notes.progress.ExamReference
import com.folio.notes.progress.LoggedExam
import com.folio.notes.progress.comparisonName
import java.util.Locale

/** How the Grades tab orders the student's own logged results. */
enum class GradesSort(val label: String) {
    NEWEST("Newest first"), OLDEST("Oldest first"), HIGHEST("Highest mark"), LOWEST("Lowest mark");
    companion object { fun of(label: String) = entries.firstOrNull { it.label == label } ?: NEWEST }
}

const val ALL_SUBJECTS = "All subjects"

/** The subject filter's options: every subject with a logged result, after [ALL_SUBJECTS]. */
fun gradesSubjects(exams: List<LoggedExam>): List<String> =
    listOf(ALL_SUBJECTS) + exams.map { it.subject.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.sortedBy { it.lowercase() }

/** The entry of [options] (from [gradesSubjects]) that [subject] names, ignoring case and spaces, else [ALL_SUBJECTS]. */
fun gradesSubjectOption(options: List<String>, subject: String): String =
    subject.trim().lowercase().let { key -> options.find { it.lowercase() == key } } ?: ALL_SUBJECTS

/** Logged results in [subject] (case-insensitive; an unknown subject or [ALL_SUBJECTS] keeps everything), ordered by [sort], ties by id. */
fun gradesResults(exams: List<LoggedExam>, subject: String, sort: GradesSort): List<LoggedExam> {
    val key = subject.trim().lowercase()
    val filtered = if (key == ALL_SUBJECTS.lowercase() || exams.none { it.subject.trim().lowercase() == key }) exams
        else exams.filter { it.subject.trim().lowercase() == key }
    val byDate = compareBy<LoggedExam, java.time.LocalDate?>(nullsFirst()) { it.date }.thenBy { it.completedAt }
    val order = when (sort) {
        GradesSort.NEWEST -> byDate.reversed()
        GradesSort.OLDEST -> byDate
        GradesSort.HIGHEST -> compareByDescending<LoggedExam> { it.percentage }.then(byDate.reversed())
        GradesSort.LOWEST -> compareBy<LoggedExam> { it.percentage }.then(byDate.reversed())
    }
    return filtered.sortedWith(order.thenBy { it.id })
}

private val reportWhitespace = Regex("[\\s\\p{Z}\\u0085]+")
private fun reportField(value: String) = value.replace(reportWhitespace, " ").trim()

internal fun gradesReport(results: List<LoggedExam>): String = results.joinToString("\n") { exam ->
    val paper = reportField(exam.paper).ifBlank { reportField(exam.title) }.ifBlank { "Exam" }
    val source = listOfNotNull(reportField(exam.provider).takeIf { it.isNotEmpty() }, exam.examYear.takeIf { it > 0 }?.toString()).joinToString(" ")
    val rawMark = "${exam.rawScore.toString().removeSuffix(".0")}/${exam.rawMax.toString().removeSuffix(".0")}"
    val percentage = "%.1f%%".format(Locale.ROOT, exam.percentage)
    listOf(reportField(exam.subject), paper, source, "$rawMark ($percentage)").filter { it.isNotEmpty() }.joinToString(" · ")
}

/** The VCAA paper a logged result compares against in any year, matched like [com.folio.notes.progress.referenceFor]: same normalized subject and paper, or the subject's only paper when the result names no specific paper. */
fun comparisonReference(exam: LoggedExam, references: List<ExamReference>): ExamReference? {
    val subject = comparisonName(exam.subject); val paper = comparisonName(exam.paper)
    val candidates = references.filter { comparisonName(it.subject) == subject }
    return candidates.find { comparisonName(it.paper) == paper }
        ?: candidates.distinctBy { comparisonName(it.paper) }.singleOrNull()?.takeIf { paper == "" || paper == "exam" }
}
