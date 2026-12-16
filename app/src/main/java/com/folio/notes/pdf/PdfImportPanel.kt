@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.folio.notes.pdf

import androidx.compose.foundation.selection.toggleable
import com.folio.notes.ui.Button
import com.folio.notes.ui.FolioButtonShapes
import com.folio.notes.ui.FolioIcons
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.folio.notes.app.AiCheck
import com.folio.notes.app.FolioState
import com.folio.notes.app.FolioViewModel
import com.folio.notes.app.PendingPdfImport
import com.folio.notes.exam.ExamClassifier
import com.folio.notes.exam.ExamTags
import com.folio.notes.exam.ExamType
import com.folio.notes.input.guardUiTouches
import com.folio.notes.model.Folder
import com.folio.notes.storage.LibraryFolders
import com.folio.notes.ui.FolioMenuItem
import com.folio.notes.ui.FolioMenuPopover
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.OutlinedButton
import com.folio.notes.ui.TextButton

/** One review surface; edits belong to the view model while the remaining files are inspected. */
@Composable
internal fun PdfImportDialog(
    state: FolioState,
    onDismiss: () -> Unit,
    onUpdate: (PendingPdfImport) -> Unit,
    onRemove: (Uri) -> Unit,
    model: FolioViewModel,
    onImport: (String?, List<PendingPdfImport>) -> Unit
) {
    val files = state.pendingPdfImports
    if (files.isEmpty()) return
    var destination by rememberSaveable { mutableStateOf(state.folderId) }
    var selectedUri by rememberSaveable { mutableStateOf(files.first().uri.toString()) }
    val selected = files.firstOrNull { it.uri.toString() == selectedUri } ?: files.first()
    val folder = destination?.takeIf { id -> state.folders.any { it.id == id } }
    var checkingDuplicates by remember { mutableStateOf(true) }
    var duplicateCheckError by remember { mutableStateOf(false) }
    val duplicates by produceState<Map<String, String>>(emptyMap(), files.map { it.uri.toString() }, state.notes.map { it.id }) {
        checkingDuplicates = true; duplicateCheckError = false; value = emptyMap()
        val found = mutableMapOf<String, String>()
        for (file in files) {
            try { model.repository.pdfs.findDuplicatePdf(file.uri, state.notes.filter { note -> note.pages.any { it.pdfIndex != null } }.map { it.id })?.let { found[file.uri.toString()] = it } }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { duplicateCheckError = true }
            value = found.toMap()
        }
        checkingDuplicates = false
    }
    var acknowledged by remember { mutableStateOf<Set<String>>(emptySet()) }
    val skippableDuplicates = if (checkingDuplicates) emptyList() else files.filter { file ->
        val uri = file.uri.toString()
        uri in duplicates && uri !in acknowledged
    }
    // Import waits on every duplicate, so bring the next unanswered one forward.
    LaunchedEffect(checkingDuplicates, acknowledged) {
        if (!checkingDuplicates && (selectedUri !in duplicates || selectedUri in acknowledged)) duplicates.keys.firstOrNull { it !in acknowledged }?.let { selectedUri = it }
    }
    val remaining = files.count { !it.detected }
    val valid = files.all { it.detected && it.inspectionError == null && it.title.isNotBlank() &&
        (it.exam.year == null || it.exam.year in 1900..2099) &&
        (it.exam.marksTotal == null || it.exam.marksTotal in 1..300) }
    Dialog(onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(FolioSpacing.dp12), contentAlignment = Alignment.Center) {
            val wide = maxWidth >= 700.dp
            Surface(Modifier.widthIn(max = 880.dp).fillMaxWidth().height(maxHeight.coerceAtMost(760.dp)).guardUiTouches(),
                shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(start = FolioSpacing.dp24, end = FolioSpacing.dp12, top = FolioSpacing.dp16, bottom = FolioSpacing.dp8),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                        Surface(Modifier.size(48.dp), shape = FolioShapes.shape, color = MaterialTheme.colorScheme.primaryContainer) {
                            Box(contentAlignment = Alignment.Center) { Icon(FolioIcons.Download, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Import PDFs", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                            Text(if (files.size == 1) "Review your document" else "${files.size} documents · review and import together",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onDismiss) { Icon(FolioIcons.Close, "Cancel import") }
                    }
                    ImportDestination(folder, state.folders, { destination = it }, Modifier.padding(horizontal = FolioSpacing.dp24, vertical = FolioSpacing.dp8))
                    if (model.aiImportCheckAvailable) {
                        var aiCheck by remember { mutableStateOf(model.aiImportCheck) }
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(aiCheck, role = Role.Switch) { aiCheck = it; model.setAiImportCheck(it) }.padding(horizontal = FolioSpacing.dp24),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                            Column(Modifier.weight(1f)) {
                                Text("Double-check with ${model.chatGpt.name}", style = MaterialTheme.typography.titleSmall)
                                Text("Sends the cover text of uncertain files. You'll get a notification if Folio is closed.",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(aiCheck, null)
                        }
                        if (aiCheck) com.folio.notes.chatgpt.ClassifierModelControls(model.chatGpt, Modifier.padding(horizontal = FolioSpacing.dp24, vertical = FolioSpacing.dp4))
                    }
                    if (checkingDuplicates) Text("Checking for existing copies…", Modifier.padding(horizontal = FolioSpacing.dp24), style = MaterialTheme.typography.bodySmall)
                    if (duplicateCheckError) Text("Some PDFs couldn't be checked for duplicates. You can still review and import them.", Modifier.padding(horizontal = FolioSpacing.dp24), style = MaterialTheme.typography.bodySmall)
                    if (files.size > 1) TextButton({
                        files.filter { it.detected && !it.plainPdf }.forEach { file ->
                            onUpdate(file.withExam(file.exam.copy(subject = selected.exam.subject, subjectText = selected.exam.subjectText, year = selected.exam.year, company = selected.exam.company, tags = selected.exam.tags)))
                        }
                    }, enabled = selected.detected && !selected.plainPdf) { Text("Apply this subject, year, company, and exam tags to all") }
                    duplicates[selected.uri.toString()]?.let { existingId ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp24), verticalAlignment = Alignment.CenterVertically) {
                            Text("This PDF already exists in ${state.notes.firstOrNull { it.id == existingId }?.title ?: "your library"}.", Modifier.weight(1f))
                            TextButton({ onDismiss(); model.open(existingId) }) { Text("Open existing") }
                            if (files.size > 1) TextButton({ onRemove(selected.uri) }) { Text("Skip") }
                            TextButton({ acknowledged = acknowledged + selected.uri.toString() }) { Text(if (selected.uri.toString() in acknowledged) "Another copy allowed" else "Import another copy") }
                        }
                    }
                    if (skippableDuplicates.isNotEmpty()) TextButton({
                        skippableDuplicates.forEach { onRemove(it.uri) }
                    }, Modifier.padding(horizontal = FolioSpacing.dp24)) { Text("Skip known duplicates") }
                    HorizontalDivider(Modifier.padding(horizontal = FolioSpacing.dp24))
                    if (wide && files.size > 1) {
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            LazyColumn(Modifier.width(264.dp).fillMaxHeight(), contentPadding = PaddingValues(FolioSpacing.dp12),
                                verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                items(files, key = { it.uri.toString() }) { file ->
                                    ImportFileTile(file, file.uri == selected.uri, { selectedUri = file.uri.toString() })
                                }
                            }
                            VerticalDivider()
                            ImportDetails(selected, onUpdate, { onRemove(selected.uri) }, Modifier.weight(1f))
                        }
                    } else {
                        Column(Modifier.weight(1f)) {
                            if (files.size > 1) LazyRow(contentPadding = PaddingValues(horizontal = FolioSpacing.dp24, vertical = FolioSpacing.dp12),
                                horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                items(files, key = { it.uri.toString() }) { file ->
                                    ImportFileTile(file, file.uri == selected.uri, { selectedUri = file.uri.toString() }, Modifier.width(220.dp))
                                }
                            }
                            ImportDetails(selected, onUpdate, { onRemove(selected.uri) }, Modifier.weight(1f))
                        }
                    }
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp24, vertical = FolioSpacing.dp12),
                        horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                            Text(when {
                                remaining > 0 -> "Reading ${files.size - remaining + 1} of ${files.size}…"
                                files.any { it.inspectionError != null } -> "Remove unreadable files to continue"
                                !valid -> "Check the highlighted details"
                                duplicates.keys.any { it !in acknowledged } -> "Review duplicate PDFs before importing"
                                else -> "${files.size} PDF${if (files.size == 1) "" else "s"} ready"
                            }, style = MaterialTheme.typography.labelLarge)
                            Text(if (files.any { it.aiCheck == AiCheck.RUNNING }) "Still checking with AI. Import now and details update when it's done."
                                else "Original files stay where they are", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button({ onImport(folder, files) }, enabled = valid && !checkingDuplicates && duplicates.keys.all { it in acknowledged },
                            contentPadding = PaddingValues(horizontal = FolioSpacing.dp24, vertical = FolioSpacing.dp16)) {
                            Icon(FolioIcons.Download, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(FolioSpacing.dp8))
                            Text(if (files.size == 1) "Import" else "Import ${files.size}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportDestination(folder: String?, folders: List<Folder>, onSelect: (String?) -> Unit, modifier: Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Surface({ expanded = true }, shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Row(Modifier.fillMaxWidth().padding(FolioSpacing.dp12), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                Icon(FolioIcons.Folder, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text("Save to", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(LibraryFolders.label(folders, folder).ifBlank { "Library · no folder" },
                        style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Icon(FolioIcons.ChevronDown, "Choose destination")
            }
        }
        FolioMenuPopover(expanded, { expanded = false }, Modifier.heightIn(max = 320.dp).guardUiTouches(), title = "Save to") {
            (listOf(null to "Library · no folder") + folders.map { it.id to LibraryFolders.label(folders, it.id) }).forEach { (id, name) ->
                FolioMenuItem({ Text(name) }, { onSelect(id); expanded = false },
                    leadingIcon = { Icon(FolioIcons.Folder, null) }, selected = folder == id)
            }
        }
    }
}

@Composable
private fun ImportFileTile(item: PendingPdfImport, selected: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.selectable(selected, role = Role.RadioButton, onClick = onSelect),
        shape = FolioShapes.shape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
        ListItem(headlineContent = { Text(if (item.detected) item.title else "Reading PDF…", maxLines = 2, overflow = TextOverflow.Ellipsis) },
            supportingContent = { Text(when {
                item.inspectionError != null -> "Couldn't read this file"
                !item.detected -> "Finding document details"
                item.aiCheck == AiCheck.RUNNING -> "Checking with AI…"
                item.aiCheck == AiCheck.SUGGESTED -> "AI suggestion to review"
                item.plainPdf || !item.exam.isTagged -> "PDF document"
                else -> item.exam.summaryLine()
            }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingContent = {
                if (!item.detected) LoadingIndicator(Modifier.size(28.dp))
                else Icon(if (item.inspectionError != null) FolioIcons.Alert else FolioIcons.Pdf, null)
            }, colors = ListItemDefaults.colors(containerColor = Color.Transparent,
                headlineColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface))
    }
}

@Composable
private fun ImportDetails(item: PendingPdfImport, onUpdate: (PendingPdfImport) -> Unit, onRemove: () -> Unit, modifier: Modifier) {
    var editDetails by rememberSaveable(item.uri.toString()) { mutableStateOf(false) }
    var showEvidence by rememberSaveable(item.uri.toString()) { mutableStateOf(false) }
    LazyColumn(modifier.fillMaxHeight(), contentPadding = PaddingValues(FolioSpacing.dp24), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp16)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.filename.ifBlank { "Selected PDF" }, style = MaterialTheme.typography.titleMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    item.pageCount?.let { Text("$it page${if (it == 1) "" else "s"}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                IconButton(onRemove) { Icon(FolioIcons.MinusCircle, "Remove this PDF from import") }
            }
        }
        if (!item.detected) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp16)) {
                    ContainedLoadingIndicator(Modifier.size(56.dp))
                    Column {
                        Text("Finding the details", style = MaterialTheme.typography.titleMedium)
                        Text("Reading the cover and checking scanned pages…", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else if (item.inspectionError != null) {
            item {
                Surface(shape = FolioShapes.shape, color = MaterialTheme.colorScheme.errorContainer) {
                    Column(Modifier.padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                        Text("Couldn't read this PDF", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                        Text(item.inspectionError, color = MaterialTheme.colorScheme.onErrorContainer)
                        TextButton(onRemove) { Text("Remove from import") }
                    }
                }
            }
        } else {
            item {
                OutlinedTextField(item.title, { onUpdate(item.copy(title = it.take(120), useSmartTitle = false)) },
                    Modifier.fillMaxWidth(), label = { Text("Notebook name") }, singleLine = true,
                    isError = item.title.isBlank(), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = FolioShapes.shape)
                if (!item.useSmartTitle) TextButton({ onUpdate(item.copy(useSmartTitle = true).withExam(item.exam)) }) {
                    Icon(FolioIcons.Sparkle, null, Modifier.size(16.dp)); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Use suggested name")
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                    listOf(false to "Exam details", true to "Plain PDF").forEachIndexed { index, (plain, label) ->
                        ToggleButton(item.plainPdf == plain, { onUpdate(item.asPlainPdf(plain)) }, Modifier.weight(1f).semantics { role = Role.RadioButton },
                            shapes = FolioButtonShapes.toggle,
                            contentPadding = PaddingValues(horizontal = FolioSpacing.dp12)) { Text(label) }
                    }
                }
            }
            if (!item.plainPdf) item {
                Surface(shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                            Icon(FolioIcons.Sparkle, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(when {
                                item.detection.reviewFields.isNotEmpty() -> "Check the suggestions"
                                item.detection.fieldConfidence.isNotEmpty() -> "Details found on the paper"
                                else -> "Add exam details if you need them"
                            }, style = MaterialTheme.typography.titleSmall)
                        }
                        val summary = listOfNotNull(item.exam.subjectLabel.takeIf { it.isNotBlank() }, item.exam.year?.toString(),
                            item.exam.company.takeIf { it.isNotBlank() }, item.exam.type?.label, item.exam.marksTotal?.let { "$it marks" })
                        Text(summary.joinToString(" · ").ifBlank { "No exam details found. You can import this document as it is." },
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (item.detection.reviewFields.isNotEmpty()) Text("Some details are tentative or disagree. Check them before importing.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val muted = MaterialTheme.colorScheme.onSurfaceVariant
                        when (item.aiCheck) {
                            AiCheck.RUNNING -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                LoadingIndicator(Modifier.size(24.dp))
                                Text("AI is double-checking these details. You can import now; they'll update when it's done.", style = MaterialTheme.typography.bodySmall, color = muted)
                            }
                            AiCheck.APPLIED -> Text("Checked by AI. Details printed clearly on the paper were kept.",
                                style = MaterialTheme.typography.bodySmall, color = muted)
                            AiCheck.SUGGESTED -> item.aiTags?.let { tags ->
                                Column {
                                    Text("AI suggests: ${tags.summaryLine().ifBlank { "no details" }}", style = MaterialTheme.typography.bodySmall, color = muted)
                                    TextButton({ onUpdate(item.withExam(tags).copy(aiCheck = AiCheck.APPLIED)) }) { Text("Use these details") }
                                }
                            }
                            AiCheck.FAILED -> Text("The AI check couldn't be completed for this document.", style = MaterialTheme.typography.bodySmall, color = muted)
                            null -> {}
                        }
                        TextButton({ editDetails = !editDetails }) {
                            Icon(if (editDetails) FolioIcons.ChevronUp else FolioIcons.Pen, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(FolioSpacing.dp8)); Text(if (editDetails) "Hide details" else "Edit details")
                        }
                        AnimatedVisibility(editDetails) {
                            ImportExamFields(item, onUpdate)
                        }
                        if (item.detection.evidence.isNotEmpty()) {
                            TextButton({ showEvidence = !showEvidence }) {
                                Text(if (showEvidence) "Hide detection sources" else "Why these suggestions?")
                            }
                            AnimatedVisibility(showEvidence) {
                                Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                    item.detection.evidence.filter { it.strength >= ExamClassifier.PREFILL_THRESHOLD }
                                        .distinctBy { Triple(it.field, it.value, it.source) }.take(12).forEach {
                                            Text(it.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportExamFields(item: PendingPdfImport, onUpdate: (PendingPdfImport) -> Unit) {
    val tags = item.exam
    var subjectInput by rememberSaveable(item.uri.toString()) { mutableStateOf(tags.subjectLabel) }
    val yearFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val marksFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val companyFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val importKeyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    fun update(transform: (ExamTags) -> ExamTags) { onUpdate(item.withExam(transform(tags))) }
    Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
        OutlinedTextField(ImportSubjectDraft.shown(subjectInput, tags), { value ->
            subjectInput = value.take(ImportSubjectDraft.MAX_LENGTH)
            update { ImportSubjectDraft.tags(subjectInput, it) }
        }, Modifier.fillMaxWidth(), label = { Text("Subject") }, singleLine = true, shape = FolioShapes.shape,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = androidx.compose.ui.text.input.ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { yearFocus.requestFocus() }))
        Row(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
            OutlinedTextField(tags.year?.toString().orEmpty(), { value -> update { it.copy(year = value.filter(Char::isDigit).take(4).toIntOrNull()) } },
                Modifier.weight(1f).focusRequester(yearFocus), label = { Text("Year") }, singleLine = true, shape = FolioShapes.shape,
                isError = tags.year != null && tags.year !in 1900..2099,
                supportingText = if (tags.year != null && tags.year !in 1900..2099) {{ Text("Use a four-digit year") }} else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = androidx.compose.ui.text.input.ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { marksFocus.requestFocus() }))
            OutlinedTextField(tags.marksTotal?.toString().orEmpty(), { value -> update { it.copy(marksTotal = value.filter(Char::isDigit).take(3).toIntOrNull()) } },
                Modifier.weight(1f).focusRequester(marksFocus), label = { Text("Total marks") }, singleLine = true, shape = FolioShapes.shape,
                isError = tags.marksTotal != null && tags.marksTotal !in 1..300,
                supportingText = if (tags.marksTotal != null && tags.marksTotal !in 1..300) {{ Text("Use 1–300 marks") }} else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = androidx.compose.ui.text.input.ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { companyFocus.requestFocus() }))
        }
        OutlinedTextField(tags.company, { value -> update { it.copy(company = value.take(40)) } }, Modifier.fillMaxWidth().focusRequester(companyFocus),
            label = { Text("Company / source") }, placeholder = { Text("e.g. VCAA, NEAP") }, singleLine = true, shape = FolioShapes.shape,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { importKeyboard?.hide() }))
        var expanded by remember { mutableStateOf(false) }
        Box {
            OutlinedButton({ expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(tags.type?.label ?: "Assessment type · optional", Modifier.weight(1f))
                Icon(FolioIcons.ChevronDown, null)
            }
            FolioMenuPopover(expanded, { expanded = false }, modifier = Modifier.guardUiTouches(), title = "Assessment type") {
                (listOf(null) + ExamType.entries).forEach { type ->
                    FolioMenuItem({ Text(type?.label ?: "No assessment type") }, { update { it.copy(type = type) }; expanded = false },
                        selected = type == tags.type)
                }
            }
        }
    }
}
