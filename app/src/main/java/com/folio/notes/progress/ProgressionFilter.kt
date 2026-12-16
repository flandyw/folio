package com.folio.notes.progress

import org.json.JSONObject

internal enum class ProgressionFilter(val label: String) {
    ALL("All"),
    REMAINING("Remaining"),
    DONE("Done"),
}

internal class ProgressionMatches(
    val papers: List<IndexedValue<JSONObject>>,
    private val total: Int,
    private val done: Int,
) {
    fun count(filter: ProgressionFilter): Int = when (filter) {
        ProgressionFilter.ALL -> total
        ProgressionFilter.REMAINING -> total - done
        ProgressionFilter.DONE -> done
    }
}

internal fun filterProgression(
    papers: List<JSONObject>,
    done: Set<String>,
    subject: String,
    query: String,
    filter: ProgressionFilter,
): ProgressionMatches {
    val search = query.trim()
    var total = 0
    var completed = 0
    val matches = papers.withIndex().filter { (_, paper) ->
        val paperSubject = paper.optString("subject")
        if (subject != ALL_SUBJECTS && paperSubject != subject) return@filter false
        val searchText = "$paperSubject ${paper.optString("provider")} ${paper.optInt("examYear")} ${paper.optString("paper")} ${paper.optString("phase")}"
        if (!searchText.contains(search, ignoreCase = true)) return@filter false

        total++
        val isDone = paperKey(paper) in done
        if (isDone) completed++
        when (filter) {
            ProgressionFilter.ALL -> true
            ProgressionFilter.REMAINING -> !isDone
            ProgressionFilter.DONE -> isDone
        }
    }
    return ProgressionMatches(matches, total, completed)
}

internal fun moveVisibleProgressionPaper(
    papers: List<JSONObject>,
    visibleSubjectPapers: List<IndexedValue<JSONObject>>,
    position: Int,
    delta: Int,
): List<JSONObject> {
    val from = visibleSubjectPapers[position].index
    val to = visibleSubjectPapers.getOrNull(position + delta)?.index ?: return papers
    return papers.toMutableList().also { java.util.Collections.swap(it, from, to) }
}
