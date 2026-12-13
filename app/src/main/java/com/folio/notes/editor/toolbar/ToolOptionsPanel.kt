@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.folio.notes.editor.toolbar

import com.folio.notes.ui.FilterChip
import androidx.compose.foundation.selection.toggleable
import com.folio.notes.ui.FolioIcons
import android.content.SharedPreferences
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.folio.notes.app.AppPrefs
import com.folio.notes.ink.LaserDuration
import com.folio.notes.ink.pen.PenPressure
import com.folio.notes.ink.recognition.ScribbleSettingsSection
import com.folio.notes.ink.shapes.ShapeAssistSettings
import com.folio.notes.ui.TextButton
import com.folio.notes.model.DrawingTools
import com.folio.notes.model.ShapePickerTools
import com.folio.notes.model.StrokeStyle
import com.folio.notes.model.Tool
import com.folio.notes.settings.rememberPref
import com.folio.notes.ui.FolioButtonGroup
import com.folio.notes.ui.FolioExpand
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.folioDisclosure
import java.util.Locale
import kotlin.math.roundToInt

/** A titled, collapsible group inside the tool popover, so the rarely used controls stay one tap away. */
@Composable private fun PopoverSection(title: String, initiallyOpen: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(initiallyOpen) }
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().clip(FolioShapes.shape).clickable(role = androidx.compose.ui.semantics.Role.Button) { open = !open }.padding(vertical = FolioSpacing.dp8),
            verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Icon(FolioIcons.ChevronDown, if (open) "Collapse $title" else "Expand $title", Modifier.size(20.dp).folioDisclosure(open), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FolioExpand(open) { Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8), content = content) }
    }
}

@Composable private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, hint: String? = null, enabled: Boolean = true) {
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(checked, null, enabled = enabled)
        }
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

internal val Tool.hasSettingsTabs: Boolean
    get() = this in DrawingTools || this == Tool.ERASER

@Composable internal fun ToolOptionsPanel(
    tool: Tool, options: ToolOptions, onChange: (ToolOptions) -> Unit, quick: QuickColorsState,
    presets: ToolPresetState?, onApplyPreset: ((ToolPreset) -> Unit)?, pinned: Boolean,
) {
    val label = toolLabel(tool)
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("preferences", 0)
    Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (tool in ShapePickerTools) "Shape settings" else "$label settings", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            if (tool.hasSettingsTabs || tool == Tool.LASER) TextButton({ onChange(ToolOptions.defaults(tool)) }) { Text("Reset") }
        }
        when {
            tool == Tool.LASER -> {
                Text("Point with a hovering pen, or draw a fading trail on the page.", style = MaterialTheme.typography.bodyMedium)
                CommitSlider("Pointer size", options.width, AppPrefs.laserSizeRange, { String.format(Locale.ROOT, "%.1f dp", it) }) {
                    onChange(options.copy(width = AppPrefs.laserSize(it)))
                }
                Text("Trail duration", style = MaterialTheme.typography.labelLarge)
                FolioButtonGroup(Modifier.fillMaxWidth()) {
                    LaserDuration.entries.forEach { duration ->
                        toggleableItem(options.laserDuration == duration, duration.label,
                            { onChange(options.copy(laserDuration = duration)) }, weight = 1f)
                    }
                }
                Text("Colour", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                    ToolOptions.LASER_COLORS.forEachIndexed { index, c ->
                        InkColorDot(c, options.color == c, { onChange(options.copy(color = c)) }, touch = 48.dp, dot = 32.dp,
                            label = "${ToolOptions.LASER_COLOR_NAMES[index]} laser")
                    }
                }
            }
            !tool.hasSettingsTabs -> ToolGuide(tool)
            else -> {
                val practice = tool == Tool.PEN || tool == Tool.HIGHLIGHTER || tool == Tool.ERASER
                var page by rememberSaveable(tool) { mutableIntStateOf(0) }
                val scratch = remember(tool) { lazy { ScratchInk(tool) } }
                FolioButtonGroup(Modifier.fillMaxWidth()) {
                    toggleableItem(page == 0, if (tool == Tool.ERASER) "Size" else "Style", { page = 0 }, weight = 1f)
                    toggleableItem(page == 1, "Behaviour", { page = 1 }, weight = 1f)
                    if (practice) toggleableItem(page == 2, "Try it", { page = 2 }, weight = 1f)
                }
                val body = if (pinned) Modifier.weight(1f, fill = false).verticalScroll(key(tool, page) { rememberScrollState() }) else Modifier
                Column(body, verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                    when (page) {
                        1 -> ToolBehaviourPage(tool, options, onChange, prefs)
                        2 -> ToolPractice(tool, options, scratch.value, prefs)
                        else -> ToolStylePage(tool, options, onChange, quick, presets, onApplyPreset)
                    }
                }
            }
        }
    }
}

