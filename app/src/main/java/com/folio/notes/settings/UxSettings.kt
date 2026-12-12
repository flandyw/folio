@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.folio.notes.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.unit.dp
import com.folio.notes.app.AppPrefs
import com.folio.notes.editor.EditorKeyBindings
import com.folio.notes.editor.toolbar.toolLabel
import com.folio.notes.model.Tool
import com.folio.notes.ui.Button
import com.folio.notes.ui.FolioPanel
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.TextButton

internal val LocalSettingsTarget = compositionLocalOf<MutableState<String>?> { null }
internal fun Modifier.settingsTarget(title: String): Modifier = composed {
    val target = LocalSettingsTarget.current
    val requester = remember { BringIntoViewRequester() }
    var highlighted by remember { mutableStateOf(false) }
    LaunchedEffect(target?.value, title) {
        if (title.isNotBlank() && target?.value.equals(title, true)) {
            highlighted = true
            androidx.compose.runtime.withFrameNanos { }
            requester.bringIntoView()
            kotlinx.coroutines.delay(2200)
            highlighted = false
            if (target?.value.equals(title, true)) target?.value = ""
        }
    }
    bringIntoViewRequester(requester).then(if (highlighted) Modifier.background(MaterialTheme.colorScheme.secondaryContainer, FolioShapes.shape) else Modifier)
}

/** One listener for the whole window, including split panes, popovers and selection actions. */
internal data class EditorControls(
    val large: Boolean = AppPrefs.DEFAULT_UX_LARGE_CONTROLS,
    val labels: Boolean = AppPrefs.DEFAULT_UX_LABELS,
) {
    val button = if (large) 48.dp else 40.dp
    val slot = if (labels) 76.dp else button
    val height = button + if (labels) 20.dp else 0.dp
}

internal val LocalEditorControls = compositionLocalOf { EditorControls() }

@Composable internal fun rememberEditorControls(): EditorControls {
    val controls by rememberPref(rememberPrefs(), AppPrefs.UX_LARGE_CONTROLS, AppPrefs.UX_LABELS) {
        EditorControls(it.getBoolean(AppPrefs.UX_LARGE_CONTROLS, AppPrefs.DEFAULT_UX_LARGE_CONTROLS),
            it.getBoolean(AppPrefs.UX_LABELS, AppPrefs.DEFAULT_UX_LABELS))
    }
    return controls
}

@Composable internal fun ToolKeySettings() {
    val prefs = rememberPrefs()
    val raw by rememberPref(prefs, AppPrefs.UX_TOOL_BINDINGS) { it.getString(AppPrefs.UX_TOOL_BINDINGS, null) }
    val bindings = remember(raw) { EditorKeyBindings.decode(raw) }
    var editing by remember { mutableStateOf(false) }
    SettingsLinkRow("Customise tool keys", "Choose a different letter for each drawing tool.", { editing = true })
    if (editing) {
        val fields = remember { mutableStateMapOf<Tool, String>().apply { bindings.forEach { (key, tool) -> put(tool, key.toString()) } } }
        val valid = fields.size == 6 && fields.values.all { it.length == 1 && it[0] in 'A'..'Z' } && fields.values.distinct().size == fields.size
        FolioPanel("Tool letter shortcuts", { editing = false }) {
            Column(Modifier.weight(1f, false).verticalScroll(rememberScrollState()).padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                fields.keys.toList().forEach { tool -> OutlinedTextField(fields[tool].orEmpty(), { fields[tool] = it.uppercase().filter { c -> c in 'A'..'Z' }.takeLast(1) }, Modifier.fillMaxWidth(), label = { Text(toolLabel(tool)) }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(autoCorrectEnabled = false), singleLine = true) }
                if (!valid) Text("Choose a unique letter A–Z for each tool.", color = MaterialTheme.colorScheme.error)
                Row {
                    TextButton({ prefs.write { remove(AppPrefs.UX_TOOL_BINDINGS) }; editing = false }) { Text("Reset") }
                    Button({ prefs.write { putString(AppPrefs.UX_TOOL_BINDINGS, EditorKeyBindings.encode(fields.entries.associate { it.value.single() to it.key })) }; editing = false }, enabled = valid) { Text("Save keys") }
                }
            }
        }
    }
}
