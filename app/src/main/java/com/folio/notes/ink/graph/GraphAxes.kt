package com.folio.notes.ink.graph

import com.folio.notes.model.InkPoint
import com.folio.notes.model.Stroke
import com.folio.notes.model.Tool
import kotlin.math.min

/**
 * The axes, grid, ticks and labels the graph tool draws. Everything lands as ordinary line paths,
 * so a graph is editable, erasable and exportable exactly like hand-drawn ink.
 *
 * A drag from one corner to the other bounds the diagram; the style decides where the axes cross
 * and how the frame is dressed. The default style is the plain centred axes with open arrowheads
 * the tool has always drawn — no grid, ticks, numbers or letters.
 */
object GraphAxes {
    /** Which side of its anchor a label sits on: over a tick, or off to one side of an axis. */
    private enum class LabelAlign { LEFT, CENTRE, RIGHT }

    /** Digits smaller than this are unreadable, so labels are dropped rather than smudged. */
    const val MIN_GLYPH = 7f
    /** Arrowhead depth in page units, independent of the frame and axis lengths. */
    const val ARROW = 10f
    /** Ticks use a fraction of the frame's shorter side. */
    const val TICK = .022f
    /** Labels sit this far off the axis, as a multiple of their own height. */
    const val LABEL_GAP = .28f
    /** The grid is drawn this fraction as heavy and as dark as the axes. */
    const val GRID_WIDTH = .55f
    const val GRID_OPACITY = .4f

    /**
     * The ink for [draft] laid over the box its two corners bound, in the plain centred style.
     * Kept as its own overload so callers that never dress a graph need no style at all.
     */
    fun strokes(draft: Stroke): List<Stroke> = strokes(draft, GraphStyle.DEFAULT)

    /**
     * One axis laid along the frame, measured from its low end (left for x, bottom for y):
     * value 0 falls at [zero] (possibly off the frame), one division is [cell] long, divisions
     * [lo]..[hi] are candidates for ticks, and the other axis crosses at [cross].
     */
    private class Axis(val length: Float, val zero: Float, val cell: Float, val lo: Int, val hi: Int) {
        val cross = zero.coerceIn(0f, length)
        /** The axis runs past the crossing on its low / high side, so that end is free for an arrow. */
        val low get() = cross > .5f
        val high get() = cross < length - .5f
        fun at(i: Int) = zero + i * cell
    }

    /** The axis along a frame side of [length], from the crossing mode ([both] sides or one). */
    private fun crossingAxis(length: Float, both: Boolean, cell: Float, count: Int) =
        Axis(length, if (both) length / 2f else 0f, cell, if (both) -count else 0, count)

    /** The axis for a [min]..[max] range in divisions of [step]. */
    private fun rangeAxis(length: Float, min: Double, max: Double, step: Double): Axis {
        val cell = (length * step / (max - min)).toFloat()
        return Axis(length, (length * -min / (max - min)).toFloat(), cell,
            kotlin.math.ceil(min / step - 1e-9).toInt(), kotlin.math.floor(max / step + 1e-9).toInt())
    }