@Composable private fun ToolStylePage(
    tool: Tool, options: ToolOptions, onChange: (ToolOptions) -> Unit, quick: QuickColorsState,
    presets: ToolPresetState?, onApplyPreset: ((ToolPreset) -> Unit)?
) {
    val group = WidthPresets.group(tool, options.style)
    val range = WidthPresets.range(group)
    // Only the sample tracks a moving slider. A completed drag updates the document once.
    var width by remember(tool, options) { mutableFloatStateOf(options.width) }
    var opacity by remember(tool, options) { mutableFloatStateOf(options.opacity) }
    if (tool == Tool.ERASER) EraserSample(width)
    else InkSample(tool, options.color, width, opacity, options.style)
    PopoverSlider(if (tool == Tool.ERASER) "Eraser diameter" else "Width",
        String.format(Locale.ROOT, "%.1f pt", width), width, range,
        { width = WidthPresets.clamp(group, it) }, onFinished = { onChange(options.copy(width = width)) })
    if (tool != Tool.ERASER) {
        PopoverSlider("Opacity", "${(opacity * 100).roundToInt()}%", opacity, 0.05f..1f,
            { opacity = it }, onFinished = { onChange(options.copy(opacity = opacity)) })
    }
    if (StrokeStyle.brushes(tool).isNotEmpty()) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val widths = remember(context) { WidthPresetState(context.getSharedPreferences("ink-tools", 0)) }
        Text("Brush", style = MaterialTheme.typography.labelLarge)
        BrushPicker(tool, options) { onChange(options.withBrush(tool, it, widths)) }
        Spacer(Modifier.height(FolioSpacing.dp4))
    }
    if (tool != Tool.ERASER) InkColorsSection(options, onChange, quick, InkColors.groupOf(tool))
    if (tool in ShapePickerTools) {
        Text("Line style", style = MaterialTheme.typography.labelLarge)
        // M3e button group: these are one choice, so they read as connected toggles.
        StrokeStyle.PATTERNS.chunked(3).forEach { row ->
            FolioButtonGroup { row.forEach { style -> toggleableItem(options.style == style, style.label, { onChange(options.copy(style = style)) }) } }
        }
    }
    if (presets != null && tool in DrawingTools) PopoverSection("Presets") { ToolPresetSection(tool, options, presets, onApplyPreset) }
}

/** A preference slider that only writes when the finger lifts, for settings that are costly to apply per frame. */
@Composable private fun CommitSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, text: (Float) -> String, onCommit: (Float) -> Unit
) {
    var dragging by remember(value, label) { mutableStateOf<Float?>(null) }
    val shown = dragging ?: value
    PopoverSlider(label, text(shown), shown, range, { dragging = it }, onFinished = { dragging?.let(onCommit); dragging = null })
}

