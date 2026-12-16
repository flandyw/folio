@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.folio.notes.planner

import com.folio.notes.ui.FilterChip
import androidx.compose.ui.text.input.ImeAction
import com.folio.notes.ui.Button
import com.folio.notes.ui.FolioIcons
import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.folio.notes.FolioApplication
import com.folio.notes.input.guardUiTouches
import com.folio.notes.model.Notebook
import com.folio.notes.model.countOf
import com.folio.notes.progress.ChoiceField
import com.folio.notes.progress.MetricBars
import com.folio.notes.progress.EmptyState
import com.folio.notes.progress.ProgressBanner
import com.folio.notes.progress.ProgressCard
import com.folio.notes.progress.ProgressHero
import com.folio.notes.progress.ScoreRing
import com.folio.notes.progress.SectionHeader
import com.folio.notes.progress.StatTileData
import com.folio.notes.progress.StatTiles
import com.folio.notes.progress.StatusPill
import com.folio.notes.progress.syncStatus
import com.folio.notes.progress.ScoreTrend
import com.folio.notes.progress.countsAsExam
import com.folio.notes.progress.notebookExams
import com.folio.notes.progress.objects
import com.folio.notes.progress.strings
import com.folio.notes.study.FocalScreenHeading
import com.folio.notes.ui.CollectionSearch
import com.folio.notes.ui.EmptyHint
import com.folio.notes.ui.FolioDestinationInset
import com.folio.notes.ui.FolioPanel
import com.folio.notes.ui.FolioSectionTabs
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.OutlinedButton
import com.folio.notes.ui.TextButton
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val TABS = listOf("Calendar" to FolioIcons.Calendar, "SACs" to FolioIcons.Clipboard, "Stoplight" to FolioIcons.Stoplight,
    "Goals" to FolioIcons.Flag, "Score" to FolioIcons.Sigma, "Grades" to FolioIcons.BarChart)
private val RATING_COLOUR = mapOf("red" to Color(0xFFC62828), "amber" to Color(0xFFF9A825), "green" to Color(0xFF2E7D32))
// The chip colours are fixed, so their labels are too: white on amber is under 2:1, black is over 10:1.
private val RATING_LABEL = mapOf("red" to Color.White, "amber" to Color.Black, "green" to Color.White)

private val CONFLICT_NAMES = mapOf("user_state:sacRecords" to "Your SACs", "user_state:learning" to "Your checklist, goals or tasks",
    "user_state:atarEstimates" to "Your ATAR estimates", "timetable_config:timetable_config" to "Your timetable")

private fun pct(value: Double?, digits: Int = 1) = value?.let { "%.${digits}f".format(it) + "%" } ?: "—"
private fun mark(value: Double) = value.toString().removeSuffix(".0")

/** Focal's SACs, Stoplight checklist and score goals, kept in the same synced `user_state` rows the Focal apps use. */
@Composable fun PlannerScreen(notes: List<Notebook>, modifier: Modifier = Modifier, onSettings: () -> Unit, onMistakes: () -> Unit, onStudy: () -> Unit) {
    val context = LocalContext.current
    val manager = remember(context) { (context.applicationContext as FolioApplication).focalProgress }
    val state by manager.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(TABS[0].first) }
    val enabled = !state.loading && state.readable
    LaunchedEffect(lifecycle, state.userId) {
        lifecycle.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { manager.keepFresh() }
    }
    val sacs = remember(state.cache.rows) { (state.cache.value("sacRecords") as? JSONArray)?.objects().orEmpty() }
    val learning = remember(state.cache.rows) { Planner.learning(state.cache.value("learning")) }
    val events = remember(state.cache.rows) { state.cache.events }
    val mistakes = remember(state.cache.rows) { state.cache.mistakes }
    // The same exam log Progress shows: synced results plus notebook marks not yet logged.
    val exams = remember(state.cache.rows, notes) {
        val notExam = notes.filterNot { it.countsAsExam }.map { it.id }.toSet()
        state.cache.exams.filterNot { it.notebookId in notExam } + notebookExams(notes).filterNot { "attempts:${it.id}" in state.cache.rows }
    }
    val subjects = remember(state.cache.rows, exams) {
        ((state.cache.value("subjects") as? JSONArray)?.strings().orEmpty() + sacs.map { it.optString("subject") } +
            Planner.items(learning).map { it.optString("subject") } + exams.map { it.subject }).filter { it.isNotBlank() }.distinct().sorted()
    }
    suspend fun saveAtar(list: List<JSONObject>) = manager.saveValue("atarEstimates", JSONArray(list), state.userId)
    suspend fun saveSacs(list: List<JSONObject>) = manager.saveValue("sacRecords", JSONArray(list), state.userId)
    suspend fun saveLearning(next: JSONObject) = manager.saveValue("learning", next, state.userId)

    Column(modifier.fillMaxSize()) {
        val (statusIcon, status) = state.syncStatus()
        FocalScreenHeading("Planner", statusIcon, status, state.syncing, canSync = state.userId != null && !state.loading, onSync = manager::sync,
            trouble = state.userId != null && (state.error != null || state.cache.conflicts.isNotEmpty())) {
            IconButton(onSettings) { Icon(FolioIcons.Tune, "Settings") }
        }
        FolioSectionTabs(TABS, tab, { tab = it })
        Column(Modifier.padding(horizontal = FolioDestinationInset), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            state.error?.let { ProgressBanner(FolioIcons.Alert, it, error = true) }
            // Every planner row can collide, not only SACs and the checklist: an event or the timetable changed elsewhere must be answerable here too.
            state.cache.conflicts.forEach { (key, remote) ->
                ProgressBanner(FolioIcons.Alert, "${CONFLICT_NAMES[key] ?: remote.payload?.optString("title")?.ifBlank { null } ?: "A record"} changed on another device. Your edit is still saved here.") {
                    TextButton({ scope.launch { manager.resolve(key, false, state.userId) } }) { Text("Use Focal's") }
                    Button({ scope.launch { manager.resolve(key, true, state.userId) } }, enabled = remote.operation != "delete") { Text("Keep mine") }
                }
            }
            if (state.error != null || state.cache.conflicts.isNotEmpty()) Spacer(Modifier.height(FolioSpacing.dp4))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                "Calendar" -> CalendarTab(learning, sacs, events, state.cache.timetable, subjects, exams, mistakes, enabled, ::saveLearning,
                    { id, payload -> manager.save("events", id, payload, state.userId) }, { manager.save("timetable_config", Calendar.TIMETABLE_ROW, it, state.userId) },
                    onMistakes, { tab = "SACs" }, onStudy)
                "SACs" -> SacTab(sacs, subjects, enabled, ::saveSacs)
                "Stoplight" -> StoplightTab(learning, subjects, enabled, ::saveLearning)
                "Goals" -> GoalsTab(learning, subjects, exams, state.cache.value("atarEstimates") as? JSONArray,
                    state.catalog.references, enabled, ::saveLearning)
                "Grades" -> GradesTab(state.catalog.references, exams)
                else -> ScoreTab(exams, sacs, state.catalog.references, (state.cache.value("atarEstimates") as? JSONArray)?.objects().orEmpty(), enabled, ::saveAtar)
            }
        }
    }
}

