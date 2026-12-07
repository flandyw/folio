@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.folio.notes.mistakes

import androidx.compose.foundation.selection.toggleable
import com.folio.notes.ui.FolioIcons
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.folio.notes.input.guardUiTouches
import com.folio.notes.input.longPressAction
import com.folio.notes.input.rememberLongPressGuard
import com.folio.notes.mistakes.review.MistakePracticeHub
import com.folio.notes.mistakes.review.MistakeReviewPreferences
import com.folio.notes.mistakes.review.PracticeConfetti
import com.folio.notes.mistakes.review.PracticeProgress
import com.folio.notes.mistakes.sync.ExamContext
import com.folio.notes.ui.FolioMenuItem
import com.folio.notes.ui.FolioMenuPopover
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/** How the due queue (and therefore the next session) is ordered. */
internal enum class TodayOrder(val label: String, val icon: ImageVector) {
    OLDEST("Oldest", FolioIcons.History),
    NEWEST("Newest", FolioIcons.History),
    SHUFFLE("Shuffle", FolioIcons.Shuffle),
}

/** Session lengths offered on Today; [Int.MAX_VALUE] is "every due question". */
internal val TodaySessionSizes = listOf(5, 10, 20, Int.MAX_VALUE)

/** Everything Today shows. The due lists are already narrowed to [focus] and ordered. */
internal data class TodayContent(
    val stats: TodayStats,
    val progress: PracticeProgress,
    /** Wire names of the ratings given in the session just finished. */
    val ratings: List<String>,
    val mistakes: List<ExamTrackMistake>,
    val preferences: MistakeReviewPreferences,
    val sessionXP: Int,
    val feedback: String?,
    val celebration: Int,
    val totalCards: Int,
    val allDue: Int,
    val overdue: List<ExamTrackMistake>,
    val dueToday: List<ExamTrackMistake>,
    val resume: List<ExamTrackMistake>,
    val subjects: List<Pair<String, Int>>,
    val focus: String,
    val limit: Int,
    val order: TodayOrder,
    val completed: Int?,
    val pending: Int,
    val contexts: Map<String, ExamContext>,
    val schedules: Map<String, MistakeSchedule>,
    val attempts: Map<String, Int>,
    val working: Boolean,
    val now: Long,
    val recordStudy: Boolean,
) {
    val due get() = overdue.size + dueToday.size
    val sessionSize get() = minOf(due, limit)
}

internal class TodayActions(
    val onStart: () -> Unit,
    val onRecordStudy: (Boolean) -> Unit,
    val onMission: (List<ExamTrackMistake>, Boolean) -> Unit,
    val onRoutine: () -> Unit,
    val onPreferences: (MistakeReviewPreferences) -> Unit,
    val onBrowse: () -> Unit,
    val onFocus: (String) -> Unit,
    val onLimit: (Int) -> Unit,
    val onOrder: (TodayOrder) -> Unit,
    val onDismissSummary: () -> Unit,
    val onOpen: (ExamTrackMistake) -> Unit,
    val onPractice: (ExamTrackMistake) -> Unit,
    val onDelete: (ExamTrackMistake) -> Unit,
)

/**
 * The Today destination. It answers three questions in order: what should I do now (the session
 * card with one primary action), what is waiting (the queue), and how am I doing (today, streak,
 * the week ahead). Wide windows keep the session card and progress in a fixed side pane beside a
 * multi-column queue; narrower windows stack them in one scrolling list.
 */
