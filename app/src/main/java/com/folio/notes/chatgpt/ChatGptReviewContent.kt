@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.folio.notes.chatgpt

import com.folio.notes.ui.FilterChip
import com.folio.notes.ui.FolioIcons
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.notes.editor.sticky.StickyNotes
import com.folio.notes.math.KaTeXText
import com.folio.notes.model.NotePage
import com.folio.notes.model.Notebook
import com.folio.notes.ui.FolioMenuItem
import com.folio.notes.ui.FolioMenuPopover
import com.folio.notes.ui.FolioPanel
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.OutlinedButton
import com.folio.notes.ui.TextButton

@Composable internal fun ChatGptPageCard(
    note: Notebook?, page: NotePage?, pageIndex: Int, image: ChatGptPageImage?, error: String?, wide: Boolean,
    modifier: Modifier, onRetry: () -> Unit, enabled: Boolean,
) {
    var expanded by rememberSaveable(note?.id, page?.id) { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    Surface(modifier, shape = FolioShapes.shape, color = scheme.surfaceContainerLow) {
        if (note == null) Column(Modifier.padding(FolioSpacing.dp24), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
            Icon(FolioIcons.Book, null, Modifier.size(32.dp), tint = scheme.primary)
            Text("Your page, with a second pair of eyes", style = MaterialTheme.typography.titleMedium)
            Text("Open a notebook, then tap the sparkle button beside Share and to review the page. You can connect an account or add an API key here first.",
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        } else {
            val picture: @Composable (Modifier) -> Unit = { pictureModifier ->
                Surface(pictureModifier, shape = FolioShapes.shape, color = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (image != null) Image(image.bitmap.asImageBitmap(), "Preview of ${note.title}, page ${pageIndex + 1}, as shared for review",
                            Modifier.fillMaxSize().padding(FolioSpacing.dp8), contentScale = ContentScale.Fit)
                        else if (error == null) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                        else Icon(FolioIcons.BrokenImage, null, tint = scheme.onSurfaceVariant)
                    }
                }
            }
            val caption: @Composable ColumnScope.() -> Unit = {
                Text("CURRENT PAGE", style = MaterialTheme.typography.labelSmall, color = scheme.primary)
                Text(note.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Page ${pageIndex + 1}${page?.title?.takeIf(String::isNotBlank)?.let { " · $it" }.orEmpty()}",
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(if (page?.infinite == true) "The whole canvas is shared. Zooming here does not change the image sent."
                    else "Visible writing, pictures and the PDF background. Side notes outside the page stay here.",
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                if (error != null) {
                    Text(error, style = MaterialTheme.typography.bodySmall, color = scheme.error)
                    TextButton(onRetry, enabled = enabled) { Text("Retry preview") }
                } else TextButton({ expanded = true }, enabled = image != null) {
                    Icon(FolioIcons.Expand, null, Modifier.size(16.dp)); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Inspect page")
                }
            }
            if (wide) Column(Modifier.fillMaxSize().padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                picture(Modifier.fillMaxWidth().weight(1f))
                Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4), content = caption)
            } else Row(Modifier.padding(FolioSpacing.dp16), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp16), verticalAlignment = Alignment.CenterVertically) {
                picture(Modifier.width(88.dp).height(128.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4), content = caption)
            }
        }
    }
    if (expanded && image != null) FolioPanel("Page ${pageIndex + 1} · ${note?.title.orEmpty()}", { expanded = false }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
            Image(image.bitmap.asImageBitmap(), "Full page preview", Modifier.fillMaxWidth().aspectRatio(
                image.bitmap.width.toFloat() / image.bitmap.height), contentScale = ContentScale.Fit)
            Text("This is the whole-page image used for feedback.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable internal fun ChatGptRequestForm(
    intent: ChatGptReviewIntent, details: String, custom: String, enabled: Boolean,
    onIntent: (ChatGptReviewIntent) -> Unit, onDetails: (String) -> Unit, onCustom: (String) -> Unit,
) {
    val focus = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
        Text("What would help you most?", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            ChatGptReviewIntent.entries.forEach { option ->
                FilterChip(intent == option, { onIntent(option) }, label = { Text(option.label) }, enabled = enabled,
                    leadingIcon = if (intent == option) ({ Icon(FolioIcons.Check, null, Modifier.size(16.dp)) }) else null)
            }
        }
        val own = intent == ChatGptReviewIntent.CUSTOM
        OutlinedTextField(if (own) custom else details, { if (own) onCustom(it.take(4000)) else onDetails(it.take(3000)) },
            modifier = Modifier.fillMaxWidth(), enabled = enabled, minLines = 2, maxLines = 8, shape = FolioShapes.shape,
            label = { Text(if (own) "Your feedback request" else "Anything to focus on? (optional)") },
            placeholder = { Text(if (own) "Describe what you'd like checked…" else "Add the question, criteria or a specific step…") },
            supportingText = { Text(if (own) "Ask for specific feedback on the selected pages." else when (intent) {
                ChatGptReviewIntent.CHECK -> "Check the steps, explain mistakes, suggest improvements and give a mark if the page shows one."
                ChatGptReviewIntent.EXPLAIN -> "Make the ideas and confusing steps easier to understand."
                ChatGptReviewIntent.MARK -> "Add a rubric or marking guide for evidence-based assessment."
                ChatGptReviewIntent.ERRORS -> "Find recurring errors and the misunderstanding behind them."
                ChatGptReviewIntent.CONNECTIONS -> "Connect topics, reconcile notation and find missing steps."
                ChatGptReviewIntent.PRACTICE -> "Generate progressively harder questions with separate answer notes."
                ChatGptReviewIntent.FLASHCARDS -> "Turn the important ideas into focused question-and-answer cards."
                ChatGptReviewIntent.PLAN -> "Prioritize study tasks with time estimates and mastery checks."
                ChatGptReviewIntent.WRITING -> "Improve argument, evidence, structure and clarity."
                ChatGptReviewIntent.SUMMARY -> "Combine the pages into concise notes, formulas and examples."
                else -> "Find key ideas, gaps and questions for revision."
            }) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }))
        Text("You'll choose which suggestions become sticky notes. Nothing is added automatically.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable internal fun ChatGptModelPicker(state: ChatGptState, manager: ChatGptManager) {
    var menu by remember { mutableStateOf(false) }
    val provider = state.accounts.firstOrNull { it.client == state.active }?.provider ?: AiProvider.CHATGPT
    val selected = state.models.firstOrNull { it.slug == state.model }
    Box {
        OutlinedButton({ menu = true }, Modifier.fillMaxWidth(), enabled = !state.busy, shape = FolioShapes.shape) {
            Icon(FolioIcons.Sparkle, null, Modifier.size(18.dp))
            Column(Modifier.weight(1f).padding(horizontal = FolioSpacing.dp12), horizontalAlignment = Alignment.Start) {
                Text("Model", style = MaterialTheme.typography.labelSmall)
                Text(selected?.name ?: "Choose an available model", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(FolioIcons.ChevronDown, null, Modifier.size(20.dp))
        }
        FolioMenuPopover(menu, { menu = false }, title = "Choose a model") {
            ModelMenuItems(state.models, state.model, markTextOnly = true,
                onCustom = if (provider.key) ({ id -> if (manager.addModel(id)) { manager.selectModel(id.trim()); menu = false } }) else null) { manager.selectModel(it.slug); menu = false }
            FolioMenuItem({ Text("Refresh available models") }, { menu = false; manager.refreshModels() }, leadingIcon = { Icon(FolioIcons.RotateRight, null) })
        }
    }
}

/** The catalog as menu rows. A long one gets a search field and, until something is typed, shows only its short list (or its first rows). */
@Composable internal fun ModelMenuItems(models: List<ChatGptModel>, selected: String?, markTextOnly: Boolean = false,
    onCustom: ((String) -> Unit)? = null, onPick: (ChatGptModel) -> Unit) {
    var query by remember { mutableStateOf("") }
    if (models.size > 12 || onCustom != null) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(FolioSpacing.dp4), singleLine = true,
        shape = FolioShapes.shape, placeholder = { Text(if (onCustom != null) "Search ${models.size} models or type a model ID" else "Search ${models.size} models") })
    val words = query.lowercase().split(' ').filter(String::isNotEmpty)
    val matches = models.filter { model -> words.all { it in model.name.lowercase() || it in model.slug.lowercase() } }
    val short = if (words.isEmpty() && models.any { it.suggested }) matches.filter { it.suggested } else matches.take(if (words.isEmpty() && models.size > 60) 15 else 60)
    val shown = (listOfNotNull(matches.firstOrNull { it.slug == selected }) + short).distinct()
    shown.forEach { model ->
        FolioMenuItem({ Text(if (markTextOnly && !model.images) "${model.name} · text only" else model.name) }, { onPick(model) }, selected = model.slug == selected)
    }
    // Some providers serve models their list omits; an exact ID can be used as typed.
    val typed = query.trim()
    if (onCustom != null && typed.length >= 2 && typed.none { it.isWhitespace() } && models.none { it.slug == typed })
        FolioMenuItem({ Text("Use model ID \"$typed\"") }, { onCustom(typed) }, leadingIcon = { Icon(FolioIcons.Plus, null) })
    if (matches.size > shown.size || matches.isEmpty()) Text(if (matches.isEmpty()) "No models match." else "${matches.size - shown.size} more. Search by name to find them, or try \"free\".",
        Modifier.padding(horizontal = FolioSpacing.dp12, vertical = FolioSpacing.dp8), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable internal fun ChatGptReasoningPicker(state: ChatGptState, manager: ChatGptManager) {
    val provider = state.accounts.firstOrNull { it.client == state.active }?.provider ?: AiProvider.CHATGPT
    val model = state.models.firstOrNull { it.slug == state.model }
    var menu by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
        if (!model?.efforts.isNullOrEmpty()) Box {
            OutlinedButton({ menu = true }, Modifier.fillMaxWidth(), enabled = !state.busy, shape = FolioShapes.shape) {
                Icon(FolioIcons.Tune, null, Modifier.size(18.dp))
                Column(Modifier.weight(1f).padding(horizontal = FolioSpacing.dp12), horizontalAlignment = Alignment.Start) {
                    Text("Reasoning level", style = MaterialTheme.typography.labelSmall)
                    Text(ChatGptInference.effortLabel(state.effort))
                }
                Icon(FolioIcons.ChevronDown, null, Modifier.size(20.dp))
            }
            FolioMenuPopover(menu, { menu = false }, title = "Reasoning level") {
                FolioMenuItem({ Text("Model default") }, { manager.selectEffort(null); menu = false }, selected = state.effort == null)
                model?.efforts.orEmpty().forEach { effort ->
                    FolioMenuItem({ Text(ChatGptInference.effortLabel(effort)) }, { manager.selectEffort(effort); menu = false }, selected = state.effort == effort)
                }
            }
        }
        if (!model?.efforts.isNullOrEmpty()) Text("Lower levels favor speed. Higher levels allow more thinking and can use more of your ${if (provider.key) "credits" else "plan"}.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            Text(if (provider.key) "Using your ${provider.label} key" else "Using ChatGPT plan", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChatGptUsageLink(provider)
        }
    }
}

@Composable internal fun ChatGptFeedbackContent(feedback: ChatGptFeedback, samePage: Boolean, enabled: Boolean, manager: ChatGptManager) {
    Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
        if (feedback.applied) ChatGptNotice(FolioIcons.CheckCircle, "Feedback added beside the page. You can move or edit the notes, or undo them together in the notebook.")
        Text(if (feedback.applied) "Your feedback" else "Choose what to keep", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        Text("${feedback.notebookTitle} · ${feedback.pageLabel} · ${feedback.modelName}", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!feedback.applied) {
            Text("Select useful suggestions and edit the wording before adding them.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!samePage) ChatGptNotice(FolioIcons.Info, "The reviewed page has changed or is no longer open. Review the current page before adding notes.")
        }
        if (!feedback.applied) Row(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            TextButton({ feedback.drafts.indices.forEach { manager.updateDraft(feedback.request, it, included = true) } }, enabled = enabled) { Text("Select all") }
            TextButton({ feedback.drafts.indices.forEach { manager.updateDraft(feedback.request, it, included = false) } }, enabled = enabled) { Text("Deselect all") }
        }
        feedback.drafts.forEachIndexed { index, draft ->
            if (feedback.applied && !draft.included) return@forEachIndexed
            var editing by rememberSaveable(feedback.request, index) { mutableStateOf(false) }
            val paper = if (draft.included) Color(StickyNotes.COLOR) else MaterialTheme.colorScheme.surfaceContainerLow
            val ink = if (draft.included) Color(0xFF302918) else MaterialTheme.colorScheme.onSurface
            Surface(shape = FolioShapes.shape, color = paper, contentColor = ink,
                border = BorderStroke(1.dp, if (draft.included) Color(StickyNotes.EDGE) else MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.fillMaxWidth().padding(FolioSpacing.dp12), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!feedback.applied) Checkbox(draft.included, { manager.updateDraft(feedback.request, index, included = it) }, enabled = enabled,
                            modifier = Modifier.semantics { contentDescription = "Include sticky note ${index + 1}" },
                            colors = CheckboxDefaults.colors(checkedColor = ink, checkmarkColor = paper, uncheckedColor = ink))
                        else Icon(FolioIcons.Sticky, null, Modifier.padding(FolioSpacing.dp12).size(20.dp))
                        Text("Note ${index + 1}${if (!draft.included) " · not selected" else ""}", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        if (!feedback.applied) IconButton({ editing = !editing }, enabled = enabled) {
                            Icon(if (editing) FolioIcons.Check else FolioIcons.Pen, if (editing) "Finish editing note ${index + 1}" else "Edit note ${index + 1}", Modifier.size(20.dp))
                        }
                    }
                    if (editing && !feedback.applied) OutlinedTextField(draft.text, { manager.updateDraft(feedback.request, index, text = it) },
                        enabled = enabled, modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 8, shape = FolioShapes.shape,
                        isError = draft.included && draft.text.isBlank(),
                        supportingText = { Text(if (draft.included && draft.text.isBlank()) "Add text or deselect this note." else "${draft.text.length}/800", color = ink) },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = ink, unfocusedTextColor = ink, disabledTextColor = ink.copy(alpha = .5f),
                            cursorColor = ink, focusedBorderColor = ink, unfocusedBorderColor = ink.copy(alpha = .4f), focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent, errorTextColor = ink))
                    else SelectionContainer {
                        KaTeXText(draft.text.ifBlank { "Empty note; edit it or leave it unselected." },
                            Modifier.padding(horizontal = FolioSpacing.dp12, vertical = FolioSpacing.dp8),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = ink))
                    }
                }
            }
        }
        Text("AI feedback can miss details. Check each suggestion against your work.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable internal fun ChatGptNotice(icon: ImageVector, text: String, error: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = FolioShapes.shape, color = if (error) scheme.errorContainer else scheme.surfaceContainerLow,
        contentColor = if (error) scheme.onErrorContainer else scheme.onSurfaceVariant) {
        Row(Modifier.fillMaxWidth().padding(FolioSpacing.dp12), horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
            Icon(icon, null, Modifier.size(20.dp))
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable internal fun ChatGptErrorCard(state: ChatGptState, onDismiss: () -> Unit, onRetry: () -> Unit, canRetry: Boolean) {
    var details by remember(state.error) { mutableStateOf(false) }
    Surface(shape = FolioShapes.shape, color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer) {
        Column(Modifier.fillMaxWidth().padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                Icon(FolioIcons.Alert, null, Modifier.size(22.dp))
                Text(when (state.operation) {
                    ChatGptOperation.REVIEW -> "This review couldn't finish"
                    ChatGptOperation.SIGN_IN -> "Sign-in needs another step"
                    ChatGptOperation.MODELS -> "Models couldn't be loaded"
                    ChatGptOperation.TEST, ChatGptOperation.CONNECTION -> "The connection check couldn't finish"
                    else -> "Something needs attention"
                }, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                IconButton(onDismiss) { Icon(FolioIcons.Close, "Dismiss error", Modifier.size(18.dp)) }
            }
            Text(if (state.operation == ChatGptOperation.REVIEW) "Your writing is unchanged. You can try this review again." else "Your saved account stays here. Open the details for the exact error.",
                style = MaterialTheme.typography.bodyMedium)
            if (details) SelectionContainer { Text(state.error.orEmpty(), style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                if (canRetry) TextButton(onRetry) { Text("Try again") }
                TextButton({ details = !details }) { Text(if (details) "Hide details" else "Show details") }
            }
        }
    }
}