// ---- Shared form chrome -----------------------------------------------------------------------

/** A destructive action on the record being edited ([confirm] asks first when set); it runs like Save and the panel closes only once it is durable. */
internal class FormAction(val label: String, val confirm: String?, val run: suspend () -> String?)

/** Title, scrolling fields, an error line and Cancel / Save; [onSave] (and [action]) return an error message or null once saved. */
@Composable internal fun FormPanel(title: String, onDismiss: () -> Unit, onSave: suspend () -> String?, action: FormAction? = null, fields: @Composable ColumnScope.() -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    val flight = remember { SingleFlight { busy = it } }
    val scope = rememberCoroutineScope()
    fun submit(work: suspend () -> String?) { scope.launch { flight.run { error = work(); if (error == null) onDismiss() } } }
    FolioPanel(title, onDismiss, canDismiss = { !busy }) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(FolioSpacing.dp24),
            verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
            fields()
            action?.let { a -> TextButton({ if (a.confirm == null) submit(a.run) else confirming = true }, enabled = !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(a.label) } }
            error?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error) }
        }
        FlowRow(Modifier.fillMaxWidth().padding(FolioSpacing.dp16), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8, Alignment.End)) {
            TextButton(onDismiss, enabled = !busy) { Text("Cancel") }
            Button({ submit(onSave) }, enabled = !busy) { Text(if (busy) "Saving…" else "Save") }
        }
    }
    if (confirming && action != null) AlertDialog(onDismissRequest = { confirming = false }, title = { Text(action.confirm.orEmpty()) },
        text = { Text("This can't be undone in Folio.") },
        confirmButton = { TextButton({ confirming = false; submit(action.run) }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(action.label) } },
        dismissButton = { TextButton({ confirming = false }) { Text("Keep") } })
}

@Composable internal fun Field(label: String, value: String, modifier: Modifier = Modifier, number: Boolean = false, error: String? = null,
    supporting: String? = null, readOnly: Boolean = false, imeAction: ImeAction = ImeAction.Done, onChange: (String) -> Unit) =
    OutlinedTextField(value, onChange, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, readOnly = readOnly, isError = error != null,
        supportingText = (error ?: supporting)?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(imeAction = imeAction, keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text,
            capitalization = if (number) KeyboardCapitalization.None else KeyboardCapitalization.Sentences))

/** Typed dates still work; the calendar button saves remembering the format. */
@Composable internal fun DateField(label: String, value: String, modifier: Modifier = Modifier, imeAction: ImeAction = ImeAction.Done, onChange: (String) -> Unit) {
    val context = LocalContext.current
    OutlinedTextField(value, onChange, modifier.fillMaxWidth(), label = { Text(label) }, placeholder = { Text("YYYY-MM-DD") }, keyboardOptions = KeyboardOptions(imeAction = imeAction), singleLine = true, trailingIcon = {
        IconButton({
            val start = runCatching { LocalDate.parse(value.trim()) }.getOrDefault(LocalDate.now())
            android.app.DatePickerDialog(context, { _, year, month, day -> onChange(LocalDate.of(year, month + 1, day).toString()) },
                start.year, start.monthValue - 1, start.dayOfMonth).show()
        }) { Icon(FolioIcons.Calendar, "$label: choose a date") }
    })
}

@Composable internal fun TimeField(label: String, value: String, modifier: Modifier = Modifier, imeAction: ImeAction = ImeAction.Done, onChange: (String) -> Unit) {
    val context = LocalContext.current
    OutlinedTextField(value, onChange, modifier.fillMaxWidth(), label = { Text(label) }, placeholder = { Text("HH:mm") }, keyboardOptions = KeyboardOptions(imeAction = imeAction), singleLine = true, trailingIcon = {
        IconButton({
            val start = runCatching { java.time.LocalTime.parse(value.trim()) }.getOrDefault(java.time.LocalTime.now())
            android.app.TimePickerDialog(context, { _, hour, minute -> onChange(java.time.LocalTime.of(hour, minute).toString()) },
                start.hour, start.minute, true).show()
        }) { Icon(FolioIcons.Clock, "$label time: choose a time") }
    })
}

/** The tonal card every planner record sits on: the same surface as Progress cards. */
@Composable private fun PlannerCard(onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val body: @Composable () -> Unit = { Column(Modifier.fillMaxWidth().padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8), content = content) }
    if (onClick != null) Surface(onClick, shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerLow) { body() }
    else Surface(shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerLow) { body() }
}