@Composable
internal fun MistakesTodayView(
    content: TodayContent,
    actions: TodayActions,
    wide: Boolean,
    columns: Int,
    inset: Dp,
    bottomPadding: Dp,
    listState: LazyGridState,
    modifier: Modifier = Modifier,
) {
    val gap = FolioSpacing.dp12
    var forecastDate by remember { mutableStateOf<LocalDate?>(null) }
    val openForecast: (LocalDate) -> Unit = { forecastDate = it }
    val selectedDay = forecastDate?.let { date ->
        content.stats.laterToday.takeIf { it.date == date } ?: content.stats.week.find { it.date == date }
    }
    if (selectedDay != null) {
        ForecastDayDialog(selectedDay, content.mistakes, content.schedules, onDismiss = { forecastDate = null }) { mistake ->
            forecastDate = null
            actions.onOpen(mistake)
        }
    }
    if (wide) BoxWithConstraints(modifier.fillMaxSize()) {
        val pane = (maxWidth * .4f).coerceIn(360.dp, 480.dp)
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.width(pane).fillMaxHeight().verticalScroll(rememberScrollState())
                    .padding(start = inset, bottom = inset + bottomPadding),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                TodaySessionCard(content, actions)
                TodayStatsRow(content.stats, content.totalCards)
                TodayForecast(content.stats, openForecast)
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(320.dp),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                state = listState,
                contentPadding = PaddingValues(start = FolioSpacing.dp24, end = inset, bottom = inset + bottomPadding),
                verticalArrangement = Arrangement.spacedBy(gap),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) { todayQueue(content, actions, showEmpty = true) }
        }
    } else LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = inset, end = inset, bottom = inset + bottomPadding),
        verticalArrangement = Arrangement.spacedBy(gap),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        if (columns > 1) span {
            // Portrait tablets: the session card and the progress column share the first row.
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                TodaySessionCard(content, actions, Modifier.weight(1.15f))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap)) {
                    TodayStatsRow(content.stats, content.totalCards)
                    TodayForecast(content.stats, openForecast)
                }
            }
        } else {
            span { TodaySessionCard(content, actions) }
            span { TodayStatsRow(content.stats, content.totalCards) }
        }
        todayQueue(content, actions, showEmpty = false)
        if (columns == 1) span { TodayForecast(content.stats, openForecast, Modifier.padding(top = FolioSpacing.dp8)) }
    }
}

private fun LazyGridScope.span(content: @Composable () -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }) { content() }
}

// ---- Queue -------------------------------------------------------------------------------------

private fun LazyGridScope.todayQueue(content: TodayContent, actions: TodayActions, showEmpty: Boolean) {
    @Composable fun Card(m: ExamTrackMistake, resume: Boolean, kind: QueueKind) = TodayQueueCard(
        m, content.contexts[m.attemptId], content.schedules[m.id], kind, resume,
        content.attempts[m.id] ?: 0, content.working, content.now,
        onOpen = { actions.onOpen(m) }, onPractice = { actions.onPractice(m) }, onDelete = { actions.onDelete(m) },
    )
    val resumeIds = content.resume.map { it.id }.toSet()
    if (content.resume.isNotEmpty()) {
        span { QueueHeading("Continue where you left off", content.resume.size, FolioIcons.EditNote) }
        items(content.resume, key = { "resume-${it.id}" }) { Card(it, true, QueueKind.RESUME) }
    }
    if (content.overdue.isNotEmpty()) {
        span { QueueHeading("Overdue", content.overdue.size, FolioIcons.CalendarOff, urgent = true) }
        items(content.overdue, key = { "overdue-${it.id}" }) { Card(it, it.id in resumeIds, QueueKind.OVERDUE) }
    }
    if (content.dueToday.isNotEmpty()) {
        span { QueueHeading("Due today", content.dueToday.size, FolioIcons.Today) }
        items(content.dueToday, key = { "today-${it.id}" }) { Card(it, it.id in resumeIds, QueueKind.DUE) }
    }
    if (showEmpty && content.due == 0 && content.resume.isEmpty()) span { QueueEmpty(content, actions.onBrowse) }
}

private enum class QueueKind { RESUME, OVERDUE, DUE }

