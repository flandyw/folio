@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.folio.notes.editor.toolbar

import com.folio.notes.ui.FilterChip
import com.folio.notes.ui.FolioIcons
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.folio.notes.ink.graph.GraphAxes
import com.folio.notes.ink.graph.GraphFunction
import com.folio.notes.ink.graph.GraphOrigin
import com.folio.notes.ink.graph.GraphStyle
import com.folio.notes.ink.graph.graphNumber
import com.folio.notes.ink.graph.rangeNumber
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.OutlinedButton
import com.folio.notes.ui.TextButton
import com.folio.notes.ui.semanticsLabel
import com.folio.notes.model.InkPoint
import com.folio.notes.model.Stroke
import com.folio.notes.model.Tool
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing

/**
 * How the graph tool dresses the axes it draws. The choices live in one preference string the
 * editor watches, so a change here lands on the page immediately; the preview is drawn by
 * [GraphAxes] itself, so it can never drift from what a drag produces.
 */
@Composable internal fun GraphStyleSection(options: ToolOptions) {
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("preferences", 0)
    var style by remember { mutableStateOf(GraphStyle.load(prefs)) }
    fun update(next: GraphStyle) { style = next; GraphStyle.save(prefs, next) }
    @Composable fun Label(text: String) = Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    @Composable fun Chips(content: @Composable () -> Unit) =
        FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) { content() }
    @Composable fun Toggle(label: String, on: Boolean, enabled: Boolean = true, set: (Boolean) -> Unit) =
        FilterChip(selected = on, enabled = enabled, onClick = { set(!on) }, label = { Text(label) })

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
        Text("Drag to size the diagram. Everything below is drawn as ordinary ink, so it can still be edited and erased by hand.",
            style = MaterialTheme.typography.bodySmall)
        Canvas(Modifier.fillMaxWidth().height(160.dp).clip(FolioShapes.shape)
            .background(inkPreviewPaper(Color(options.color)))
            .semanticsLabel("Graph preview")) {
            val pad = 14.dp.toPx()
            val draft = Stroke(Tool.GRAPH, options.color, options.width,
                listOf(InkPoint(pad, pad), InkPoint(size.width - pad, size.height - pad)), options.opacity, options.style)
            val weight = options.width.dp.toPx().coerceAtLeast(1f)
            GraphAxes.strokes(draft, style).forEach { stroke ->
                val ink = Color(options.color).copy(alpha = stroke.opacity)
                val w = if (stroke.width < draft.width) weight * stroke.width / draft.width else weight
                stroke.points.zipWithNext().forEach { (from, to) ->
                    drawLine(ink, Offset(from.x, from.y), Offset(to.x, to.y), strokeWidth = w)
                }
            }
        }
        Chips {
            GraphStyle.PRESETS.forEach { (name, preset) ->
                // A preset dresses the axes; the paper shape, names and plotted function stay the student's.
                val applied = preset.copy(square = style.square, xName = style.xName, yName = style.yName, plot = style.plot)
                FilterChip(selected = style == applied, onClick = { update(applied) }, label = { Text(name) })
            }
        }

        Label("Axes cross")
        Chips {
            GraphOrigin.entries.forEach { origin ->
                FilterChip(selected = !style.ranged && style.origin == origin,
                    onClick = { update(style.copy(origin = origin, ranged = false)) }, label = { Text(origin.label) })
            }
            FilterChip(selected = style.ranged, onClick = { update(style.copy(ranged = true)) }, label = { Text("Custom range") })
        }
        if (style.ranged) {
            val pi = if (style.piDen > 0) "π" else ""
            GraphRangeRow("x", pi, style.xMin, style.xMax, style.xRangeStep) { lo, hi -> update(style.copy(xMin = lo, xMax = hi)) }
            GraphRangeRow("y", "", style.yMin, style.yMax, style.yUnit) { lo, hi -> update(style.copy(yMin = lo, yMax = hi)) }
            Text("The axes cross at 0, or on the nearer edge when 0 is out of range. Each unit below is one division.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Label("Divisions per half axis")
            Chips {
                GraphStyle.DIVISIONS.forEach { count ->
                    FilterChip(selected = style.divisions == count, onClick = { update(style.copy(divisions = count)) },
                        label = { Text(if (count == 0) "None" else count.toString()) })
                }
            }
        }

        // A plot is measured in these units too, so they stay while one is set even with Numbers off.
        if (style.ranged || style.numbers || style.function != null) {
            // A unit that would break a working custom range is greyed out rather than silently dropping the range.
            fun fits(next: GraphStyle) = !next.ranged || next.usesRange || !style.usesRange
            @Composable fun UnitChip(selected: Boolean, next: GraphStyle, label: String) =
                FilterChip(selected = selected, enabled = fits(next), onClick = { update(next) }, label = { Text(label) })
            // Switching to π reframes a custom x range as one full turn, since -5..5 in π is rarely meant.
            val pi = style.copy(piDen = if (style.piDen > 0) 0 else 2).let { if (it.piDen > 0 && it.ranged) it.copy(xMin = 0.0, xMax = 2.0) else it }
            val ownY = style.copy(stepY = if (style.stepY > 0.0) 0.0 else style.step)
            val xUnits = if (style.piDen > 0) GraphStyle.PI_DENOMINATORS.map { style.copy(piDen = it) } else GraphStyle.STEPS.map { style.copy(step = it) }
            val yUnits = if (style.stepY > 0.0) GraphStyle.STEPS.map { style.copy(stepY = it) } else emptyList()
            val blocked = (xUnits + yUnits + pi + ownY).any { !fits(it) }
            Label(if (style.piDen > 0) "x division" else "Units per division")
            Chips {
                xUnits.forEach { next ->
                    if (style.piDen > 0) UnitChip(style.piDen == next.piDen, next, if (next.piDen == 1) "π" else "π/${next.piDen}")
                    else UnitChip(style.step == next.step, next, graphNumber(next.step))
                }
            }
            Chips {
                Toggle("x in π", style.piDen > 0, fits(pi)) { update(pi) }
                Toggle("Own y units", style.stepY > 0.0, fits(ownY)) { update(ownY) }
            }
            if (style.stepY > 0.0) {
                Label("y units per division")
                Chips {
                    yUnits.forEach { next -> UnitChip(style.stepY == next.stepY, next, graphNumber(next.stepY)) }
                }
            }
            if (blocked) Text("Greyed-out choices would give the custom range over ${GraphStyle.MAX_RANGE_DIVISIONS} divisions. Narrow the range first.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Label("Show")
        val divided = style.ranged || style.divisions > 0
        Chips {
            Toggle("Grid", style.grid, divided) { update(style.copy(grid = it)) }
            Toggle("Ticks", style.ticks, divided) { update(style.copy(ticks = it)) }
            Toggle("Numbers", style.numbers, divided) { update(style.copy(numbers = it)) }
            Toggle("Axis names", style.letters) { update(style.copy(letters = it)) }
            Toggle("O at origin", style.originLabel) { update(style.copy(originLabel = it)) }
            Toggle("Arrowheads", style.arrows) { update(style.copy(arrows = it)) }
            Toggle("Square diagram", style.square, !(style.ranged && style.squareCells)) { update(style.copy(square = it)) }
            Toggle("Square cells", style.squareCells, divided) { update(style.copy(squareCells = it)) }
        }
        if (style.letters) Row(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            OutlinedTextField(style.xName, { update(style.copy(xName = GraphStyle.cleanName(it))) }, Modifier.weight(1f),
                label = { Text("x axis name") }, singleLine = true)
            OutlinedTextField(style.yName, { update(style.copy(yName = GraphStyle.cleanName(it))) }, Modifier.weight(1f),
                label = { Text("y axis name") }, singleLine = true)
        }

        Label("Plot a function")
        val plotError = GraphFunction.error(style.plot)
        OutlinedTextField(style.plot, { update(style.copy(plot = it.take(GraphFunction.MAX_LENGTH))) }, Modifier.fillMaxWidth(),
            prefix = { Text("y = ") }, placeholder = { Text("x^2 - 2x, sin 2x, e^-x") }, singleLine = true,
            isError = plotError != null,
            supportingText = { Text(plotError ?: "Drawn over every graph you drag while set. Radians; ln, log, sqrt, |x| work.") },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Ascii,
                autoCorrectEnabled = false, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            trailingIcon = if (style.plot.isEmpty()) null else ({
                IconButton({ update(style.copy(plot = "")) }) { Icon(FolioIcons.Close, contentDescription = "Clear function") }
            }))
        Chips {
            OutlinedButton({ update(style.copy(plot = "x^2")) }) { Text("Parabola") }
            OutlinedButton({ update(style.copy(plot = "sin x")) }) { Text("Sine") }
            OutlinedButton({ update(style.copy(plot = "e^-x")) }) { Text("Decay") }
        }
        GraphEvaluationField(style.function)
        TextButton({ update(GraphStyle.DEFAULT) }) { Text("Reset graph settings") }
    }
}

@Composable private fun GraphEvaluationField(function: GraphFunction?) {
    var x by remember { mutableStateOf("") }
    val result = remember(function, x) { GraphFunction.evaluate(function, x) }
    val message = when (result) {
        GraphFunction.Evaluation.Empty -> null
        GraphFunction.Evaluation.InvalidX -> "Enter a signed decimal for x"
        GraphFunction.Evaluation.InvalidFunction -> "Enter a valid function above"
        GraphFunction.Evaluation.Undefined -> "Undefined at this x"
        is GraphFunction.Evaluation.Value -> "y = ${result.y.toString().removeSuffix(".0")}"
    }
    OutlinedTextField(x, { x = it }, Modifier.fillMaxWidth(),
        label = { Text("Evaluate at x") }, singleLine = true,
        isError = result == GraphFunction.Evaluation.InvalidX,
        supportingText = if (message == null) null else ({ Text(message) }),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Ascii,
            autoCorrectEnabled = false, imeAction = androidx.compose.ui.text.input.ImeAction.Done))
}