/** One record as a row: what it is, a line of detail, and its headline figure or action at the end. */
@Composable private fun PlannerRow(title: String, detail: String, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit) {
    val body: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = FolioSpacing.dp16, vertical = FolioSpacing.dp12),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp2)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            trailing()
        }
    }
    if (onClick != null) Surface(onClick, shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerLow) { body() }
    else Surface(shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerLow) { body() }
}

/** Red / amber / green / unrated as one stacked track, so a checklist reads at a glance. */
@Composable private fun RagBar(items: List<JSONObject>, modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 10.dp) {
    val counts = Planner.RATINGS.map { r -> RATING_COLOUR.getValue(r) to items.count { it.optString("rating") == r } } +
        (MaterialTheme.colorScheme.surfaceContainerHighest to items.count { !it.has("rating") })
    Row(modifier.fillMaxWidth().height(height).clip(FolioShapes.shape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        counts.filter { it.second > 0 }.forEach { (colour, n) -> Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(colour)) }
    }
}

@Composable internal fun Row2(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12), content = content)

// ---- SACs ---------------------------------------------------------------------------------------

@Composable private fun SacTab(sacs: List<JSONObject>, subjects: List<String>, enabled: Boolean, save: suspend (List<JSONObject>) -> Boolean) {
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val stats = remember(sacs) { Planner.stats(sacs) }
    val bySubject = remember(sacs) { Planner.bySubject(sacs) }
    val results = remember(sacs) { sacs.filter(Planner::isCompleted).sortedBy { it.optString("scheduledAt") }
        .mapNotNull { s -> Planner.percentage(s)?.let { "${s.optString("scheduledAt").take(10)} · ${s.optString("title")}" to it } } }
    val next = remember(sacs) { Planner.upcoming(sacs).take(6) }
    LazyColumn(Modifier.fillMaxSize().guardUiTouches(), contentPadding = PaddingValues(FolioDestinationInset, FolioSpacing.dp12, FolioDestinationInset, 120.dp),
        verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
        if (sacs.isEmpty()) item { EmptyState(FolioIcons.Clipboard, "No SACs yet", "Plan an upcoming assessment or log a completed result to start building subject statistics.") {
            Button({ adding = true }, enabled = enabled) { Icon(FolioIcons.Plus, null); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Plan or log SAC") }
        } }
        else {
            item {
                StatTiles(listOf(
                    StatTileData(FolioIcons.Chart, pct(stats.average), "Weighted average" + (stats.trend?.takeIf { kotlin.math.abs(it) >= 0.5 }?.let { " · ${if (it > 0) "up" else "down"} ${"%.1f".format(kotlin.math.abs(it))} pts" } ?: "")),
                    StatTileData(FolioIcons.Trophy, pct(stats.best), "Best result"),
                    StatTileData(FolioIcons.Check, "${stats.completed}", "Completed"),
                    StatTileData(FolioIcons.Calendar, "${stats.upcoming}", "Upcoming")))
            }
            item { Button({ adding = true }, enabled = enabled) { Icon(FolioIcons.Plus, null); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Plan or log SAC") } }
            if (results.isNotEmpty()) item(key = "trend") { ScoreTrend("Results over time", results, "Every completed SAC, as a percentage of its marks", icon = FolioIcons.Chart) }
            bySubject.filter { it.average != null }.takeIf { it.isNotEmpty() }?.let { list ->
                item(key = "averages") { MetricBars("Average by subject", list.map { it.subject to it.average!! }.sortedByDescending { it.second },
                    subtitle = "Weighted by each SAC's weighting", maximum = 100.0, icon = FolioIcons.BarChart) }
            }
            if (next.isNotEmpty()) {
                item { SectionHeader("Upcoming") }
                items(next, key = { "up:" + it.optString("id") }) { sac ->
                    val days = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(sac.optString("scheduledAt").take(10)))
                    SacRow(sac, if (days == 0L) "Today" else if (days == 1L) "Tomorrow" else "$days days") { editing = sac }
                }
            }
            item { SectionHeader("Subjects") }
            items(bySubject, key = { "sub:" + it.subject }) { s ->
                PlannerRow(s.subject, "${s.completed} completed · ${s.upcoming} upcoming") { Text(pct(s.average), style = MaterialTheme.typography.titleMedium) }
            }
            item { SectionHeader("All SACs", "Newest first") }
            items(sacs.sortedByDescending { it.optString("scheduledAt") }, key = { it.optString("id") }) { sac ->
                SacRow(sac, Planner.percentage(sac)?.let { pct(it) } ?: if (sac.optString("scheduledAt") >= LocalDate.now().toString()) "Upcoming" else "No mark yet") { editing = sac }
            }
        }
    }
    if (adding || editing != null) {
        val source = editing
        SacDialog(source, subjects, onDismiss = { adding = false; editing = null },
            onDelete = source?.let { sac -> {
                if (save(sacs.filter { it.optString("id") != sac.optString("id") })) null else "Could not delete the SAC. Try again." } }) { saved ->
            val id = saved.optString("id")
            if (save(if (sacs.any { it.optString("id") == id }) sacs.map { if (it.optString("id") == id) saved else it } else sacs + saved)) null
            else "Could not save the SAC. Try again."
        }
    }
}

@Composable private fun SacRow(sac: JSONObject, trailing: String, onClick: () -> Unit) {
    val score = if (Planner.isCompleted(sac)) "${mark(sac.getDouble("score"))}/${mark(sac.getDouble("maxScore"))}" else "${sac.optInt("durationMinutes")} min"
    PlannerRow(sac.optString("title"), "${sac.optString("subject")} · ${sac.optString("provider")} · Unit ${sac.optInt("unit")} · ${sac.optString("scheduledAt").take(10)} · $score", onClick) {
        Planner.percentage(sac)?.takeIf { trailing.endsWith("%") }?.let { ScoreRing(it) } ?: StatusPill(trailing)
    }
}

@Composable private fun SacDialog(source: JSONObject?, subjects: List<String>, onDismiss: () -> Unit, onDelete: (suspend () -> String?)?, onSave: suspend (JSONObject) -> String?) {
    fun str(key: String) = Planner.sacFormText(source, key)
    var subject by rememberSaveable { mutableStateOf(str("subject")) }
    var provider by rememberSaveable { mutableStateOf(str("provider").ifEmpty { "School" }) }
    var title by rememberSaveable { mutableStateOf(str("title")) }
    var unit by rememberSaveable { mutableStateOf(str("unit").ifEmpty { "3" }) }
    var date by rememberSaveable { mutableStateOf(str("scheduledAt").take(10).ifEmpty { LocalDate.now().toString() }) }
    var minutes by rememberSaveable { mutableStateOf(str("durationMinutes").ifEmpty { "60" }) }
    var score by rememberSaveable { mutableStateOf(str("score")) }
    var max by rememberSaveable { mutableStateOf(str("maxScore")) }
    var weighting by rememberSaveable { mutableStateOf(str("weighting")) }
    FormPanel(if (source == null) "Plan or log SAC" else "Edit SAC", onDismiss, onSave = {
        val (sac, error) = Planner.sacFromForm(source, subject, provider, title, unit, date, minutes, score, max, weighting)
        sac?.let { onSave(it) } ?: error
    }, onDelete?.let { FormAction("Delete SAC", "Delete “${source?.optString("title").orEmpty()}”?", it) }) {
        ChoiceField("Subject", subject, subjects, { subject = it }, true)
        Field("School or provider", provider, imeAction = ImeAction.Next) { provider = it }
        Field("SAC title", title, imeAction = ImeAction.Next) { title = it }
        Row2 {
            Box(Modifier.weight(1f)) { ChoiceField("Unit", unit, listOf("1", "2", "3", "4"), { unit = it }) }
            DateField("Date", date, Modifier.weight(1f), imeAction = ImeAction.Next) { date = it }
        }
        Row2 {
            Field("Duration (min)", minutes, Modifier.weight(1f), true, imeAction = ImeAction.Next) { minutes = it }
            Field("Weighting %", weighting, Modifier.weight(1f), true, imeAction = ImeAction.Next) { weighting = it }
        }
        Row2 {
            Field("Mark", score, Modifier.weight(1f), true, imeAction = ImeAction.Next) { score = it }
            Field("Out of", max, Modifier.weight(1f), true) { max = it }
        }
        Text("Leave the mark blank for an upcoming SAC.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---- Stoplight ----------------------------------------------------------------------------------

@Composable private fun StoplightTab(learning: JSONObject, subjects: List<String>, enabled: Boolean, save: suspend (JSONObject) -> Boolean) {
    val items = remember(learning) { Planner.items(learning) }
    val itemSubjects = remember(items) { items.map { it.optString("subject") }.distinct().sorted() }
    var chosen by rememberSaveable { mutableStateOf("") }
    val subject = if (chosen in itemSubjects) chosen else itemSubjects.firstOrNull().orEmpty()
    var filter by rememberSaveable { mutableStateOf("All") }
    var query by rememberSaveable { mutableStateOf("") }
    var importing by rememberSaveable { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val mine = remember(items, subject) { items.filter { it.optString("subject") == subject } }
    val terms = remember(query) { StoplightFilter.terms(query) }
    val visible = remember(mine, filter, terms) { StoplightFilter.filter(mine, filter, terms).groupBy(Planner::group) }
    val greens = mine.count { it.optString("rating") == "green" }
    val bySubject = remember(items) { items.groupBy { it.optString("subject") } }
    LazyColumn(Modifier.fillMaxSize().guardUiTouches(), contentPadding = PaddingValues(FolioDestinationInset, FolioSpacing.dp12, FolioDestinationInset, 120.dp),
        verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
        if (subject.isNotEmpty()) item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                Button({ importing = true }, enabled = enabled) { Icon(FolioIcons.Braces, null); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Import checklist") }
                if (subject.isNotEmpty()) OutlinedButton({
                    scope.launch {
                        val (next, count) = Planner.planWeek(learning, subject)
                        notice = if (count == 0) "Nothing to plan: every red, amber or re-check item already has a task."
                        else if (save(next)) "Added ${countOf(count, "revision task")} (shown in Focal's calendar)." else "Could not save the tasks. Try again."
                    }
                }, enabled = enabled) { Icon(FolioIcons.CalendarCheck, null); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Plan this week") }
            }
        }
        notice?.let { item { ProgressBanner(FolioIcons.Check, it) { TextButton({ notice = null }) { Text("Dismiss") } } } }
        if (subject.isEmpty()) item { EmptyState(FolioIcons.Stoplight, "No checklist yet", "Import a checklist from your study design with any chatbot. Each key knowledge and skill becomes an item you can rate red, amber or green.") {
            Button({ importing = true }, enabled = enabled) { Icon(FolioIcons.Braces, null); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Import checklist") }
        } }
        else {
            item {
                ProgressCard("Checklist health", "Tap a subject to open its checklist", FolioIcons.Stoplight) {
                    itemSubjects.forEach { s ->
                        val list = bySubject[s].orEmpty()
                        Column(Modifier.fillMaxWidth().clip(FolioShapes.shape).selectable(s == subject) { chosen = s }
                            .background(if (s == subject) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .5f) else Color.Transparent).padding(FolioSpacing.dp8),
                            verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                            Row { Text(s, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (s == subject) FontWeight.SemiBold else null, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${list.count { it.optString("rating") == "green" }}/${list.size} green", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            RagBar(list)
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                        Planner.RATINGS.forEach { com.folio.notes.progress.ChartKey(RATING_COLOUR.getValue(it), it.replaceFirstChar(Char::uppercase)) }
                        com.folio.notes.progress.ChartKey(MaterialTheme.colorScheme.surfaceContainerHighest, "Unrated")
                    }
                }
            }
            item { SectionHeader(subject, "$greens of ${mine.size} green · ${mine.count { it.optString("rating") == "red" }} red · ${mine.count(Planner::recheckDue)} to re-check") }
            item {
                CollectionSearch(query, "Search checklist items",
                    Modifier.fillMaxWidth().semantics { contentDescription = "Search checklist items" },
                    { query = it }, { query = "" })
            }
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                    listOf("All", "Red", "Amber", "Green", "Re-check", "Unrated").forEach { FilterChip(filter == it, { filter = it }, { Text(it) }) }
                }
            }
            if (visible.isEmpty()) item(key = "no-match") {
                if (terms.isNotEmpty()) {
                    EmptyState(FolioIcons.Search, "No matching items", "Nothing in $subject matches this search and rating filter.")
                } else {
                    EmptyState(FolioIcons.Filter, "No ${filter.lowercase()} items", "Nothing in $subject matches this filter.") {
                        TextButton({ filter = "All" }) { Text("Show all") }
                    }
                }
            }
            visible.forEach { (group, list) ->
                item(key = "g:$group") {
                    Column(Modifier.padding(top = FolioSpacing.dp8), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                        Text("$group · ${list.count { it.optString("rating") == "green" }}/${list.size}", style = MaterialTheme.typography.titleMedium)
                        RagBar(list, height = 6.dp)
                    }
                }
                items(list, key = { it.optString("id") }) { item ->
                    PlannerCard {
                        Text(item.optString("name"), style = MaterialTheme.typography.titleSmall)
                        listOfNotNull(item.optString("type").ifEmpty { null }, if (Planner.recheckDue(item)) "re-check" else null,
                            item.optString("check").ifEmpty { null }).joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        // Under the name, not beside it: three chips next to a long skill squeezed the text to a sliver on a phone.
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                            Planner.RATINGS.forEach { r ->
                                val on = item.optString("rating") == r
                                // Tapping the rating in place takes it off again, back to Unrated.
                                FilterChip(on, { scope.launch { save(if (on) Planner.clearRating(learning, item.optString("id")) else Planner.setRating(learning, item.optString("id"), r)) } }, { Text(r.replaceFirstChar(Char::uppercase)) },
                                    enabled = enabled, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = RATING_COLOUR.getValue(r), selectedLabelColor = RATING_LABEL.getValue(r)))
                            }
                        }
                    }
                }
            }
        }
    }
    if (importing) ImportDialog(subject.ifEmpty { subjects.firstOrNull().orEmpty() }, subjects, { importing = false }) { sub, imported ->
        val (next, added) = Planner.merge(learning, sub, imported)
        if (save(next)) { chosen = sub; notice = "Checklist updated for $sub · $added new item${if (added == 1) "" else "s"}."; null } else "Could not save the checklist. Try again."
    }
}

@Composable private fun ImportDialog(defaultSubject: String, subjects: List<String>, onDismiss: () -> Unit, onImport: suspend (String, List<Planner.Imported>) -> String?) {
    var subject by rememberSaveable { mutableStateOf(defaultSubject) }
    var reply by rememberSaveable { mutableStateOf("") }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember(subject.trim()) { mutableStateOf(false) }
    FormPanel("Import checklist", onDismiss, onSave = { Planner.importChecklist(subject, reply, onImport) }) {
        Text("Give any chatbot your study design with this prompt, then paste its JSON reply. Re-importing keeps your ratings.", style = MaterialTheme.typography.bodyMedium)
        ChoiceField("Subject", subject, subjects, { subject = it }, true)
        OutlinedButton({ scope.launch { clipboard.setClipEntry(androidx.compose.ui.platform.ClipEntry(ClipData.newPlainText("Stoplight prompt", Planner.importPrompt(subject.trim())))); copied = true } },
            enabled = subject.isNotBlank()) { Icon(FolioIcons.Copy, null); Spacer(Modifier.width(FolioSpacing.dp8)); Text(if (copied) "Copied" else "Copy prompt") }
        OutlinedTextField(reply, { reply = it }, Modifier.fillMaxWidth(), label = { Text("Chatbot reply (JSON)") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(autoCorrectEnabled = false), minLines = 4, maxLines = 10)
    }
}

// ---- Goals --------------------------------------------------------------------------------------

@Composable private fun GoalsTab(learning: JSONObject, subjects: List<String>, exams: List<com.folio.notes.progress.LoggedExam>, atar: JSONArray?,
    references: List<com.folio.notes.progress.ExamReference>, enabled: Boolean, save: suspend (JSONObject) -> Boolean) {
    val vtac by rememberVtacData()
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val active = remember(learning) { Planner.goals(learning, false) }
    val archived = remember(learning) { Planner.goals(learning, true) }
    val today = LocalDate.now().toString()
    val progressOf = remember(active, exams, atar, references, vtac) {
        active.associate { it.optString("id") to Planner.goalProgress(it, exams, atar, references, vtac) }
    }
    LazyColumn(Modifier.fillMaxSize().guardUiTouches(), contentPadding = PaddingValues(FolioDestinationInset, FolioSpacing.dp12, FolioDestinationInset, 120.dp),
        verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
        if (active.isNotEmpty()) item {
            val stats = active.map { progressOf.getValue(it.optString("id")) }
            StatTiles(listOf(StatTileData(FolioIcons.Flag, "${active.size}", "Active goals"),
                StatTileData(FolioIcons.Trophy, "${active.zip(stats).count { (g, p) -> p.current != null && p.current >= g.getDouble("target") }}", "Reached"),
                StatTileData(FolioIcons.Chart, "${stats.map { it.progress }.average().toInt()}%", "Average progress")))
        }
        if (active.isEmpty()) item { EmptyState(FolioIcons.Flag, "No goals yet", "Add a target to see your current baseline and the gap to close. Goals show direction, not guaranteed outcomes.") {
            Button({ adding = true }, enabled = enabled) { Icon(FolioIcons.Plus, null); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Set a goal") }
        } }
        else item { Button({ adding = true }, enabled = enabled) { Icon(FolioIcons.Plus, null); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Set a goal") } }
        items(active, key = { it.optString("id") }) { goal ->
            val progress = progressOf.getValue(goal.optString("id"))
            val reached = progress.current != null && progress.current >= goal.getDouble("target")
            val expired = !reached && goal.optString("deadline") < today
            PlannerCard {
                Text("${goal.optString("subject").let { if (it.isEmpty()) "" else "$it · " }}${Planner.kindLabel(goal.optString("kind"))}", style = MaterialTheme.typography.titleMedium)
                Text("Target ${mark(goal.getDouble("target"))} by ${goal.optString("deadline")} · " +
                    if (expired) "Expired" else if (reached) "Reached" else progress.gap?.let { "${"%.1f".format(it)} to go" } ?: "Needs baseline",
                    style = MaterialTheme.typography.bodySmall, color = if (expired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp16)) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator({ (progress.progress / 100).toFloat().coerceIn(0f, 1f) }, Modifier.size(72.dp), strokeWidth = 8.dp,
                            color = if (reached) RATING_COLOUR.getValue("green") else MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
                        Text("${progress.progress.toInt()}%", style = MaterialTheme.typography.labelLarge)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                        Text("${progress.label}: ${progress.current?.let { "%.1f".format(it) } ?: "—"} / ${mark(goal.getDouble("target"))}", style = MaterialTheme.typography.bodyMedium)
                        Text(progress.evidence, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton({ editing = goal }, enabled = enabled) { Text("Edit") }
                    TextButton({ scope.launch { save(Planner.edit(learning, "goals", goal.optString("id")) { it.put("archivedAt", com.folio.notes.mistakes.isoTime()) }) } }, enabled = enabled) { Text("Archive") }
                }
            }
        }
        if (archived.isNotEmpty()) {
            item { SectionHeader("Archived") }
            items(archived, key = { "a:" + it.optString("id") }) { goal ->
                PlannerRow("${goal.optString("subject").let { if (it.isEmpty()) "" else "$it · " }}${Planner.kindLabel(goal.optString("kind"))}", "Target ${mark(goal.getDouble("target"))}") {
                    TextButton({ scope.launch { save(Planner.edit(learning, "goals", goal.optString("id")) { it.remove("archivedAt") }) } }, enabled = enabled) { Text("Restore") }
                }
            }
        }
    }
    if (adding || editing != null) GoalDialog(editing, subjects, { adding = false; editing = null }) { kind, subject, target, deadline ->
        val source = editing
        val next = if (source == null) Planner.append(learning, "goals", listOf(Planner.newGoal(kind, subject, target, deadline)))
        else Planner.edit(learning, "goals", source.optString("id")) {
            it.put("kind", kind).put("target", target).put("deadline", deadline)
            if (kind == "atar") it.remove("subject") else it.put("subject", subject.trim())
        }
        if (save(next)) null else "Could not save the goal. Try again."
    }
}

@Composable private fun GoalDialog(source: JSONObject?, subjects: List<String>, onDismiss: () -> Unit, onSave: suspend (String, String, Double, String) -> String?) {
    var kind by rememberSaveable { mutableStateOf(source?.optString("kind") ?: "exam-percentage") }
    var subject by rememberSaveable { mutableStateOf(source?.optString("subject") ?: subjects.firstOrNull().orEmpty()) }
    var target by rememberSaveable { mutableStateOf(source?.optDouble("target")?.let(::mark) ?: "80") }
    var deadline by rememberSaveable { mutableStateOf(source?.optString("deadline") ?: LocalDate.now().plusMonths(3).toString()) }
    FormPanel(if (source == null) "Set a goal" else "Edit goal", onDismiss, onSave = {
        Planner.validateGoal(kind, subject, target.toDoubleOrNull(), deadline.trim()) ?: onSave(kind, subject, target.toDouble(), deadline.trim())
    }) {
        ChoiceField("Measure", Planner.kindLabel(kind), Planner.GOAL_KINDS.map { it.second }, { label ->
            kind = Planner.GOAL_KINDS.first { it.second == label }.first
            target = when (kind) { "study-score" -> "40"; "atar" -> "90"; else -> "80" }
        })
        if (kind != "atar") ChoiceField("Subject", subject, subjects, { subject = it }, true)
        Row2 {
            Field("Target", target, Modifier.weight(1f), true, imeAction = ImeAction.Next) { target = it }
            DateField("By", deadline, Modifier.weight(1f)) { deadline = it }
        }
    }
}

// ---- Study score and ATAR -----------------------------------------------------------------------

/** The bundled 275 KB VTAC table, decoded once per process instead of on every visit to the Score tab. */
@Volatile private var vtacCache: StudyScore.VtacData? = null

@Composable private fun rememberVtacData(): State<StudyScore.VtacData?> {
    val context = LocalContext.current
    return produceState(vtacCache) {
        if (value == null) value = withContext(Dispatchers.IO) { runCatching { StudyScore.VtacData.decode(context.assets.open("planner/vtac-scaling.json").bufferedReader().use { it.readText() }) }.getOrNull() }
            ?.also { vtacCache = it }
    }
}

@Composable private fun ScoreTab(exams: List<com.folio.notes.progress.LoggedExam>, sacs: List<JSONObject>, references: List<com.folio.notes.progress.ExamReference>,
    saved: List<JSONObject>, enabled: Boolean, save: suspend (List<JSONObject>) -> Boolean) {
    val vtac by rememberVtacData()
    val subjects = remember(exams) { exams.map { it.subject }.distinct().sorted() }
    var picked by rememberSaveable { mutableStateOf("") }
    val subject = if (picked in subjects) picked else subjects.firstOrNull().orEmpty()
    var sacText by rememberSaveable(subject) { mutableStateOf("") }
    var weightText by rememberSaveable(subject) { mutableStateOf(StudyScore.defaultExamWeight(subject).toInt().toString()) }
    val inputs = remember(subject, sacText, weightText) { scoreInputs(subject, sacText, weightText) }
    val prediction = remember(subject, exams, references, inputs) {
        if (subject.isEmpty() || !inputs.valid) null else StudyScore.predict(subject, exams, references, inputs.sacPercentile, inputs.examWeight!!)
    }
    val scaled = remember(prediction, vtac) { prediction?.let { p -> vtac?.let { StudyScore.scaled(p.studyScore.toDouble(), subject, it) } } }
    LazyColumn(Modifier.fillMaxSize().guardUiTouches(), contentPadding = PaddingValues(FolioDestinationInset, FolioSpacing.dp12, FolioDestinationInset, 120.dp),
        verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
        if (subjects.isEmpty()) item { EmptyState(FolioIcons.Sigma, "No study score yet", "Log an exam in Progress to estimate a study score. Predictions use the VCAA grade distribution for each paper.") }
        else {
            item { SectionHeader("Study score", "From your logged papers and each paper's VCAA grade distribution") }
            item { ChoiceField("Subject", subject, subjects, { picked = it }) }
            item { Row2 {
                Field("SAC percentile (optional)", sacText, Modifier.weight(1f), true, inputs.sacError) { sacText = it }
                if (inputs.fixedWeight) Field("Exam weight %", inputs.examWeight!!.toInt().toString(), Modifier.weight(1f), true, readOnly = true,
                    supporting = "Fixed: Exam 1 and Exam 2 are weighted separately below.") {}
                else Field("Exam weight %", weightText, Modifier.weight(1f), true, inputs.weightError) { weightText = it }
            } }
            if (sacs.any { it.optString("subject").equals(subject, true) && Planner.isCompleted(it) }) item {
                Text("Your SAC marks are percentages of the marks, not statewide percentiles; enter a percentile only if you know where you sit in your cohort.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!inputs.valid) item { EmptyHint("Fix the highlighted field to see a prediction.") }
            else if (prediction == null) item { EmptyHint("None of your $subject papers match a VCAA grade distribution yet.") }
            else item {
                Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                ProgressHero {
                    Text("Predicted raw study score", style = MaterialTheme.typography.labelLarge)
                    Text("${prediction.studyScore}", style = MaterialTheme.typography.displayMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                        StatusPill("Likely ${prediction.low}–${prediction.high}"); StatusPill("${prediction.confidence.replaceFirstChar(Char::uppercase)} confidence")
                    }
                    scaled?.let { Text("Scaled ≈ ${"%.1f".format(it.scaled)} (${"%.1f".format(it.min)}–${"%.1f".format(it.max)} across ${it.years.size} year${if (it.years.size == 1) "" else "s"} of VTAC reports)") }
                }
                PlannerCard {
                    Text("Combined percentile ${"%.1f".format(prediction.combinedPercentile)} · exams ${"%.1f".format(prediction.examPercentile)} (${prediction.examWeightPercent.toInt()}%) · school work ${"%.1f".format(prediction.sacPercentile)}",
                        style = MaterialTheme.typography.bodySmall)
                    prediction.components.forEach {
                        com.folio.notes.progress.MeterRow(it.label, "${"%.1f".format(it.percentile)}", (it.percentile / 100).toFloat(),
                            if (it.projected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            "${it.weightPercent.toInt()}% weight · ${if (it.projected) "projected from your other papers" else "${it.evidenceCount} paper${if (it.evidenceCount == 1) "" else "s"}"}")
                    }
                    if (prediction.approximated > 0) Text("${prediction.approximated} result${if (prediction.approximated == 1) "" else "s"} compared with a different year's distribution.", style = MaterialTheme.typography.bodySmall)
                    if (prediction.excluded > 0) Text("${prediction.excluded} paper${if (prediction.excluded == 1) "" else "s"} could not be matched and ${if (prediction.excluded == 1) "is" else "are"} ignored.", style = MaterialTheme.typography.bodySmall)
                    Text("An estimate from past grade distributions, not a guaranteed result.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } }
            }
        }
        vtac?.let { data -> atarItems(data, exams, references, saved, enabled, save) }
    }
}

private fun LazyListScope.atarItems(data: StudyScore.VtacData, exams: List<com.folio.notes.progress.LoggedExam>, references: List<com.folio.notes.progress.ExamReference>,
    saved: List<JSONObject>, enabled: Boolean, save: suspend (List<JSONObject>) -> Boolean) {
    item(key = "atar") { AtarEstimator(data, exams, references, saved, enabled, save) }
}

@Composable private fun AtarEstimator(data: StudyScore.VtacData, exams: List<com.folio.notes.progress.LoggedExam>, references: List<com.folio.notes.progress.ExamReference>,
    saved: List<JSONObject>, enabled: Boolean, save: suspend (List<JSONObject>) -> Boolean) {
    val years = remember(data) { data.atar.map { it.year }.filter { y -> data.scaling.any { it.year == y } }.sortedDescending() }
    var year by rememberSaveable { mutableIntStateOf(years.firstOrNull() ?: 0) }
    var rowsRaw by rememberSaveable { mutableStateOf("[]") }
    val rows = remember(rowsRaw) { JSONArray(rowsRaw).objects() }
    val studies = remember(data, year) { data.scaling.filter { it.year == year }.sortedBy { it.studyName } }
    val predictions = remember(exams, references) { StudyScore.atarPredictions(exams, references) }
    val scope = rememberCoroutineScope()
    fun update(next: List<JSONObject>) { rowsRaw = JSONArray(next).toString() }
    val checks = remember(rows, year, studies, predictions) { rows.map { checkAtarRow(it, year, studies, predictions) } }
    val results = remember(checks) { checks.mapNotNull { it.result } }
    val estimate = remember(results, year) { StudyScore.estimateAtar(results, year, data) }
    var saving by remember { mutableStateOf(false) }
    val saveFlight = remember { SingleFlight { saving = it } }
    var savedOk by remember(estimate) { mutableStateOf<Boolean?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
        SectionHeader("ATAR estimate", "Add at least four Unit 3/4 studies including an English-group study. Choose a Focal prediction or enter a raw score from 20 to 50.")
        Box(Modifier.widthIn(max = 320.dp)) { ChoiceField("Scaling year", year.toString(), years.map { it.toString() }, { year = it.toInt() }) }
        rows.forEachIndexed { index, row ->
            val ref = studies.find { it.code == row.optString("code") }
            val predicted = ref?.let { predictions[StudyScore.studyKey(it.studyName)] }
            PlannerCard {
                ChoiceField("Study", ref?.studyName.orEmpty(), studies.map { it.studyName }, { name ->
                    update(rows.mapIndexed { i, r -> if (i == index) JSONObject(r.toString()).put("code", studies.first { it.studyName == name }.code) else r }) })
                if (predicted != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(row.optBoolean("usePrediction"), modifier = Modifier.semantics { contentDescription = "Use predicted score for ${ref?.studyName.orEmpty()} ($predicted)" }, onCheckedChange = { on -> update(rows.mapIndexed { i, r -> if (i == index) JSONObject(r.toString()).put("usePrediction", on) else r }) })
                    Spacer(Modifier.width(FolioSpacing.dp8)); Text("Use predicted score ($predicted)")
                }
                if (!row.optBoolean("usePrediction") || predicted == null) Field("Raw study score", row.optString("raw"), number = true) { v ->
                    update(rows.mapIndexed { i, r -> if (i == index) JSONObject(r.toString()).put("raw", v) else r }) }
                checks[index].problem?.let { Text(it, style = MaterialTheme.typography.bodySmall,
                    color = if (checks[index].incomplete) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error) }
                TextButton({ update(rows.filterIndexed { i, _ -> i != index }) }) { Text("Remove") }
            }
        }
        OutlinedButton({ update(rows + JSONObject().put("id", java.util.UUID.randomUUID().toString()).put("code", studies.firstOrNull()?.code.orEmpty())
            .put("raw", "").put("usePrediction", true)) }, enabled = studies.isNotEmpty()) { Icon(FolioIcons.Plus, null); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Add study") }
        estimate?.let { e ->
            ProgressHero {
                Text("Estimated ATAR", style = MaterialTheme.typography.labelLarge)
                Text(e.label, style = MaterialTheme.typography.displayMedium)
                Row { StatusPill("Aggregate ${"%.2f".format(e.aggregate)}") }
            }
            PlannerCard {
                val top = maxOf(1.0, e.primary.maxOfOrNull { it.contribution } ?: 1.0)
                e.primary.forEach { com.folio.notes.progress.MeterRow(it.result.studyName, "%.1f".format(it.contribution), (it.contribution / top).toFloat(),
                    supporting = "${it.role} · raw ${it.result.raw.toString().removeSuffix(".0")}") }
                e.increments.forEach { com.folio.notes.progress.MeterRow(it.result.studyName, "+%.2f".format(it.contribution), (it.contribution / top).toFloat(),
                    MaterialTheme.colorScheme.tertiary, "Increment (10%)") }
                if (results.size < rows.size) Text("${countOf(rows.size - results.size, "study", "studies")} not counted: see the note on each.", style = MaterialTheme.typography.bodySmall)
                Button({ scope.launch { saveFlight.run { savedOk = save(listOf(JSONObject().put("id", java.util.UUID.randomUUID().toString()).put("year", year).put("rows", JSONArray(rows))
                    .put("atarLabel", e.label).put("aggregate", e.aggregate).put("savedAt", com.folio.notes.mistakes.isoTime())) + saved) } } },
                    enabled = enabled && !saving) { Text(if (saving) "Saving…" else "Save estimate") }
                savedOk?.let { ok -> Text(if (ok) "Estimate saved." else "Could not save the estimate. Try again.", Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodySmall, color = if (ok) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error) }
            }
        } ?: if (rows.isNotEmpty()) Text("Not enough counted studies yet: ${results.size} of ${rows.size} counted; an estimate needs four, including an English-group study.",
            style = MaterialTheme.typography.bodySmall) else Unit
        if (saved.isNotEmpty()) {
            val history = saved.reversed().mapNotNull { s -> s.optString("atarLabel").toDoubleOrNull()?.let { "${s.optString("savedAt").take(10)} · ${s.optInt("year")} scaling" to it } }
            if (history.size >= 2) ScoreTrend("ATAR over time", history, "Your saved estimates, oldest first", icon = FolioIcons.Chart)
            SectionHeader("Saved estimates")
            saved.forEach { s -> PlannerRow("ATAR ${s.optString("atarLabel")}", "${s.optInt("year")} scaling · saved ${s.optString("savedAt").take(10)}") {
                TextButton({ scope.launch { save(saved.filter { it.optString("id") != s.optString("id") }) } }, enabled = enabled) { Text("Delete") }
            } }
        }
    }
}