    /**
     * The ink for [draft] laid over the box its two corners bound. A drag too small to hold axes
     * draws nothing, and drag direction never changes the result.
     */
    fun strokes(draft: Stroke, style: GraphStyle): List<Stroke> {
        if (draft.points.size < 2) return emptyList()
        val frame = GraphFrame.of(draft.points.first(), draft.points.last(), style) ?: return emptyList()
        val ranged = style.usesRange
        val divided = ranged || style.divisions > 0
        val x: Axis; val y: Axis
        if (ranged) {
            x = rangeAxis(frame.width, style.xMin, style.xMax, style.xRangeStep)
            y = rangeAxis(frame.height, style.yMin, style.yMax, style.yUnit)
        } else {
            // Divisions along each half axis. With square cells the count fits the shorter half axis and
            // the longer one gets as many whole cells as it can hold, so a wide drag never stretches the grid.
            val halfX = frame.halfX(style); val halfY = frame.halfY(style)
            val d = style.divisions
            val cellX: Float; val cellY: Float; val countX: Int; val countY: Int
            if (d <= 0) {
                cellX = halfX; cellY = halfY; countX = 0; countY = 0
            } else if (style.squareCells) {
                val cell = min(halfX, halfY) / d
                cellX = cell; cellY = cell
                countX = (halfX / cell + .001f).toInt(); countY = (halfY / cell + .001f).toInt()
            } else {
                cellX = halfX / d; cellY = halfY / d; countX = d; countY = d
            }
            x = crossingAxis(frame.width, style.origin.xBoth, cellX, countX)
            y = crossingAxis(frame.height, style.origin.yBoth, cellY, countY)
        }
        fun px(s: Float) = frame.left + s
        fun py(s: Float) = frame.bottom - s
        val originX = px(x.cross); val originY = py(y.cross)
        val short = min(frame.width, frame.height)
        val head = ARROW
        val wing = head * .5f
        fun line(points: List<InkPoint>) = draft.copy(tool = Tool.LINE, points = points)
        fun line(vararg points: InkPoint) = line(points.toList())
        // The grid is a backdrop: thinner and fainter than the axes it sits behind.
        fun gridLine(vararg points: InkPoint) = draft.copy(
            tool = Tool.LINE, points = points.toList(),
            width = (draft.width * GRID_WIDTH).coerceAtLeast(.5f), opacity = draft.opacity * GRID_OPACITY
        )
        val out = mutableListOf<Stroke>()
        /** Division positions strictly inside the frame and off the other axis. */
        fun inner(axis: Axis) = (axis.lo..axis.hi).map(axis::at).filter { it > 1f && it < axis.length - 1f && kotlin.math.abs(it - axis.cross) > .5f }

        // Faint grid first, so the axes and their labels sit on top of it. Lines on the frame's own
        // edges are left out: the axis end (or nothing) already marks them.
        if (style.grid && divided) {
            inner(x).forEach { s -> out += gridLine(InkPoint(px(s), frame.top), InkPoint(px(s), frame.bottom)) }
            inner(y).forEach { s -> out += gridLine(InkPoint(frame.left, py(s)), InkPoint(frame.right, py(s))) }
        }

        // The axes themselves span the frame, whether they cross in the middle, at an edge or a corner.
        out += line(InkPoint(frame.left, originY), InkPoint(frame.right, originY))
        out += line(InkPoint(originX, frame.bottom), InkPoint(originX, frame.top))
        if (style.arrows) {
            // Only the ends that run past the crossing are free: a one-sided axis has just one arrowhead.
            if (x.low) out += line(InkPoint(frame.left + head, originY - wing), InkPoint(frame.left, originY), InkPoint(frame.left + head, originY + wing))
            if (x.high) out += line(InkPoint(frame.right - head, originY - wing), InkPoint(frame.right, originY), InkPoint(frame.right - head, originY + wing))
            if (y.high) out += line(InkPoint(originX - wing, frame.top + head), InkPoint(originX, frame.top), InkPoint(originX + wing, frame.top + head))
            if (y.low) out += line(InkPoint(originX - wing, frame.bottom - head), InkPoint(originX, frame.bottom), InkPoint(originX + wing, frame.bottom - head))
        }

        val tick = (short * TICK).coerceAtMost(7f)
        var glyph = (min(x.cell, y.cell) * .34f).coerceAtMost(14f)
        // Numbers on a bottom-edge axis hang inside the graph (the edge has no room below), and
        // numbers on a left-edge axis sit to its right, for the same reason.
        val xBelow = y.low; val yLeft = x.low
        // Leave the arrowhead and a little breathing room free of ticks and their numbers.
        val endGap = if (style.arrows) head + tick / 2f else 0f
        fun clear(axis: Axis, s: Float) = s >= -.01f && s <= axis.length + .01f && kotlin.math.abs(s - axis.cross) > .5f &&
            !(style.arrows && ((axis.high && s > axis.length - endGap) || (axis.low && s < endGap)))
        fun xText(i: Int) = if (style.piDen > 0) graphPiLabel(i, style.piDen) else graphNumber(i * style.step)
        fun yText(i: Int) = graphNumber(i * style.yUnit)

        if (divided) {
            val xs = (x.lo..x.hi).filter { clear(x, x.at(it)) }
            val ys = (y.lo..y.hi).filter { clear(y, y.at(it)) }
            // Wide labels (0.25, 3π/2) would run into their neighbours: shrink them a little if that
            // keeps them readable, otherwise label every other (or third…) division.
            var skip = 1
            if (style.numbers) {
                val widest = xs.maxOfOrNull { GraphGlyphs.width(xText(it)) } ?: 0f
                val room = x.cell * .9f
                if (widest * glyph > room) {
                    val fit = room / widest
                    if (fit >= MIN_GLYPH * 1.3f) glyph = fit
                    else skip = kotlin.math.ceil(widest * glyph / room).toInt().coerceAtLeast(1)
                }
            }
            for (i in xs) {
                val at = px(x.at(i))
                if (style.ticks) out += line(InkPoint(at, originY - tick / 2f), InkPoint(at, originY + tick / 2f))
                if (style.numbers && i % skip == 0) {
                    out += graphLabelStrokes(draft, xText(i), at, originY + (if (xBelow) tick / 2f else -tick / 2f), glyph,
                        above = !xBelow, align = LabelAlign.CENTRE, limit = frame)
                }
            }
            for (i in ys) {
                val at = py(y.at(i))
                if (style.ticks) out += line(InkPoint(originX - tick / 2f, at), InkPoint(originX + tick / 2f, at))
                if (style.numbers) {
                    out += graphLabelStrokes(draft, yText(i), originX + (if (yLeft) -tick / 2f else tick / 2f), at, glyph,
                        above = true, align = if (yLeft) LabelAlign.LEFT else LabelAlign.RIGHT, limit = frame)
                }
            }
            // The conventional O in the free corner beside the crossing, only where the axes meet at 0.
            val atZero = kotlin.math.abs(x.cross - x.zero) < .5f && kotlin.math.abs(y.cross - y.zero) < .5f
            if (style.originLabel && atZero) {
                out += graphLabelStrokes(draft, "O", originX + (if (yLeft) -tick / 2f else tick / 2f), originY + (if (xBelow) tick / 2f else -tick / 2f), glyph,
                    above = !xBelow, align = if (yLeft) LabelAlign.LEFT else LabelAlign.RIGHT, limit = frame)
            }
        }
        if (style.letters) {
            // The x name ends at the right of its axis on the free side of it (below, or above when
            // the axis lies on the bottom edge); the y name sits right of the top of its own (left when
            // the axis is on the right edge).
            if (style.xName.isNotBlank()) out += graphLabelStrokes(draft, style.xName, frame.right,
                originY + (if (xBelow) tick else -tick), glyph, above = !xBelow, align = LabelAlign.LEFT, limit = frame)
            if (style.yName.isNotBlank()) out += graphLabelStrokes(draft, style.yName, originX + (if (x.high) tick / 2f else -tick / 2f), frame.top, glyph,
                above = false, align = if (x.high) LabelAlign.RIGHT else LabelAlign.LEFT, limit = frame)
        }
        style.function?.let { f ->
            // One division is xValueStep of x and yUnit of y, whatever the crossing mode.
            val xs = style.xValueStep / x.cell; val ys = style.yUnit / y.cell
            out += curve(f, frame, { s -> (s - x.zero) * xs }, { v -> py((v / ys).toFloat() + y.zero) }).map(::line)
        }
        return out
    }

