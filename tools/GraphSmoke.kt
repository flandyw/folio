package com.folio.notes

import com.folio.notes.ink.graph.GraphAxes
import com.folio.notes.ink.graph.GraphFrame
import com.folio.notes.ink.graph.GraphFunction
import com.folio.notes.ink.graph.GraphGlyphs
import com.folio.notes.ink.graph.GraphOrigin
import com.folio.notes.ink.graph.GraphStyle
import com.folio.notes.ink.graph.graphNumber
import com.folio.notes.ink.graph.graphPiLabel
import com.folio.notes.ink.graph.rangeNumber
import com.folio.notes.model.InkPoint
import com.folio.notes.model.Stroke
import com.folio.notes.model.Tool

private var checks = 0
private fun check(ok: Boolean, what: String) { checks++; if (!ok) throw AssertionError("FAILED: $what") }

fun main() {
    val draft = Stroke(Tool.GRAPH, 0, 2f, listOf(InkPoint(0f, 0f), InkPoint(300f, 200f)))
    fun box(strokes: List<Stroke>): List<InkPoint> = strokes.flatMap { it.points }

    // Labels: decimals, negatives, π fractions.
    check(graphNumber(0.5) == "0.5" && graphNumber(-1.5) == "-1.5" && graphNumber(3.0) == "3" && graphNumber(0.1 * 3) == "0.3", "number labels")
    check(graphPiLabel(1, 2) == "π/2" && graphPiLabel(2, 2) == "π" && graphPiLabel(3, 2) == "3π/2" && graphPiLabel(4, 2) == "2π" && graphPiLabel(-2, 4) == "-π/2" && graphPiLabel(0, 2) == "0", "pi labels")
    check(GraphGlyphs.supports("3π/2") && GraphGlyphs.supports("-0.25") && GraphGlyphs.supports("O"), "glyphs")

    check(GraphGlyphs.width("0.5") < GraphGlyphs.width("005"), "decimal points have compact spacing")
    for (text in listOf("0.5", "-1.5", "3π/2", ".", "Time (s)")) {
        check(GraphGlyphs.polylines(text).flatten().all { it.x >= 0f && it.x <= GraphGlyphs.width(text) + .001f },
            "label measurement contains ink: $text")
    }
    // The screenshot's trig preset: the y name must stay above the highest tick label.
    for (size in listOf(300f, 600f, 1200f)) {
        val large = draft.copy(points = listOf(InkPoint(0f, 0f), InkPoint(size, size)))
        val trig = GraphStyle.PRESETS.first { it.first == "Trig (π)" }.second
        val unnamed = GraphAxes.strokes(large, trig.copy(letters = false))
        val named = GraphAxes.strokes(large, trig.copy(xName = ""))
        val name = named.drop(unnamed.size).flatMap { it.points }
        check(name.isNotEmpty() && name.maxOf { it.y } < size / 8f - 14f,
            "y name clears top number at size $size")
        val labels = GraphAxes.strokes(large, trig.copy(ticks = false, letters = false, originLabel = false)).drop(5)
        check(labels.isNotEmpty() && labels.all { stroke ->
            stroke.points.maxOf { it.y } - stroke.points.minOf { it.y } <= 15.41f
        }, "large graphs keep labels small at size $size")
    }

    // Old nine-field preference strings still read, and every style round-trips.
    val old = GraphStyle.decode("CORNER|6|5|1|1|1|0|1|0")
    check(old.origin == GraphOrigin.CORNER && old.step == 5.0 && old.squareCells && old.stepY == 0.0, "legacy decode")
    GraphStyle.PRESETS.forEach { (name, p) -> check(GraphStyle.decode(p.encode()) == p, "round trip $name") }
    check(GraphStyle.decode("garbage|99|-3") == GraphStyle.DEFAULT, "garbage repair")

    // Every origin x every preset stays inside the dragged frame, and the default is unchanged.
    for (origin in GraphOrigin.entries) for ((name, p) in GraphStyle.PRESETS) {
        val pts = box(GraphAxes.strokes(draft, p.copy(origin = origin)))
        check(pts.isNotEmpty(), "$origin $name draws")
        check(pts.all { it.x >= -5f && it.x <= 305f && it.y >= -5f && it.y <= 205f }, "$origin $name inside frame (arrow wings and ticks may straddle an edge axis)")
    }
    val headSizes = listOf(80f, 200f, 1000f).map { size ->
        val graph = GraphAxes.strokes(draft.copy(points = listOf(InkPoint(0f, 0f), InkPoint(size, size))))
        val head = graph.first { it.points.size == 3 }.points
        kotlin.math.hypot(head[0].x - head[1].x, head[0].y - head[1].y)
    }
    check(headSizes.all { kotlin.math.abs(it - headSizes.first()) < .001f }, "arrowheads keep their size as the graph grows")
    check(GraphAxes.strokes(draft).size == 6, "default is two axes + four arrowheads")
    check(GraphAxes.strokes(draft, GraphStyle(origin = GraphOrigin.CORNER)).size == 4, "corner origin has two arrowheads")
    check(GraphAxes.strokes(draft, GraphStyle(origin = GraphOrigin.BOTTOM)).size == 5, "bottom origin has three arrowheads")

    // Square cells: a wide frame gets more vertical-line divisions than horizontal ones, same spacing.
    val grid = GraphStyle(divisions = 4, grid = true, arrows = false)
    val lines = GraphAxes.strokes(draft, grid).filter { it.opacity < 1f }
    val vertical = lines.filter { it.points[0].x == it.points[1].x }
    val horizontal = lines.filter { it.points[0].y == it.points[1].y }
    check(vertical.size > horizontal.size, "wide frame has more columns than rows")
    check(lines.all { it.width < draft.width }, "grid is thinner than axes")
    val xs = vertical.map { it.points[0].x }.sorted().distinct()
    check(xs.zipWithNext().all { (a, b) -> (Math.abs((b - a) - 25f) < .01f || Math.abs((b - a) - 50f) < .01f) }, "square cell spacing")
    val loose = GraphAxes.strokes(draft, grid.copy(squareCells = false)).filter { it.opacity < 1f }
    check(loose.filter { it.points[0].x == it.points[1].x }.size == loose.filter { it.points[0].y == it.points[1].y }.size, "non-square cells keep equal counts")

    // Thin frames drop labels rather than drawing outside them.
    val tiny = Stroke(Tool.GRAPH, 0, 2f, listOf(InkPoint(0f, 0f), InkPoint(40f, 30f)))
    check(box(GraphAxes.strokes(tiny, GraphStyle.PRESETS[0].second)).all { it.x in -0.01f..40.01f && it.y in -0.01f..30.01f }, "tiny frame")

    check(GraphAxes.stepLabel(GraphStyle(numbers = true, step = 0.5)) == "1 div = 0.5", "step label")
    check(GraphAxes.stepLabel(GraphStyle(numbers = true, piDen = 2)) == "1 div = π/2, 1", "pi step label names y's unit too")
    check(GraphAxes.stepLabel(GraphStyle(numbers = true, piDen = 4, stepY = 0.5)) == "1 div = π/4, 0.5", "pi step label with own y units")
    check(GraphAxes.stepLabel(GraphStyle(numbers = true, step = 2.0, stepY = 2.0)) == "1 div = 2", "equal units read once")
    // Function parser: the way students type it.
    fun f(text: String, x: Double) = GraphFunction.parse(text)!!(x)
    fun near(a: Double, b: Double) = kotlin.math.abs(a - b) < 1e-9
    check(near(f("2x^2 - 3x + 1", 2.0), 3.0), "polynomial")
    check(near(f("-x^2", 3.0), -9.0), "unary minus binds looser than ^")
    check(near(f("sin 2x", 1.0), Math.sin(2.0)) && near(f("sin(x)^2", 1.0), Math.sin(1.0) * Math.sin(1.0)), "function arguments")
    check(near(f("e^-x", 1.0), Math.exp(-1.0)) && near(f("exp(x)", 0.0), 1.0), "e and exp")
    check(near(f("|x - 1|", -2.0), 3.0) && near(f("(x+1)(x-2)", 3.0), 4.0) && near(f("y = 3x", 2.0), 6.0), "abs, brackets, y= prefix")
    check(near(f("ln x + log 100", Math.E), 3.0) && near(f("2πx", 1.0), 2 * Math.PI) && near(f("asin 1", 0.0), Math.PI / 2), "logs, pi, asin")
    check(near(f("x^2(x+1)", 2.0), 12.0) && near(f("2^x^2", 2.0), 16.0) && near(f("x^-2", 2.0), 0.25), "^ binds tighter than juxtaposition, right to left")
    check(near(f("e^-x^2", 1.0), Math.exp(-1.0)) && near(f("x^(2x)", 2.0), 16.0) && near(f("sin x^2", 2.0), Math.sin(4.0)), "signed and bracketed exponents")
    check(near(f("f(x) = x", 3.0), 3.0) && near(f("F (x)=\tx\t+ 1", 3.0), 4.0) && near(f(" y\t= 2x", 1.0), 2.0) && near(f("x\t-\n1", 3.0), 2.0), "spaced prefixes and tabs")
    check(GraphFunction.parse("y") == null && near(f("2 x", 3.0), 6.0), "bare expressions unchanged")
    check(GraphFunction.parse("x +") == null && GraphFunction.error("sinh x") != null && GraphFunction.error("") == null, "bad input refused")

    // Custom ranges: x 2..8, y -1..10 cross at the left edge, at y = 0.
    val ranged = GraphStyle(ranged = true, xMin = 2.0, xMax = 8.0, yMin = -1.0, yMax = 10.0, squareCells = false,
        ticks = true, numbers = true, arrows = false)
    val r = GraphAxes.strokes(draft, ranged)
    val yAxis = r[1].points
    check(yAxis[0].x == 0f && yAxis[1].x == 0f, "y axis on the left edge when 0 is left of the range")
    val xAxisY = r[0].points[0].y
    check(kotlin.math.abs(xAxisY - 200f * 10f / 11f) < .01f, "x axis at y = 0")
    check(GraphStyle(ranged = true, xMin = 3.0, xMax = 1.0).usesRange.not() && ranged.usesRange, "broken range falls back")
    check(GraphStyle.decode(ranged.copy(xName = "t", yName = "v(t)", plot = "x^2|1").encode()).let { it.xName == "t" && it.yName == "v(t)" && it.plot == "x^2|1" && it.usesRange },
        "range, names and plot round-trip")
    // Square cells take the range's own shape: 6 x divisions by 11 y divisions.
    val square = GraphAxes.strokes(draft, ranged.copy(squareCells = true)).flatMap { it.points }
    check(square.maxOf { it.y } <= 200.01f && kotlin.math.abs(square.maxOf { it.x } - 200f * 6f / 11f) < .5f, "ranged square cells keep the range's aspect")

    val box200 = draft.copy(points = listOf(InkPoint(0f, 0f), InkPoint(200f, 200f)))
    // Range limits keep every digit through the preference string; old rounded strings still read.
    val fine = GraphStyle(ranged = true, xMin = 0.0001, xMax = 0.0004, yMin = -2.5e-5, yMax = 123.4567, squareCells = false)
    check(GraphStyle.decode(fine.encode()) == fine && fine.usesRange, "fine range round-trips")
    check(rangeNumber(0.0001) == "0.0001" && rangeNumber(-5.0) == "-5" && rangeNumber(20.0) == "20" && rangeNumber(0.0) == "0", "range field text")
    check(GraphStyle.decode("CENTRE|4|1|0|0|0|0|1|0|0|0|0|1|1|-20|20|-5|5.5").let { it.xMin == -20.0 && it.yMax == 5.5 && it.usesRange }, "legacy range string")
    check(GraphStyle.rangeError(-20.0, 20.0, 0.1) != null && GraphStyle.rangeError(-20.0, 20.0, 1.0) == null &&
        GraphStyle.rangeError(2.0, 1.0, 1.0) != null && GraphStyle.rangeError(0.0, 2e4, 100.0) != null, "range errors")

    // A sliver range with square cells can't collapse a side to zero at a far page position.
    for (xNarrow in listOf(true, false)) {
        val sliver = if (xNarrow) GraphStyle(ranged = true, xMin = 0.0, xMax = 1e-6, yMin = -100.0, yMax = 100.0)
            else GraphStyle(ranged = true, xMin = -100.0, xMax = 100.0, yMin = 0.0, yMax = 1e-6)
        val a = InkPoint(1000f, 1000f); val b = InkPoint(1300f, 1200f)
        check(sliver.usesRange && GraphFrame.of(a, b, sliver) == null, "sliver frame refused (x narrow: $xNarrow)")
        check(GraphAxes.strokes(draft.copy(points = listOf(a, b)), sliver).isEmpty(), "sliver frame draws nothing (x narrow: $xNarrow)")
        val fit = GraphFrame.of(InkPoint(0f, 0f), InkPoint(300f, 200f), GraphStyle(ranged = true))!!
        check(fit.width > 0f && fit.height > 0f, "ordinary ranged frame still fits")
    }

    // Names with descenders are fitted by their ink, not their cap height: nothing leaves the frame.
    for (name in listOf("py", "g", "(q)")) for (origin in GraphOrigin.entries) {
        val pts = box(GraphAxes.strokes(box200, GraphStyle(origin = origin, letters = true, xName = name, yName = name, arrows = false)))
        check(pts.all { it.x in -.01f..200.01f && it.y in -.01f..200.01f }, "name $name stays in the frame ($origin)")
    }
    check(GraphAxes.strokes(box200, GraphStyle(letters = true, xName = "py", yName = "")).size > 6, "a name with descenders still draws when there is room")
    // On a bottom-edge axis a descender used to hang below the frame when the tick was shorter than it.
    val flat = draft.copy(points = listOf(InkPoint(0f, 0f), InkPoint(600f, 100f)))
    val flatStyle = GraphStyle(origin = GraphOrigin.CORNER, divisions = 2, letters = true, yName = "", arrows = false)
    check(box(GraphAxes.strokes(flat, flatStyle.copy(xName = "py"))).all { it.y <= 100.01f }, "bottom-edge name with descenders stays in the frame")
    check(GraphAxes.strokes(flat, flatStyle.copy(xName = "x")).size > GraphAxes.strokes(flat, flatStyle.copy(xName = "")).size, "bottom-edge name without descenders still draws")

    // Plotting: y = x on a centred 4-division square grid is the diagonal, clipped to the frame.
    val diag = GraphAxes.strokes(box200, GraphStyle(plot = "x")).last().points
    check(diag.size > 50 && diag.all { kotlin.math.abs(it.x + it.y - 200f) < .01f }, "y = x is the diagonal")
    val tan = GraphAxes.strokes(box200, GraphStyle(divisions = 4, plot = "tan x", arrows = false))
    check(tan.size - 2 >= 2 && tan.flatMap { it.points }.all { it.y in -.01f..200.01f }, "tan breaks at its asymptotes and stays in the frame")

    // Names: the font covers both alphabets, and an unnamed axis draws nothing.
    check(GraphGlyphs.supports("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ()θ'") && !GraphGlyphs.supports("ä"), "alphabet")
    check(GraphStyle.cleanName("Time (s)!!") == "Time (s)", "names keep drawable characters")
    val named = GraphAxes.strokes(box200, GraphStyle(letters = true, xName = "t", yName = "")).size
    check(named > GraphAxes.strokes(box200, GraphStyle(letters = true, xName = "", yName = "")).size, "x name drawn, y left blank")

    println("graph smoke ok ($checks checks)")
}