/**
 * A "from … to …" pair for one axis of a custom range, in divisions of [step]. Typing keeps its
 * own text so "-" or "2." can sit there mid-edit; [apply] gets the pair only when it is drawable,
 * and otherwise the row says what to change.
 */
private const val RANGE_CHARS = 12

@Composable private fun GraphRangeRow(axis: String, unit: String, min: Double, max: Double, step: Double, apply: (Double, Double) -> Unit) {
    var lo by remember(unit) { mutableStateOf(rangeNumber(min)) }
    var hi by remember(unit) { mutableStateOf(rangeNumber(max)) }
    val a = lo.toDoubleOrNull(); val b = hi.toDoubleOrNull()
    val problem = when {
        a == null || b == null -> "Enter a number in both boxes"
        // The box shows the stored value written out in full, so it must still fit the box to stay editable.
        rangeNumber(a).length > RANGE_CHARS || rangeNumber(b).length > RANGE_CHARS -> "Use at most $RANGE_CHARS characters, without an exponent"
        else -> GraphStyle.rangeError(a, b, step)
    }
    // Applied whenever the draft becomes drawable, including when a new step makes a typed draft fit.
    val applyNow by rememberUpdatedState(apply)
    LaunchedEffect(a, b, problem) { if (problem == null && (a != min || b != max)) applyNow(a!!, b!!) }
    fun edit(nextLo: String, nextHi: String) { lo = nextLo; hi = nextHi }
    val keyboard = androidx.compose.foundation.text.KeyboardOptions(
        keyboardType = androidx.compose.ui.text.input.KeyboardType.Ascii, imeAction = androidx.compose.ui.text.input.ImeAction.Done)
    // Screen readers hear which axis and end a box is, and that π mode counts in multiples of π.
    val spoken = if (unit == "π") " in multiples of π" else ""
    @Composable fun End(name: String, value: String, onChange: (String) -> Unit, modifier: Modifier) =
        OutlinedTextField(value, onChange, modifier.semantics {
            contentDescription = "$axis axis $name$spoken"
            if (problem != null) error(problem)
        }, label = { Text("$axis ${name.lowercase()}") }, singleLine = true,
            isError = problem != null, keyboardOptions = keyboard, suffix = if (unit.isEmpty()) null else ({ Text(unit) }))
    Column(verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
        Row(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            End("From", lo, { edit(it.take(RANGE_CHARS), hi) }, Modifier.weight(1f))
            End("To", hi, { edit(lo, it.take(RANGE_CHARS)) }, Modifier.weight(1f))
        }
        if (problem != null) Text("$axis: $problem", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}