@Composable
private fun QueueHeading(title: String, count: Int, icon: ImageVector, urgent: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(top = FolioSpacing.dp12, bottom = FolioSpacing.dp2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8),
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = if (urgent) scheme.error else scheme.primary)
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium,
            color = if (urgent) scheme.error else scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Surface(shape = CircleShape, color = if (urgent) scheme.errorContainer else scheme.secondaryContainer,
            contentColor = if (urgent) scheme.onErrorContainer else scheme.onSecondaryContainer) {
            Text("$count", Modifier.padding(horizontal = FolioSpacing.dp10, vertical = FolioSpacing.dp2),
                style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** A compact, scannable queue row: state badge, question, one line of facts and a play action. */
@Composable
private fun TodayQueueCard(
    mistake: ExamTrackMistake, context: ExamContext?, schedule: MistakeSchedule?, kind: QueueKind, resume: Boolean,
    attempts: Int, working: Boolean, now: Long, onOpen: () -> Unit, onPractice: () -> Unit, onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val hold = rememberLongPressGuard()
    val overdueDays = schedule?.let { runCatching { MistakeScheduler.overdueDays(it.dueAt, now) }.getOrNull() } ?: 0L
    // The badge's shape and colour both carry the card's state, so neither is needed alone.
    val (badgeShape, badgeColor, badgeContent) = when (kind) {
        QueueKind.RESUME -> Triple(MaterialShapes.Cookie4Sided.toShape(), scheme.tertiaryContainer, scheme.onTertiaryContainer)
        QueueKind.OVERDUE -> Triple(MaterialShapes.SoftBurst.toShape(), scheme.errorContainer, scheme.onErrorContainer)
        QueueKind.DUE -> Triple(MaterialShapes.Cookie9Sided.toShape(), scheme.secondaryContainer, scheme.onSecondaryContainer)
    }
    val where = listOfNotNull(mistake.subjectFor(context?.subject), context?.paper).filter { it.isNotBlank() }.joinToString(" · ")
        .ifBlank { if (mistake.attemptId.isEmpty()) "Uncategorised" else "Focal question" }
    val facts = buildList {
        schedule?.let { add(dueLabel(it.dueAt, now)) }
        mistake.marksLost?.let { add("−${trimMark(it)} ${if (it == 1.0) "mark" else "marks"}") }
        if (attempts > 0) add(countLabel(attempts, "attempt"))
        mistake.category.takeIf { it.isNotBlank() }?.let(::add)
        mistake.topic?.let(::add)
        mistake.difficultyLabel?.let(::add)
    }.joinToString(" · ")
    Box {
        Card(
            onClick = hold.click(onOpen),
            shape = FolioShapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth().longPressAction(hold) { menu = true },
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = FolioSpacing.dp16, top = FolioSpacing.dp16, bottom = FolioSpacing.dp16, end = FolioSpacing.dp8),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp16),
            ) {
                ShapeBadge(badgeShape, badgeColor, badgeContent, Modifier.size(48.dp)) {
                    when {
                        kind == QueueKind.RESUME -> Icon(FolioIcons.EditNote, null, Modifier.size(22.dp))
                        kind == QueueKind.OVERDUE && overdueDays > 0 ->
                            Text("${overdueDays}d", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        else -> Icon(FolioIcons.Today, null, Modifier.size(22.dp))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp2)) {
                    Text(where, style = MaterialTheme.typography.labelMedium, color = scheme.primary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(mistake.question, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (facts.isNotEmpty()) Text(facts, style = MaterialTheme.typography.labelMedium,
                        color = if (kind == QueueKind.OVERDUE) scheme.error else scheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FilledTonalIconButton(hold.click(onPractice), enabled = !working, shapes = IconButtonDefaults.shapes()) {
                    Icon(if (resume) FolioIcons.Pen else FolioIcons.Play,
                        if (resume) "Continue this question" else "Practise this question")
                }
            }
        }
        FolioMenuPopover(menu, { menu = false }, modifier = Modifier.guardUiTouches(), title = "Review card") {
            FolioMenuItem({ Text("Open details") }, { menu = false; onOpen() }, leadingIcon = { Icon(FolioIcons.Forward, null) })
            FolioMenuItem(
                { Text(if (resume) "Continue review" else "Practise this question") },
                { menu = false; onPractice() },
                leadingIcon = { Icon(FolioIcons.Pen, null) },
            )
            FolioMenuItem({ Text("Delete card") }, { menu = false; onDelete() }, leadingIcon = { Icon(FolioIcons.Delete, null) }, destructive = true)
        }
    }
}

@Composable
private fun QueueEmpty(content: TodayContent, onBrowse: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(vertical = FolioSpacing.dp32, horizontal = FolioSpacing.dp24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12),
    ) {
        ShapeBadge(MaterialShapes.Cookie12Sided.toShape(), scheme.secondaryContainer, scheme.onSecondaryContainer, Modifier.size(112.dp)) {
            Icon(if (content.totalCards == 0) FolioIcons.School else FolioIcons.CheckAll, null, Modifier.size(44.dp))
        }
        Text(if (content.totalCards == 0) "Your queue starts here" else "The queue is clear",
            style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            if (content.totalCards == 0) "Questions you log in Focal appear here once they sync."
            else "Questions return here when their next review is due.",
            style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        if (content.totalCards > 0) TextButton(onBrowse, shapes = ButtonDefaults.shapes()) {
            Text("Browse the library"); Spacer(Modifier.width(FolioSpacing.dp8))
            Icon(FolioIcons.Forward, null, Modifier.size(18.dp))
        }
    }
}

// ---- Session card ------------------------------------------------------------------------------

@Composable
private fun TodaySessionCard(content: TodayContent, actions: TodayActions, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Box {
    Surface(Modifier.fillMaxWidth(), shape = FolioShapes.panel, color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer) {
        Column(Modifier.padding(FolioSpacing.dp24), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp16)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = content.recordStudy, role = Role.Switch, onValueChange = actions.onRecordStudy), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                Column(Modifier.weight(1f)) {
                    Text("Record in Study timer", style = MaterialTheme.typography.titleSmall)
                    Text("One session, a block for each question", style = MaterialTheme.typography.bodySmall)
                }
                Switch(content.recordStudy, null)
            }
            content.completed?.let { SessionDone(it, ratingTally(content.ratings), content.pending, actions.onDismissSummary) }
            if (content.completed != null) {
                if (content.sessionXP > 0) Text("+${content.sessionXP} XP this session", style = MaterialTheme.typography.titleMedium)
                content.feedback?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp16)) {
                TodayRing(content)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                    Text(
                        when {
                            content.completed != null && content.due > 0 -> "Ready for another round?"
                            content.completed != null -> "A round well spent"
                            content.totalCards == 0 -> "Turn mistakes into understanding"
                            content.due == 0 -> "You're all caught up"
                            else -> "Your next practice round"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        when {
                            content.totalCards == 0 -> "Log a mistake in Focal, then sync to practise it here."
                            content.due == 0 -> content.stats.nextDueAt?.let { "Next up: ${dueLabel(it, content.now).replaceFirstChar(Char::lowercase)}" }
                                ?: "Nothing else is scheduled yet."
                            else -> buildList {
                                if (content.overdue.isNotEmpty()) add("${content.overdue.size} overdue")
                                if (content.dueToday.isNotEmpty()) add("${content.dueToday.size} due today")
                                if (content.focus.isNotBlank()) add(content.focus)
                            }.joinToString(" · ")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onPrimaryContainer.copy(alpha = .8f),
                    )
                }
            }
            if (content.due > 0) {
                if (content.subjects.size > 1) ChoiceSection("Focus") {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                        FilterChip(content.focus.isBlank(), { actions.onFocus("") }, { Text("All · ${content.allDue}") })
                        content.subjects.forEach { (subject, count) ->
                            FilterChip(content.focus == subject, { actions.onFocus(if (content.focus == subject) "" else subject) },
                                { Text("$subject · $count", maxLines = 1) })
                        }
                    }
                }
                ChoiceSection("Session length") {
                    ConnectedChoice((TodaySessionSizes + content.preferences.practiceTarget).distinct().sorted(), content.limit, actions.onLimit,
                        label = { if (it == Int.MAX_VALUE) "All" else "$it" })
                }
                ChoiceSection("Order") {
                    ConnectedChoice(TodayOrder.entries, content.order, actions.onOrder, label = { it.label }, icon = { it.icon })
                }
                Button(
                    actions.onStart,
                    enabled = !content.working,
                    modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight),
                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                    contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
                ) {
                    if (content.working) LoadingIndicator(Modifier.size(24.dp))
                    else Icon(FolioIcons.Play, null, Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)))
                    Spacer(Modifier.width(FolioSpacing.dp8))
                    Text(
                        when {
                            content.working -> "Opening your page…"
                            content.sessionSize == 1 -> "Start 1 question"
                            else -> "Start ${content.sessionSize} questions"
                        },
                        style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                    )
                }
            } else if (content.totalCards > 0) FilledTonalButton(actions.onBrowse, shapes = ButtonDefaults.shapes()) {
                Text("Browse the library"); Spacer(Modifier.width(FolioSpacing.dp8))
                Icon(FolioIcons.Forward, null, Modifier.size(18.dp))
            }
        }
    }
        PracticeConfetti(content.celebration, content.preferences.practiceEffects, content.preferences.practiceFinish, Modifier.matchParentSize())
    }
    MistakePracticeHub(content, actions)
    }
}

