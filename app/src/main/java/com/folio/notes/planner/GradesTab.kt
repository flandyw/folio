@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.folio.notes.planner

import android.content.ClipData
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.folio.notes.input.guardUiTouches
import com.folio.notes.ui.FolioShapes
import kotlinx.coroutines.launch
import com.folio.notes.progress.ExamReference
import com.folio.notes.progress.analyseScore
import com.folio.notes.progress.ChoiceField
import com.folio.notes.progress.LoggedExam
import com.folio.notes.progress.MenuChip
import com.folio.notes.progress.comparisonName
import com.folio.notes.ui.EmptyHint
import com.folio.notes.ui.FolioDestinationInset
import com.folio.notes.ui.FolioIcons
import com.folio.notes.ui.FolioSpacing

/** One year of a paper's official grade bands, with where [score] (a percentage) would have landed. */
data class YearInsight(val reference: ExamReference, val cohort: Int?, val aPlus: Double?, val mean: Double, val median: Double,
    val grade: String?, val percentile: Double?)

fun yearInsights(references: List<ExamReference>, score: Double) = references.map { r ->
    val counts = r.bands.map { it.count }
    val a = analyseScore(score / 100 * r.maxScore, r)
    YearInsight(r, if (counts.any { it != null }) counts.sumOf { it ?: 0 } else null,
        r.bands.find { it.grade.trim().equals("A+", true) }?.min?.let { it / r.maxScore * 100 },
        if (r.maxScore > 0) r.stats.mean / r.maxScore * 100 else 0.0, if (r.maxScore > 0) r.stats.median / r.maxScore * 100 else 0.0,
        a.grade, a.percentile)
}.sortedBy { it.reference.year }