    /**
     * [f] sampled across [frame] as polylines clipped to it: a run ends where the curve leaves the
     * frame (at the edge it crosses) or stops being defined, so asymptotes and gaps stay open.
     */
    internal fun curve(f: GraphFunction, frame: GraphFrame, valueAt: (Float) -> Double, pageY: (Double) -> Float): List<List<InkPoint>> {
        val samples = (frame.width / 1.5f).toInt().coerceIn(64, 800)
        val runs = mutableListOf<List<InkPoint>>()
        var run = mutableListOf<InkPoint>()
        var last: InkPoint? = null
        fun end() { if (run.size >= 2) runs += run; run = mutableListOf() }
        fun edge(a: InkPoint, b: InkPoint): InkPoint {
            val target = if (b.y < frame.top || a.y < frame.top) frame.top else frame.bottom
            val t = ((target - a.y) / (b.y - a.y)).coerceIn(0f, 1f)
            return InkPoint(a.x + (b.x - a.x) * t, target)
        }
        for (k in 0..samples) {
            val s = frame.width * k / samples
            val v = f(valueAt(s))
            val p = if (v.isFinite()) InkPoint(frame.left + s, pageY(v)).takeIf { it.y.isFinite() } else null
            val inside = p != null && p.y >= frame.top && p.y <= frame.bottom
            val prev = last
            val prevInside = prev != null && prev.y >= frame.top && prev.y <= frame.bottom
            when {
                p == null -> end()
                inside && prev != null && !prevInside -> { end(); run += edge(p, prev); run += p }
                inside -> run += p
                prevInside -> { run += edge(prev!!, p); end() }
            }
            last = p
        }
        end()
        return runs
    }

