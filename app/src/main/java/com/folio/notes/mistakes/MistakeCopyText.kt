package com.folio.notes.mistakes

import com.folio.notes.mistakes.richtext.RichBlock
import com.folio.notes.mistakes.richtext.RichInline
import com.folio.notes.mistakes.richtext.RichTextParser

internal fun mistakeCopyText(mistake: ExamTrackMistake, attemptSubject: String? = null): String = buildList {
    fun field(label: String, text: String?) {
        text?.trim()?.takeIf(String::isNotEmpty)?.let { add("$label: $it") }
    }
    fun section(label: String, source: String?) {
        source?.let(::plainMistakeBody)?.takeIf(String::isNotEmpty)?.let { add("$label:\n$it") }
    }

    field("Subject", mistake.subjectFor(attemptSubject))
    field("Question", mistake.question)
    mistake.questionText?.let(::plainMistakeBody)?.takeIf(String::isNotEmpty)?.let(::add)
    mistake.marksLost?.let { lost ->
        val total = mistake.totalMarks?.let { " / ${trimMark(it)}" }.orEmpty()
        field("Marks lost", "${trimMark(lost)}$total")
    }
    section("Correction", mistake.correction)
    section("Explanation", mistake.explanation)
}.joinToString("\n\n")

private fun plainMistakeBody(source: String): String = RichTextParser.parse(source).mapNotNull { block ->
    when (block) {
        is RichBlock.Para -> block.inlines.copyText()
        is RichBlock.Heading -> block.inlines.copyText()
        is RichBlock.Quote -> block.inlines.copyText()
        is RichBlock.Bullets -> block.items.joinToString("\n") { "• ${it.copyText()}" }
        is RichBlock.Numbers -> block.items.mapIndexed { index, item -> "${index + 1}. ${item.copyText()}" }.joinToString("\n")
        is RichBlock.Table -> (listOf(block.header) + block.rows).joinToString("\n") { row ->
            row.joinToString(" | ") { it.copyText().trim() }
        }
        is RichBlock.Code -> return@mapNotNull block.code.lines()
            .dropWhile(String::isBlank).dropLastWhile(String::isBlank)
            .joinToString("\n").takeIf(String::isNotEmpty)
        is RichBlock.Svg -> "[Diagram]"
        is RichBlock.DisplayMath -> block.latex
        RichBlock.Divider -> null
    }?.trim()?.takeIf(String::isNotEmpty)
}.joinToString("\n\n")

private fun List<RichInline>.copyText(): String = joinToString("") { inline ->
    when (inline) {
        is RichInline.Run -> inline.text
        is RichInline.Math -> inline.latex
        RichInline.Break -> "\n"
    }
}