/** Today's progress: reviewed today against everything that was due, with the count left inside. */
@Composable
private fun TodayRing(content: TodayContent) {
    val scheme = MaterialTheme.colorScheme
    val done = content.progress.todayCount
    val goal = content.preferences.practiceTarget
    val target = (done.toFloat() / goal).coerceAtMost(1f)
    val progress by animateFloatAsState(target, MaterialTheme.motionScheme.slowSpatialSpec(), label = "today")
    val description = when {
        content.totalCards == 0 -> "No questions yet"
        done >= goal -> "Daily practice target reached"
        else -> "$done of $goal daily practice cards reviewed"
    }
    Box(Modifier.size(96.dp).clearAndSetSemantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        if (content.totalCards == 0) {
            ShapeBadge(MaterialShapes.Cookie9Sided.toShape(), scheme.primary, scheme.onPrimary, Modifier.fillMaxSize()) {
                Icon(FolioIcons.School, null, Modifier.size(40.dp))
            }
        } else if (done >= goal) {
            ShapeBadge(MaterialShapes.Sunny.toShape(), scheme.primary, scheme.onPrimary, Modifier.fillMaxSize()) {
                Icon(FolioIcons.Check, null, Modifier.size(44.dp))
            }
        } else {
            CircularWavyProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxSize(),
                color = scheme.primary,
                trackColor = scheme.surface.copy(alpha = .6f),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$done/$goal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("today", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun SessionDone(completed: Int, tally: String, pending: Int, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = FolioShapes.extraLarge, color = scheme.tertiaryContainer, contentColor = scheme.onTertiaryContainer) {
        Row(
            Modifier.fillMaxWidth().padding(start = FolioSpacing.dp12, top = FolioSpacing.dp12, bottom = FolioSpacing.dp12, end = FolioSpacing.dp4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12),
        ) {
            ShapeBadge(MaterialShapes.Sunny.toShape(), scheme.tertiary, scheme.onTertiary, Modifier.size(40.dp)) {
                Icon(FolioIcons.Check, null, Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("Session complete", style = MaterialTheme.typography.titleSmall)
                Text(
                    "${countLabel(completed, "question")} reviewed · " +
                        if (pending > 0) "$pending waiting to sync" else "everything is saved",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (tally.isNotEmpty()) Text(tally, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
            IconButton(onDismiss, shapes = IconButtonDefaults.shapes()) { Icon(FolioIcons.Close, "Dismiss") }
        }
    }
}

@Composable
private fun ChoiceSection(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp6)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .8f))
        content()
    }
}

/** M3 Expressive connected button group behaving as a single-choice selector. */
@Composable
private fun <T> ConnectedChoice(
    options: List<T>, selected: T, onSelect: (T) -> Unit, label: (T) -> String,
    icon: ((T) -> ImageVector)? = null,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { index, option ->
            ToggleButton(
                checked = option == selected,
                onCheckedChange = { onSelect(option) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = FolioSpacing.dp8),
            ) {
                icon?.let { Icon(it(option), null, Modifier.size(18.dp)); Spacer(Modifier.width(FolioSpacing.dp6)) }
                Text(label(option), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ---- Progress ----------------------------------------------------------------------------------

@Composable
private fun TodayStatsRow(stats: TodayStats, total: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
        StatTile(FolioIcons.CheckCircle, "${stats.reviewedToday}", "Reviewed today", Modifier.weight(1f).fillMaxHeight())
        StatTile(FolioIcons.Flame, "${stats.streak}", "Day streak",
            Modifier.weight(1f).fillMaxHeight())
        StatTile(FolioIcons.Palette, "$total", "In library", Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun StatTile(icon: ImageVector, value: String, label: String, modifier: Modifier = Modifier) {
    Surface(modifier.semantics(mergeDescendants = true) {}, shape = FolioShapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The week ahead as bars: later today, then the next six days. */
@Composable
private fun TodayForecast(stats: TodayStats, onOpen: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val locale = Locale.getDefault()
    val days = listOf(stats.laterToday) + stats.week
    val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)
    val total = days.sumOf { it.count }
    val peak = days.maxOf { it.count }.coerceAtLeast(1)
    Surface(modifier.fillMaxWidth(), shape = FolioShapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Coming up", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                Text(if (total == 0) "Nothing this week" else "$total this week",
                    style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp6)) {
                days.forEachIndexed { index, day ->
                    val short = if (index == 0) "Today" else day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
                    val date = day.date.format(dateFormat)
                    val full = if (index == 0) "Later today, $date" else date
                    val count = day.count
                    val label = "$full: ${countLabel(count, "question")}"
                    val bar = Modifier.weight(1f)
                    val interaction = if (count == 0) bar else bar.clip(RoundedCornerShape(8.dp)).clickable(
                        role = Role.Button,
                        onClickLabel = "View ${countLabel(count, "question")} due ${if (index == 0) "later today" else "on $date"}",
                    ) { onOpen(day.date) }
                    val height by animateDpAsState(if (count == 0) 6.dp else 6.dp + 66.dp * (count.toFloat() / peak),
                        MaterialTheme.motionScheme.defaultSpatialSpec(), label = "bar")
                    Column(
                        interaction.clearAndSetSemantics { contentDescription = label },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4),
                    ) {
                        Text(if (count == 0) "" else "$count", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        Box(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.BottomCenter) {
                            Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(8.dp))
                                .background(when {
                                    count == 0 -> scheme.surfaceContainerHighest
                                    index == 0 -> scheme.tertiary
                                    else -> scheme.primary
                                }))
                        }
                        Text(short, style = MaterialTheme.typography.labelSmall,
                            color = if (index == 0) scheme.onSurface else scheme.onSurfaceVariant,
                            fontWeight = if (index == 0) FontWeight.SemiBold else null, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastDayDialog(
    day: TodayForecastDay,
    mistakes: List<ExamTrackMistake>,
    schedules: Map<String, MistakeSchedule>,
    onDismiss: () -> Unit,
    onOpen: (ExamTrackMistake) -> Unit,
) {
    val cards = remember(day.cardIds, mistakes, schedules) {
        val byId = mistakes.associateBy { it.id }
        day.cardIds.mapNotNull { id ->
            val mistake = byId[id] ?: return@mapNotNull null
            val schedule = schedules[id] ?: return@mapNotNull null
            mistake to schedule.dueAt
        }
    }
    val locale = Locale.getDefault()
    val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)
    val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).withZone(ZoneId.systemDefault())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(day.date.format(dateFormat)) },
        text = {
            if (cards.isEmpty()) {
                Text("No upcoming questions for this date.")
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(cards, key = { (mistake, _) -> mistake.id }) { (mistake, dueAt) ->
                        Column(
                            Modifier.fillMaxWidth().clickable(onClickLabel = "Open question") { onOpen(mistake) }
                                .padding(vertical = FolioSpacing.dp8),
                            verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp2),
                        ) {
                            Text(mistake.question, style = MaterialTheme.typography.titleMedium)
                            Text("Due ${timeFormat.format(Instant.parse(dueAt))}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun ShapeBadge(shape: Shape, color: Color, contentColor: Color, modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.clip(shape).background(color), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides contentColor) { content() }
    }
}