@Composable private fun ToolBehaviourPage(tool: Tool, options: ToolOptions, onChange: (ToolOptions) -> Unit, prefs: SharedPreferences) {
    if (tool == Tool.PEN) {
        val smoothing by rememberPref(prefs, AppPrefs.PEN_SMOOTHING) { AppPrefs.penSmoothing(it.getFloat(AppPrefs.PEN_SMOOTHING, AppPrefs.DEFAULT_PEN_SMOOTHING)) }
        CommitSlider("Smoothing", smoothing, 0f..1f, { if (it == 0f) "Off" else "${(it * 100).roundToInt()}%" }) {
            prefs.edit().putFloat(AppPrefs.PEN_SMOOTHING, AppPrefs.penSmoothing(it)).apply()
        }
        // Soft ends and speed thinning are the ballpoint's; the other brushes carry their own feel.
        if (options.style == StrokeStyle.SOLID) {
            // Soft ends restyle every ballpoint stroke, so the costly re-render happens once, on release.
            val taper by rememberPref(prefs, AppPrefs.INK_TAPER) { AppPrefs.inkTaper(it.getFloat(AppPrefs.INK_TAPER, 0f)) }
            CommitSlider("Soft stroke ends", taper, 0f..1f, { if (it == 0f) "Off" else "${(it * 100).roundToInt()}%" }) {
                prefs.edit().putFloat(AppPrefs.INK_TAPER, AppPrefs.inkTaper(it)).apply()
            }
            val thinner by rememberPref(prefs, AppPrefs.PEN_SPEED_WIDTH) { it.getBoolean(AppPrefs.PEN_SPEED_WIDTH, AppPrefs.DEFAULT_PEN_SPEED_WIDTH) }
            SwitchRow("Thinner when fast", thinner, { prefs.edit().putBoolean(AppPrefs.PEN_SPEED_WIDTH, it).apply() })
        } else Text(when (options.style) {
            StrokeStyle.FOUNTAIN -> "The fountain pen swells under a firm press and thins on fast strokes."
            StrokeStyle.PENCIL -> "Pressure darkens the pencil."
            StrokeStyle.MARKER -> "The marker lays down one even width, whatever the pressure."
            else -> "The flat nib is thick across and thin along a 45° line; pressure widens it."
        }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (options.style != StrokeStyle.MARKER) SwitchRow("Pressure-sensitive width", options.pressure, { onChange(options.copy(pressure = it)) })
        if (options.pressure && options.style != StrokeStyle.MARKER) {
            FolioButtonGroup(Modifier.fillMaxWidth()) {
                PenPressure.Feel.entries.forEach { feel ->
                    toggleableItem(PenPressure.Feel.matching(options.pressureCurve, options.pressureSensitivity) == feel, feel.label,
                        { onChange(options.copy(pressureCurve = feel.curve, pressureSensitivity = feel.sensitivity)) }, weight = 1f)
                }
            }
            PopoverSection("Fine-tune pressure") {
                CommitSlider("Sensitivity", PenPressure.sensitivity(options.pressureSensitivity), PenPressure.sensitivityRange,
                    { String.format(Locale.ROOT, "%.2f×", it) }) { onChange(options.copy(pressureSensitivity = it)) }
                CommitSlider("Width variation", PenPressure.variation(options.pressureVariation), PenPressure.variationRange,
                    { "${(it * 100).roundToInt()}%" }) { onChange(options.copy(pressureVariation = it)) }
                CommitSlider("Response curve", PenPressure.curve(options.pressureCurve), PenPressure.curveRange,
                    { String.format(Locale.ROOT, "%.2f", it) }) { onChange(options.copy(pressureCurve = it)) }
                TextButton({ onChange(options.copy(pressure = true, pressureSensitivity = 1f, pressureVariation = 1f, pressureCurve = 1f)) }) { Text("Reset pressure") }
            }
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val lowLatency by rememberPref(prefs, AppPrefs.LOW_LATENCY_INK) { it.getBoolean(AppPrefs.LOW_LATENCY_INK, AppPrefs.DEFAULT_LOW_LATENCY_INK) }
            SwitchRow("Low-latency ink", lowLatency, { prefs.edit().putBoolean(AppPrefs.LOW_LATENCY_INK, it).apply() },
                hint = "Ballpoint ink follows the tip more closely; other brushes predict the tip in their own shape. Turn off if it flickers on lift.")
        }
    }
    if (tool == Tool.HIGHLIGHTER) {
        val tilt by rememberPref(prefs, AppPrefs.HIGHLIGHTER_TILT) { it.getBoolean(AppPrefs.HIGHLIGHTER_TILT, AppPrefs.DEFAULT_HIGHLIGHTER_TILT) }
        SwitchRow("Tilt widens the highlighter", tilt, { prefs.edit().putBoolean(AppPrefs.HIGHLIGHTER_TILT, it).apply() })
    }
    if (tool in ShapePickerTools) {
        val measurements by rememberPref(prefs, EditorQuickPrefs.SHAPE_MEASUREMENTS) { it.getBoolean(EditorQuickPrefs.SHAPE_MEASUREMENTS, true) }
        SwitchRow("Live measurements", measurements, { prefs.edit().putBoolean(EditorQuickPrefs.SHAPE_MEASUREMENTS, it).apply() })
        val snap by rememberPref(prefs, "mathSnap") { it.getBoolean("mathSnap", true) }
        SwitchRow("Snap to grid and 15°", snap, { prefs.edit().putBoolean("mathSnap", it).apply() })
        if (tool == Tool.GRAPH) PopoverSection("Graph axes") { GraphStyleSection(options) }
    }
    if (tool == Tool.ERASER) {
        val pressure by rememberPref(prefs, EditorQuickPrefs.ERASER_PRESSURE) { it.getBoolean(EditorQuickPrefs.ERASER_PRESSURE, true) }
        SwitchRow("Pressure-sensitive size", pressure, { prefs.edit().putBoolean(EditorQuickPrefs.ERASER_PRESSURE, it).apply() })
        val whole by rememberPref(prefs, EditorQuickPrefs.ERASER_WHOLE_STROKE) { it.getBoolean(EditorQuickPrefs.ERASER_WHOLE_STROKE, false) }
        SwitchRow("Erase whole strokes", whole, { prefs.edit().putBoolean(EditorQuickPrefs.ERASER_WHOLE_STROKE, it).apply() })
        val single by rememberPref(prefs, EditorQuickPrefs.ERASER_SINGLE_STROKE) { it.getBoolean(EditorQuickPrefs.ERASER_SINGLE_STROKE, false) }
        SwitchRow("Return to previous tool", single, { prefs.edit().putBoolean(EditorQuickPrefs.ERASER_SINGLE_STROKE, it).apply() },
            hint = "After one eraser stroke.")
    }
    if (tool == Tool.PEN || tool == Tool.HIGHLIGHTER || tool in ShapePickerTools) PopoverSection("Shape assist") { ShapeAssistSettings() }
    if (tool == Tool.PEN || tool == Tool.HIGHLIGHTER || tool == Tool.ERASER) PopoverSection("Scribble to erase") { ScribbleSettingsSection(showPracticeInitially = false) }
}

/** Keep the two common eraser choices next to its diameter, using the same settings as Behaviour. */
@Composable internal fun EraserShortcuts() {
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("preferences", 0)
    @Composable fun choice(key: String, label: String) {
        val enabled by rememberPref(prefs, key) { it.getBoolean(key, false) }
        FilterChip(enabled, { prefs.edit().putBoolean(key, !enabled).apply() },
            label = { Text(label, maxLines = 1) },
            leadingIcon = if (enabled) { { Icon(FolioIcons.Check, null, Modifier.size(16.dp)) } } else null)
    }
    choice(EditorQuickPrefs.ERASER_WHOLE_STROKE, "Whole strokes")
    choice(EditorQuickPrefs.ERASER_SINGLE_STROKE, "Return after one")
}