    /**
     * [text] as ink with its cap height [size] in page units, set beside its anchor by [align].
     * [above] sets the cap over the anchor (a label standing on its tick) rather than under it. Labels that
     * would fall outside [limit] or would be too small to read are simply not drawn — a cramped
     * graph keeps its axes rather than smudging unreadable numbers over them.
     */
    private fun graphLabelStrokes(
        draft: Stroke, text: String, atX: Float, atY: Float, size: Float,
        above: Boolean, align: LabelAlign, limit: GraphFrame
    ): List<Stroke> {
        if (!GraphGlyphs.supports(text) || size < MIN_GLYPH) return emptyList()
        val textWidth = GraphGlyphs.width(text) * size
        val left = when (align) {
            LabelAlign.CENTRE -> atX - textWidth / 2f
            LabelAlign.LEFT -> atX - textWidth - size * LABEL_GAP
            LabelAlign.RIGHT -> atX + size * LABEL_GAP
        }
        // Cap height runs up from the baseline; a tick's label sits over it, an axis's under it.
        val top = if (above) atY - size else atY + size * LABEL_GAP
        // Fit the ink actually drawn: descenders (p, y, g) and brackets reach past the cap box.
        val lines = GraphGlyphs.polylines(text)
        val ys = lines.flatten().map { it.y }
        val inkTop = top + min(0f, ys.minOrNull() ?: 0f) * size
        val inkBottom = top + kotlin.math.max(1f, ys.maxOrNull() ?: 1f) * size
        if (left < limit.left || left + textWidth > limit.right || inkTop < limit.top || inkBottom > limit.bottom) return emptyList()
        return lines.map { points ->
            draft.copy(tool = Tool.LINE, points = points.map { p -> InkPoint(left + p.x * size, top + p.y * size) })
        }
    }

    /**
     * The unit a graph's numbers count in, for the live measurement readout: "1 div = 5". Null
     * while the graph is bare, so the readout stays as it was.
     */
    fun stepLabel(style: GraphStyle): String? =
        if ((style.divisions > 0 || style.usesRange) && style.numbers) {
            val x = if (style.piDen > 0) graphPiLabel(1, style.piDen) else graphNumber(style.step)
            if (style.piDen > 0 || style.yUnit != style.step) "1 div = $x, ${graphNumber(style.yUnit)}" else "1 div = $x"
        } else null
}
