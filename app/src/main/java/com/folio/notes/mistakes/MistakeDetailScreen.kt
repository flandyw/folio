@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.folio.notes.mistakes

import android.content.ClipData
import com.folio.notes.ui.FilterChip
import com.folio.notes.ui.Button
import com.folio.notes.ui.FolioIcons
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.folio.notes.mistakes.richtext.RichText
import com.folio.notes.mistakes.richtext.scaledBy
import com.folio.notes.mistakes.sync.ExamContext
import com.folio.notes.mistakes.sync.MistakeAttachmentRepository
import com.folio.notes.model.Notebook
import com.folio.notes.ui.EmptyHint
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.TextButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

// ---- Detail ----------------------------------------------------------------------------

@Composable
internal fun MistakeDetailCard(
    mistake: ExamTrackMistake, context: ExamContext?, schedule: MistakeSchedule?,
    due: Boolean, working: Boolean, userId: String, attachments: MistakeAttachmentRepository,
    attempts: List<Pair<Notebook, LocalMistakeReviewAttempt>>,
    onPractice: () -> Unit,
    onOpenAttempt: (noteId: String, pageId: String, reviewId: String, completed: Boolean) -> Unit,
    onDelete: () -> Unit = {}, now: Long = System.currentTimeMillis(),
) {
    var tab by rememberSaveable(mistake.id) { mutableIntStateOf(0) }
    var showMetadata by rememberSaveable(mistake.id) { mutableStateOf(false) }
    var showDelete by rememberSaveable(mistake.id) { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copyText = remember(mistake, context?.subject) { mistakeCopyText(mistake, context?.subject) }
    var copied by remember(mistake.id, copyText) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp16)) {
        val contextLabel = listOfNotNull(mistake.subjectFor(context?.subject), context?.title, context?.paper)
            .filter(String::isNotBlank).joinToString(" · ")
        if (contextLabel.isNotBlank()) Text(contextLabel,
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(mistake.question, Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge)
            TextButton(onClick = {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Mistake question and correction", copyText)))
                    copied = true
                }
            }, enabled = copyText.isNotEmpty()) {
                Icon(if (copied) FolioIcons.Check else FolioIcons.Copy, null, Modifier.size(18.dp))
                Spacer(Modifier.width(FolioSpacing.dp8))
                Text(if (copied) "Copied" else "Copy")
            }
        }
        // Status and the key facts in one line, so the answer to "why is this here?" never hides behind a toggle.
        val dueText = if (mistake.suspended) "Suspended in Focal" else schedule?.let { dueLabel(it.dueAt, now) } ?: "Ready to practise"
        val facts = buildList {
            add(dueText)
            mistake.marksLost?.let { lost ->
                add("−${trimMark(lost)}${mistake.totalMarks?.let { " / ${trimMark(it)}" }.orEmpty()} ${if (lost == 1.0 && mistake.totalMarks == null) "mark" else "marks"}")
            }
            mistake.category.takeIf { it.isNotBlank() }?.let(::add)
            mistake.topic?.let(::add)
            mistake.difficultyLabel?.let(::add)
        }
        Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium,
            color = if (!mistake.suspended && dueText.contains("overdue")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onPractice, enabled = !working && !mistake.suspended, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            if (working) LoadingIndicator(Modifier.size(20.dp))
            else Icon(FolioIcons.Pen, null)
            Spacer(Modifier.width(FolioSpacing.dp8))
            Text(if (mistake.suspended) "Unsuspend in Focal to practise" else if (attempts.any { it.second.completedAt == null }) "Continue review" else "Practise this question")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Question", "Solution", if (attempts.isEmpty()) "Attempts" else "Attempts · ${attempts.size}").forEachIndexed { index, title ->
                FilterChip(
                    selected = tab == index, onClick = { tab = index },
                    label = { Text(title) },
                    leadingIcon = if (tab == index) {
                        { Icon(FolioIcons.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
                    } else null
                )
            }
        }
        when (tab) {
            0 -> {
                if (!mistake.questionText.isNullOrBlank()) RichText(mistake.questionText, style = MaterialTheme.typography.bodyLarge)
                else if (mistake.attachments.isEmpty()) EmptyHint("No extra question text saved. Use the question reference above.")
                AttachmentGallery(mistake, userId, attachments)
                TextButton({ showMetadata = !showMetadata }) {
                    Icon(if (showMetadata) FolioIcons.ChevronUp else FolioIcons.ChevronDown, null)
                    Text(if (showMetadata) "Hide question information" else "Marks, topic & review information")
                }
                if (showMetadata) MistakeMetaGrid(mistake, schedule, due, now)
            }
            1 -> {
                Surface(shape = FolioShapes.shape, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(FolioSpacing.dp24), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                        Text("The correction", style = MaterialTheme.typography.titleMedium)
                        RichText(mistake.correction.ifBlank { "No correction saved in Focal." }, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text("What went wrong", style = MaterialTheme.typography.titleMedium)
                RichText(mistake.explanation.ifBlank { "No explanation saved in Focal." }, style = MaterialTheme.typography.bodyLarge)
            }
            2 -> {
                Text("Your attempts", style = MaterialTheme.typography.titleMedium)
                if (attempts.isEmpty()) Text("Work through the question once and your page will appear here. Every attempt is kept.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                attempts.sortedByDescending { it.second.completedAt ?: "9999" }.forEach { (note, attempt) ->
                    val done = attempt.completedAt != null
                    Surface(onClick = { onOpenAttempt(note.id, attempt.practicePageId, attempt.reviewId, done) }, shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Row(Modifier.fillMaxWidth().padding(FolioSpacing.dp16), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                            val rating = attempt.rating?.let(ReviewRating::parse)
                            Icon(if (done) FolioIcons.CheckCircle else FolioIcons.Clock, null,
                                tint = when {
                                    !done -> MaterialTheme.colorScheme.tertiary
                                    rating == ReviewRating.AGAIN -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.primary
                                })
                            Column(Modifier.weight(1f)) {
                                Text(if (done) rating?.wire?.replaceFirstChar(Char::uppercase) ?: "Reviewed" else "Ready to continue", style = MaterialTheme.typography.titleSmall)
                                Text(attempt.completedAt?.let(::localDateLabel) ?: "Unfinished · your response is saved", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(FolioIcons.Forward, if (done) "Open response" else "Continue review")
                        }
                    }
                }
            }
        }
        // Destructive and rarely needed: kept at the end, away from Practise.
        HorizontalDivider(Modifier.padding(top = FolioSpacing.dp8))
        TextButton({ showDelete = true }, enabled = !working,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
            Icon(FolioIcons.Delete, null, Modifier.size(18.dp))
            Spacer(Modifier.width(FolioSpacing.dp8))
            Text("Delete this card")
        }
    }
    if (showDelete) DeleteCardDialog(mistake.question, working, onDismiss = { showDelete = false }) {
        showDelete = false; onDelete()
    }
}

/** The one confirmation for deleting a card, wherever the delete starts. */
@Composable
internal fun DeleteCardDialog(question: String, working: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        icon = { Icon(FolioIcons.Delete, null) },
        title = { Text("Delete this card?") },
        text = { Text("“${question.trim().take(140)}” leaves your review list on all devices. Your responses on this device are kept.") },
        dismissButton = { TextButton(onDismiss, enabled = !working) { Text("Keep") } },
        confirmButton = {
            Button(
                onConfirm,
                enabled = !working,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError),
            ) { Text("Delete card") }
        },
    )
}

@Composable
private fun MistakeMetaGrid(mistake: ExamTrackMistake, schedule: MistakeSchedule?, due: Boolean, now: Long) {
    val items = buildList {
        if (mistake.totalMarks != null && mistake.marksLost != null) add("Marks lost" to "−${trimMark(mistake.marksLost)} / ${trimMark(mistake.totalMarks)}")
        mistake.category.takeIf { it.isNotBlank() }?.let { add("Category" to it) }
        mistake.areaOfStudy?.takeIf { it.isNotBlank() }?.let { add("Area" to it) }
        mistake.criterion?.takeIf { it.isNotBlank() }?.let { add("Criterion" to it) }
        schedule?.let {
            add("Status" to if (mistake.suspended) "Suspended" else it.state.wire.replaceFirstChar(Char::uppercase) + " · " + dueLabel(it.dueAt, now))
            if (it.repetitions > 0 || it.lapses > 0) add("Reviews" to "${it.repetitions} ✓ · ${it.lapses} ✗")
        }
        if (mistake.reviewHistory.isNotEmpty()) add("History" to "${mistake.reviewHistory.size} review${if (mistake.reviewHistory.size == 1) "" else "s"}")
    }
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                row.forEach { (label, value) ->
                    Surface(Modifier.weight(1f), shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(Modifier.padding(horizontal = FolioSpacing.dp12, vertical = FolioSpacing.dp8)) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ---- Question + attachments (LaTeX aware) ----------------------------------------------------

@Composable internal fun QuestionContent(m: ExamTrackMistake, context: ExamContext?, user: String, attachments: MistakeAttachmentRepository, textScale: Float = 1f) {
    Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
        val crumb = listOfNotNull(m.subjectFor(context?.subject), context?.title, context?.paper)
            .filter(String::isNotBlank).joinToString(" · ")
        if (crumb.isNotBlank()) Text(crumb, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(m.question, style = MaterialTheme.typography.headlineSmall.scaledBy(textScale))
        if (!m.questionText.isNullOrBlank()) {
            RichText(m.questionText!!, style = MaterialTheme.typography.bodyLarge.scaledBy(textScale))
        }
        AttachmentGallery(m, user, attachments)
    }
}

@Composable
private fun AttachmentGallery(m: ExamTrackMistake, user: String, attachments: MistakeAttachmentRepository) {
    if (m.attachments.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
        m.attachments.forEach { attachment ->
            AttachmentImage(attachment, user, attachments)
        }
    }
}

@Composable
private fun AttachmentImage(attachment: MistakeAttachment, user: String, attachments: MistakeAttachmentRepository) {
    val androidContext = LocalContext.current
    val loader = remember {
        ImageLoader.Builder(androidContext).components {
            if (android.os.Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
        }.build()
    }
    var file by remember(user, attachment.storagePath) { mutableStateOf<File?>(null) }
    var failed by remember(user, attachment.storagePath) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(user, attachment.storagePath, retry) {
        try { file = attachments.get(user, attachment); failed = false }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    Surface(shape = FolioShapes.shape, tonalElevation = 1.dp) {
        when {
            file != null -> Column {
                AsyncImage(
                    file, attachment.name, imageLoader = loader,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp).clip(FolioShapes.shape).clickable(onClickLabel = "Enlarge attachment") { expanded = true }
                )
                Text(
                    "${attachment.name} · Tap to enlarge", Modifier.padding(horizontal = FolioSpacing.dp12, vertical = FolioSpacing.dp8),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            failed -> Row(Modifier.fillMaxWidth().padding(FolioSpacing.dp12), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                Icon(FolioIcons.BrokenImage, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    Text(attachment.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Unavailable offline", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton({ retry++ }) { Text("Retry") }
            }
            else -> Row(Modifier.fillMaxWidth().padding(FolioSpacing.dp16), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                LoadingIndicator(Modifier.size(20.dp))
                Text("Loading ${attachment.name}…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (expanded && file != null) AttachmentViewer(file!!, attachment.name, loader) { expanded = false }
}

@Composable private fun AttachmentViewer(file: File, name: String, loader: ImageLoader, onClose: () -> Unit) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(FolioSpacing.dp8), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClose) { Icon(FolioIcons.Close, "Close attachment") }
                    Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton({ zoom = 1f; offset = Offset.Zero }) { Text("Reset") }
                }
                Box(Modifier.weight(1f).fillMaxWidth().clip(RectangleShape).pointerInput(Unit) {
                    // Double-tap toggles between fitted and a close look.
                    detectTapGestures(onDoubleTap = { if (zoom > 1f) { zoom = 1f; offset = Offset.Zero } else zoom = 2.5f })
                }.pointerInput(Unit) {
                    detectTransformGestures { _, pan, scale, _ ->
                        zoom = (zoom * scale).coerceIn(1f, 5f)
                        val maxX = size.width * (zoom - 1f) / 2f
                        val maxY = size.height * (zoom - 1f) / 2f
                        offset = Offset((offset.x + pan.x).coerceIn(-maxX, maxX), (offset.y + pan.y).coerceIn(-maxY, maxY))
                    }
                }, contentAlignment = Alignment.Center) {
                    AsyncImage(file, name, imageLoader = loader, modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = zoom; scaleY = zoom; translationX = offset.x; translationY = offset.y
                    })
                }
                Row(Modifier.fillMaxWidth().padding(FolioSpacing.dp12), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ zoom = (zoom - .5f).coerceAtLeast(1f); offset = Offset.Zero }) { Text("Zoom out") }
                    Text("${(zoom * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    TextButton({ zoom = (zoom + .5f).coerceAtMost(5f) }) { Text("Zoom in") }
                }
            }
        }
    }
}