fun ordinal(value: Double): String {
    val n = Math.round(value).toInt(); val mod = Math.abs(n) % 100
    return "$n" + if (mod in 11..13) "th" else when (Math.abs(n) % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
}

private fun mark(v: Double) = if (v % 1.0 == 0.0) "${v.toLong()}" else "%.1f".format(v)

private fun paperLabel(name: String) = name.lowercase().replace(Regex("\\b[a-z]")) { it.value.uppercase() }
    .replace(Regex("\\b(And|Or)\\b")) { it.value.lowercase() }.replace(Regex("^Written Examination"), "Exam").trim()

/** Focal's "VCAA data": the same mark compared across every year of a paper's published grade distribution. */
@Composable internal fun GradesTab(references: List<ExamReference>, exams: List<LoggedExam>) {
    val subjects = remember(references) { references.map { it.subject }.distinct().sorted() }
    val latest = remember(exams) { exams.maxByOrNull { it.completedAt } }
    // Untouched fields ("" / null) follow the latest result, so results that arrive after the tab opens still set the defaults.
    var pickedSubject by rememberSaveable { mutableStateOf("") }
    val latestSubject = latest?.let { l -> subjects.find { comparisonName(it) == comparisonName(l.subject) } }
    val subject = if (pickedSubject in subjects) pickedSubject else latestSubject ?: subjects.firstOrNull().orEmpty()
    val ofSubject = remember(references, subject) { references.filter { it.subject == subject } }
    val papers = remember(ofSubject) { ofSubject.associateBy({ comparisonName(it.paper) }, { paperLabel(it.paper) }) }
    var pickedPaper by rememberSaveable { mutableStateOf("") }
    val paper = if (pickedPaper in papers) pickedPaper else latest?.let { comparisonReference(it, ofSubject) }?.let { comparisonName(it.paper) }?.takeIf { it in papers } ?: papers.keys.firstOrNull().orEmpty()
    var enteredScore by rememberSaveable { mutableStateOf<String?>(null) }
    val scoreText = enteredScore ?: latest?.let { "%.1f".format(it.percentage) } ?: "75"
    val score = parseComparisonScore(scoreText)
    val insights = remember(ofSubject, paper, score) { score?.let { yearInsights(ofSubject.filter { comparisonName(it.paper) == paper }, it) }.orEmpty() }
    var resultSubject by rememberSaveable { mutableStateOf(ALL_SUBJECTS) }
    var resultSort by rememberSaveable { mutableStateOf(GradesSort.NEWEST.label) }
    val resultSubjects = remember(exams) { gradesSubjects(exams) }
    // One canonical option drives both the chip and the filter, whatever casing was saved or restored.
    val shownSubject = gradesSubjectOption(resultSubjects, resultSubject)
    val results = remember(exams, shownSubject, resultSort) { gradesResults(exams, shownSubject, GradesSort.of(resultSort)) }
    // The reference whose report failed to open; a different comparison makes it irrelevant.
    var linkError by remember(subject, paper) { mutableStateOf<String?>(null) }
    var copied by remember(results) { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val uri = LocalUriHandler.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    fun pct(v: Double?) = v?.let { "%.1f%%".format(it) } ?: "—"
    LazyColumn(Modifier.fillMaxSize().guardUiTouches(), listState, contentPadding = PaddingValues(FolioDestinationInset, FolioSpacing.dp12, FolioDestinationInset, 120.dp),
        verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
        if (references.isEmpty()) item { EmptyHint("VCAA grade data is unavailable.") } else {
            item { BoxWithConstraints { val minField = minOf(280.dp, maxWidth)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                Box(Modifier.weight(1f).widthIn(min = minField)) { ChoiceField("Subject", subject, subjects, { pickedSubject = it; pickedPaper = "" }) }
                Box(Modifier.weight(1f).widthIn(min = minField)) { ChoiceField("Exam", papers[paper].orEmpty(), papers.values.toList(), { label -> pickedPaper = papers.entries.first { it.value == label }.key }) }
            } } }
            item { OutlinedTextField(scoreText, { enteredScore = it }, Modifier.widthIn(max = 320.dp).fillMaxWidth(), label = { Text("Score to compare (%)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = score == null,
                supportingText = if (score == null) { { Text("Enter a number from 0 to 100.") } } else null) }
            item { Text("A+ cutoffs are official. Mean, median and percentile are estimated from grouped grade bands.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (score != null && insights.isEmpty()) item { EmptyHint("No VCAA grade distributions are available for $subject.") }
            insights.filter { it.percentile != null }.takeIf { it.size >= 2 }?.let { list -> item(key = "percentiles") {
                com.folio.notes.progress.ProgressCard("Where ${"%.1f".format(score)}% lands each year", "Estimated percentile in each year's cohort") {
                    com.folio.notes.progress.ColumnChart(list.map { "${it.reference.year}".takeLast(2) to it.percentile!! }, "Percentile by year: " +
                        list.joinToString { "${it.reference.year} ${"%.0f".format(it.percentile)}" })
                }
            } }
            insights.mapNotNull { y -> y.aPlus?.let { "${y.reference.year}" to it } }.takeIf { it.size >= 2 }?.let { cut -> item(key = "aplus") {
                com.folio.notes.progress.ScoreTrend("A+ cutoff", cut, "The official A+ boundary as a percentage of the paper")
            } }
            items(insights.reversed(), key = { it.reference.id }) { y ->
                Surface({ linkError = y.reference.id.takeIf { runCatching { uri.openUri(y.reference.sourceUrl) }.isFailure } }, Modifier.fillMaxWidth(), shape = com.folio.notes.ui.FolioShapes.shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                        Text("${y.reference.year} · ${y.grade ?: "ungraded"}${y.percentile?.let { " · ${ordinal(it)} percentile" } ?: ""}", style = MaterialTheme.typography.titleMedium)
                        Text("Cohort ${y.cohort?.toString() ?: "—"} · A+ from ${pct(y.aPlus)} · mean ${pct(y.mean)} · median ${pct(y.median)}", style = MaterialTheme.typography.bodySmall)
                        Text("Tap to open the VCAA report", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (linkError == y.reference.id) Text("Could not open the VCAA report.", Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        item(key = "results") {
            Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                Text("Your results", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                    if (exams.isNotEmpty()) {
                        MenuChip("Subject", shownSubject, resultSubjects, { resultSubject = it })
                        MenuChip("Sort", resultSort, GradesSort.entries.map { it.label }, { resultSort = it })
                    }
                    AssistChip(onClick = {
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Grades results", gradesReport(results))))
                            copied = true
                        }
                    }, label = { Text(if (copied) "Results copied" else "Copy results") }, enabled = results.isNotEmpty(),
                        leadingIcon = { Icon(FolioIcons.Copy, null, Modifier.size(AssistChipDefaults.IconSize)) })
                }
            }
        }
        if (exams.isNotEmpty()) {
            items(results, key = { "result-${it.id}" }) { exam ->
                val match = remember(exam, references) { comparisonReference(exam, references) }
                val canCompare = match != null
                Surface({
                    match?.let { pickedSubject = it.subject; pickedPaper = comparisonName(it.paper) }
                    enteredScore = "%.1f".format(exam.percentage)
                    scope.launch { listState.animateScrollToItem(0) }
                }, Modifier.fillMaxWidth(), enabled = canCompare, shape = com.folio.notes.ui.FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                        Text("${exam.subject} · ${paperLabel(exam.paper)} · ${"%.1f".format(exam.percentage)}%", style = MaterialTheme.typography.titleMedium)
                        Text("${listOf(exam.provider, "${exam.examYear}").filter { it.isNotBlank() }.joinToString(" ")} · ${mark(exam.rawScore)}/${mark(exam.rawMax)} · ${exam.date ?: exam.completedAt}", style = MaterialTheme.typography.bodySmall)
                        if (canCompare) Text("Tap to compare this mark", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
