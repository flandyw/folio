package com.folio.notes.ink.graph

import com.folio.notes.model.InkPoint
import kotlin.math.max
import kotlin.math.min

/**
 * Where the axes cross inside the dragged box. [xBoth]/[yBoth] say whether each axis runs on both
 * sides of the crossing (negative values) or only the positive way, which is what decides arrows,
 * grid, ticks and where the numbers sit.
 */
enum class GraphOrigin(val xBoth: Boolean, val yBoth: Boolean, val label: String) {
    /** All four quadrants. */
    CENTRE(true, true, "Centre"),
    /** First quadrant only: x and y both start at the bottom-left corner. */
    CORNER(false, false, "Bottom left"),
    /** y ≥ 0 with x either side: parabolas, distributions, bar-style work. */
    BOTTOM(true, false, "Bottom centre"),
    /** x ≥ 0 with y either side: sin/cos, motion and decay graphs. */
    LEFT(false, true, "Left centre")
}

/**
 * How the graph tool dresses the axes it draws: where they cross, how many divisions each half
 * axis has, and whether ticks, unit numbers, the x/y letters and a grid come with them. Every
 * choice still lands as ordinary editable ink, so a labelled axis erases and re-styles like any
 * other pen work.
 *
 * Saved as one compact preference string so the editor and the tool sheet can each hold a copy and
 * stay in step without a shared holder.
 */
data class GraphStyle(
    val origin: GraphOrigin = GraphOrigin.CENTRE,
    /** Divisions per half axis (of the shorter one when [squareCells]). 0 draws bare axes. */
    val divisions: Int = 4,
    /** Units per division along x when numbers are on, so the labels read 1, 2, 3 or 0.5, 1, 1.5. */
    val step: Double = 1.0,
    /** Units per division along y; 0 means "same as x", the usual case. */
    val stepY: Double = 0.0,
    /** When above 0 the x labels count in multiples of π/[piDen] (π, 2π … or π/2, π, 3π/2 …). */
    val piDen: Int = 0,
    val grid: Boolean = false,
    val ticks: Boolean = false,
    val numbers: Boolean = false,
    val letters: Boolean = false,
    val arrows: Boolean = true,
    /** Forces the dragged box square, which is how most exam graphs are drawn. */
    val square: Boolean = false,
    /** Writes the conventional O where the axes cross. */
    val originLabel: Boolean = false,
    /**
     * Keeps every grid cell square whatever shape is dragged: [divisions] fits the shorter half
     * axis and the longer one simply gets more divisions. Off gives [divisions] on both.
     */
    val squareCells: Boolean = true,
    /**
     * Use [xMin]..[xMax] and [yMin]..[yMax] instead of [origin] and [divisions]: the axes cross at 0
     * when it is in range (on the nearer edge otherwise) and every [step] gets a division. In π
     * mode the x range counts in π, so 0..2 runs from 0 to 2π.
     */
    val ranged: Boolean = false,
    val xMin: Double = -5.0,
    val xMax: Double = 5.0,
    val yMin: Double = -5.0,
    val yMax: Double = 5.0,
    /** What the axis-name labels say when [letters] is on; blank leaves that axis unnamed. */
    val xName: String = "x",
    val yName: String = "y",
    /** A `y = f(x)` drawn over every graph while it is set ([GraphFunction]); blank for none. */
    val plot: String = ""
) {
    /** Units per division along y. */
    val yUnit: Double get() = if (stepY > 0.0) stepY else step

    /** One x division in range units: π mode counts the range in π, so a π/n step is 1/n. */
    val xRangeStep: Double get() = if (piDen > 0) 1.0 / piDen else step

    /** What one x division is worth as an actual value of x, for plotting. */
    val xValueStep: Double get() = if (piDen > 0) Math.PI / piDen else step

    /** The range applies only when it is sane; a broken one falls back to [origin]/[divisions]. */
    val usesRange: Boolean get() = ranged && rangeFits(xMin, xMax, xRangeStep) && rangeFits(yMin, yMax, yUnit)

    /** Parsed once per style, since a drag redraws the curve every frame. */
    val function: GraphFunction? by lazy { if (plot.isBlank()) null else GraphFunction.parse(plot) }

    fun encode(): String = listOf(
        origin.name, divisions.toString(), graphNumber(step),
        if (grid) "1" else "0", if (ticks) "1" else "0",
        if (numbers) "1" else "0", if (letters) "1" else "0",
        if (arrows) "1" else "0", if (square) "1" else "0",
        graphNumber(stepY), piDen.toString(),
        if (originLabel) "1" else "0", if (squareCells) "1" else "0",
        if (ranged) "1" else "0", rangeNumber(xMin), rangeNumber(xMax), rangeNumber(yMin), rangeNumber(yMax),
        xName, yName, java.net.URLEncoder.encode(plot, "UTF-8")
    ).joinToString("|")

    companion object {
        val DEFAULT = GraphStyle()
        /** Preference key the editor watches, so a change in the tool sheet applies to the page. */
        const val PREF_KEY = "graph.style"
        /** Divisions offered in the sheet; 0 is the bare-axes escape hatch. */
        val DIVISIONS = listOf(0, 2, 3, 4, 5, 6, 8, 10)
        /** Steps offered in the sheet, in exam order. */
        val STEPS = listOf(0.1, 0.2, 0.25, 0.5, 1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 100.0)
        /** x labels in multiples of π/n offered for trigonometry. */
        val PI_DENOMINATORS = listOf(1, 2, 3, 4, 6)
        /** More divisions than this on one axis is a typo, not a graph. */
        const val MAX_RANGE_DIVISIONS = 200
        const val MAX_NAME = 8

        fun rangeFits(min: Double, max: Double, step: Double): Boolean = rangeError(min, max, step) == null

        /** Why [min]..[max] in divisions of [step] can't be drawn, worded as what to change; null when it can. */
        fun rangeError(min: Double, max: Double, step: Double): String? = when {
            !min.isFinite() || !max.isFinite() -> "Enter a number in both boxes"
            min >= max -> "From must be less than To"
            Math.abs(min) > 1e4 || Math.abs(max) > 1e4 -> "Keep both ends between -10000 and 10000"
            (max - min) / step > MAX_RANGE_DIVISIONS -> "Over $MAX_RANGE_DIVISIONS divisions: narrow the range or pick a larger step"
            else -> null
        }

        /** An axis name keeps only the characters the label font can draw. */
        fun cleanName(raw: String): String = raw.filter { GraphGlyphs.supports(it.toString()) }.take(MAX_NAME)

        /** One-tap setups for the graphs a maths student draws most. */
        val PRESETS: List<Pair<String, GraphStyle>> = listOf(
            "Four quadrants" to GraphStyle(divisions = 5, grid = true, ticks = true, numbers = true, letters = true, originLabel = true),
            "First quadrant" to GraphStyle(origin = GraphOrigin.CORNER, divisions = 6, grid = true, ticks = true, numbers = true, letters = true, originLabel = true),
            "Trig (π)" to GraphStyle(origin = GraphOrigin.LEFT, divisions = 4, step = 0.5, piDen = 2, ticks = true, numbers = true, letters = true, originLabel = true, squareCells = false),
            "y ≥ 0" to GraphStyle(origin = GraphOrigin.BOTTOM, divisions = 5, ticks = true, numbers = true, letters = true, originLabel = true),
            "Bare axes" to GraphStyle()
        )

        /**
         * Reads an encoded style, repairing anything a hand-edited or truncated preference leaves
         * out: unknown names, negative divisions and non-positive steps fall back to the default.
         * Strings written by older builds (nine fields, whole-number steps) read unchanged.
         */
        fun decode(raw: String?): GraphStyle {
            if (raw.isNullOrBlank()) return DEFAULT
            val parts = raw.split('|')
            fun flag(at: Int, fallback: Boolean) = when (parts.getOrNull(at)) { "1" -> true; "0" -> false; else -> fallback }
            return GraphStyle(
                origin = runCatching { GraphOrigin.valueOf(parts.getOrNull(0).orEmpty()) }.getOrDefault(DEFAULT.origin),
                divisions = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..16 } ?: DEFAULT.divisions,
                step = parts.getOrNull(2)?.toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.001..1000.0 } ?: DEFAULT.step,
                grid = flag(3, DEFAULT.grid),
                ticks = flag(4, DEFAULT.ticks),
                numbers = flag(5, DEFAULT.numbers),
                letters = flag(6, DEFAULT.letters),
                arrows = flag(7, DEFAULT.arrows),
                square = flag(8, DEFAULT.square),
                stepY = parts.getOrNull(9)?.toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.001..1000.0 } ?: DEFAULT.stepY,
                piDen = parts.getOrNull(10)?.toIntOrNull()?.takeIf { it in 0..12 } ?: DEFAULT.piDen,
                originLabel = flag(11, DEFAULT.originLabel),
                squareCells = flag(12, DEFAULT.squareCells),
                ranged = flag(13, DEFAULT.ranged),
                xMin = parts.getOrNull(14)?.toDoubleOrNull() ?: DEFAULT.xMin,
                xMax = parts.getOrNull(15)?.toDoubleOrNull() ?: DEFAULT.xMax,
                yMin = parts.getOrNull(16)?.toDoubleOrNull() ?: DEFAULT.yMin,
                yMax = parts.getOrNull(17)?.toDoubleOrNull() ?: DEFAULT.yMax,
                xName = parts.getOrNull(18)?.let(::cleanName) ?: DEFAULT.xName,
                yName = parts.getOrNull(19)?.let(::cleanName) ?: DEFAULT.yName,
                plot = parts.getOrNull(20)?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() }
                    ?.take(GraphFunction.MAX_LENGTH) ?: DEFAULT.plot
            )
        }

        fun load(prefs: android.content.SharedPreferences): GraphStyle = decode(prefs.getString(PREF_KEY, null))

        fun save(prefs: android.content.SharedPreferences, style: GraphStyle) {
            prefs.edit().putString(PREF_KEY, style.encode()).apply()
        }
    }
}

/**
 * A small single-stroke font for the labels the graph tool draws: digits, signs, π, θ, brackets
 * and both alphabets, so axes can be named t, v, P(x) or Time. Everything is polylines in a unit
 * cell (left edge 0, top 0, cap height 1, lower-case x-height from 0.4, descenders to 1.3), so the
 * page only ever has to scale it. Keeping it as ink rather than a font means the labels select,
 * erase, recolour and export exactly like the axes they label.
 */
object GraphGlyphs {
    /** Narrow lettering keeps numbers subordinate to the graph. */
    const val WIDTH = .65f
    const val ADVANCE = .8f

    private fun advance(char: Char) = if (char == '.' || char == ',') .32f else ADVANCE

    /** Points along an ellipse from [from] to [to] degrees (0 = right, 90 = down), as flat x, y pairs. */
    private fun arc(cx: Float, cy: Float, rx: Float, ry: Float, from: Float, to: Float, n: Int = 10): List<Float> =
        (0..n).flatMap { i ->
            val a = Math.toRadians((from + (to - from) * i / n).toDouble())
            listOf(cx + rx * Math.cos(a).toFloat(), cy + ry * Math.sin(a).toFloat())
        }
    private fun ring(cx: Float, cy: Float, rx: Float, ry: Float) = arc(cx, cy, rx, ry, -90f, 270f, 16)
    private fun l(vararg p: Float) = p.toList()

    private val bowl = ring(.5f, .7f, .4f, .3f)
    private val arch = arc(.5f, .66f, .38f, .26f, 180f, 360f) + l(.88f, 1f)
    private val capO = ring(.5f, .5f, .5f, .5f)
    private val capP = l(.12f, 1f, .12f, 0f, .62f, 0f, .88f, .12f, .88f, .4f, .62f, .52f, .12f, .52f)

    /**
     * Each glyph is a list of polylines, and each polyline a flat run of x, y pairs — compact
     * enough to read as a picture of the character in the source.
     */
    private val glyphs: Map<Char, List<List<Float>>> = mapOf(
        '0' to listOf(capO),
        '1' to listOf(l(.15f, .22f, .5f, 0f, .5f, 1f)),
        '2' to listOf(l(.02f, .24f, .2f, .02f, .72f, 0f, .98f, .26f, .88f, .58f, 0f, 1f, 1f, 1f)),
        '3' to listOf(l(.02f, .04f, .7f, 0f, .42f, .44f, .88f, .5f, 1f, .78f, .74f, 1f, .12f, .98f)),
        '4' to listOf(l(.72f, 1f, .72f, 0f, 0f, .68f, 1f, .68f)),
        '5' to listOf(l(.95f, 0f, .12f, 0f, .06f, .44f) + arc(.48f, .69f, .46f, .31f, -130f, 145f, 16)),
        '6' to listOf(l(.85f, .04f, .3f, .1f, .06f, .5f, .12f, .84f, .5f, 1f, .88f, .84f, .92f, .56f, .5f, .44f, .1f, .58f)),
        '7' to listOf(l(0f, 0f, 1f, 0f, .34f, 1f)),
        '8' to listOf(
            l(.45f, 0f, .14f, .16f, .2f, .38f, .45f, .46f, .72f, .38f, .8f, .14f, .45f, 0f),
            l(.45f, .46f, .1f, .62f, .12f, .86f, .45f, 1f, .84f, .86f, .86f, .62f, .45f, .46f)
        ),
        '9' to listOf(l(.12f, 1f, .72f, .9f, .95f, .55f, .85f, .16f, .45f, 0f, .1f, .2f, .1f, .42f, .5f, .56f, .88f, .42f)),
        '+' to listOf(l(.1f, .5f, .9f, .5f), l(.5f, .1f, .5f, .9f)),
        '-' to listOf(l(.05f, .5f, .95f, .5f)),
        '.' to listOf(l(.38f, .88f, .62f, .88f, .62f, 1f, .38f, 1f, .38f, .88f)),
        ',' to listOf(l(.55f, .88f, .42f, 1.15f)),
        '\'' to listOf(l(.55f, 0f, .45f, .28f)),
        '/' to listOf(l(.85f, -.05f, .15f, 1.05f)),
        '(' to listOf(l(.72f, -.05f, .42f, .25f, .34f, .5f, .42f, .75f, .72f, 1.05f)),
        ')' to listOf(l(.28f, -.05f, .58f, .25f, .66f, .5f, .58f, .75f, .28f, 1.05f)),
        ' ' to emptyList(),
        'π' to listOf(l(0f, .14f, 1f, .14f), l(.3f, .14f, .24f, 1f), l(.7f, .14f, .74f, .85f, .92f, 1f)),
        'θ' to listOf(ring(.5f, .5f, .38f, .5f), l(.12f, .5f, .88f, .5f)),

        'a' to listOf(ring(.46f, .7f, .38f, .3f), l(.84f, .4f, .84f, 1f)),
        'b' to listOf(l(.12f, 0f, .12f, 1f), ring(.5f, .7f, .38f, .3f)),
        'c' to listOf(arc(.52f, .7f, .42f, .3f, -40f, -320f)),
        'd' to listOf(ring(.5f, .7f, .38f, .3f), l(.88f, 0f, .88f, 1f)),
        'e' to listOf(l(.1f, .7f, .92f, .7f) + arc(.5f, .7f, .42f, .3f, 0f, -320f)),
        'f' to listOf(arc(.7f, .25f, .25f, .22f, -30f, -180f) + l(.45f, 1f), l(.15f, .42f, .8f, .42f)),
        'g' to listOf(ring(.48f, .7f, .38f, .3f), l(.86f, .4f, .86f, 1.1f) + arc(.5f, 1.1f, .36f, .2f, 0f, 160f)),
        'h' to listOf(l(.12f, 0f, .12f, 1f), arch),
        'i' to listOf(l(.5f, .4f, .5f, 1f), l(.5f, .12f, .5f, .2f)),
        'j' to listOf(l(.62f, .4f, .62f, 1.1f) + arc(.37f, 1.1f, .25f, .2f, 0f, 160f), l(.62f, .12f, .62f, .2f)),
        'k' to listOf(l(.15f, 0f, .15f, 1f), l(.85f, .4f, .15f, .76f), l(.42f, .62f, .9f, 1f)),
        'l' to listOf(l(.45f, 0f, .45f, .88f, .55f, 1f, .7f, 1f)),
        'm' to listOf(l(.08f, .4f, .08f, 1f), arc(.29f, .62f, .21f, .2f, 180f, 360f) + l(.5f, 1f), arc(.71f, .62f, .21f, .2f, 180f, 360f) + l(.92f, 1f)),
        'n' to listOf(l(.12f, .4f, .12f, 1f), arch),
        'o' to listOf(bowl),
        'p' to listOf(l(.12f, .4f, .12f, 1.3f), ring(.5f, .7f, .38f, .3f)),
        'q' to listOf(ring(.48f, .7f, .38f, .3f), l(.86f, .4f, .86f, 1.3f)),
        'r' to listOf(l(.15f, .4f, .15f, 1f), arc(.52f, .68f, .37f, .26f, 180f, 300f)),
        's' to listOf(l(.85f, .47f, .5f, .4f, .15f, .5f, .25f, .66f, .75f, .74f, .85f, .88f, .5f, 1f, .12f, .93f)),
        't' to listOf(l(.45f, .1f, .45f, .88f, .6f, 1f, .85f, .95f), l(.12f, .4f, .85f, .4f)),
        'u' to listOf(l(.12f, .4f) + arc(.5f, .74f, .38f, .26f, 180f, 0f), l(.88f, .4f, .88f, 1f)),
        'v' to listOf(l(.05f, .4f, .5f, 1f, .95f, .4f)),
        'w' to listOf(l(.02f, .4f, .25f, 1f, .5f, .55f, .75f, 1f, .98f, .4f)),
        'x' to listOf(l(.08f, .4f, .92f, 1f), l(.92f, .4f, .08f, 1f)),
        'y' to listOf(l(.05f, .4f, .5f, 1f), l(.95f, .4f, .3f, 1.3f)),
        'z' to listOf(l(.1f, .4f, .9f, .4f, .1f, 1f, .9f, 1f)),

        'A' to listOf(l(.02f, 1f, .5f, 0f, .98f, 1f), l(.22f, .62f, .78f, .62f)),
        'B' to listOf(l(.12f, 1f, .12f, 0f, .62f, 0f, .85f, .1f, .85f, .38f, .62f, .48f, .12f, .48f), l(.62f, .48f, .9f, .6f, .9f, .88f, .65f, 1f, .12f, 1f)),
        'C' to listOf(arc(.55f, .5f, .45f, .5f, -40f, -320f)),
        'D' to listOf(l(.12f, 0f, .5f, 0f, .85f, .2f, .95f, .5f, .85f, .8f, .5f, 1f, .12f, 1f, .12f, 0f)),
        'E' to listOf(l(.9f, 0f, .12f, 0f, .12f, 1f, .9f, 1f), l(.12f, .5f, .75f, .5f)),
        'F' to listOf(l(.9f, 0f, .12f, 0f, .12f, 1f), l(.12f, .5f, .75f, .5f)),
        'G' to listOf(arc(.55f, .5f, .45f, .5f, -40f, -360f) + l(.6f, .5f)),
        'H' to listOf(l(.12f, 0f, .12f, 1f), l(.88f, 0f, .88f, 1f), l(.12f, .5f, .88f, .5f)),
        'I' to listOf(l(.5f, 0f, .5f, 1f), l(.25f, 0f, .75f, 0f), l(.25f, 1f, .75f, 1f)),
        'J' to listOf(l(.85f, 0f) + arc(.5f, .72f, .35f, .28f, 0f, 160f)),
        'K' to listOf(l(.12f, 0f, .12f, 1f), l(.9f, 0f, .12f, .6f), l(.4f, .42f, .92f, 1f)),
        'L' to listOf(l(.12f, 0f, .12f, 1f, .9f, 1f)),
        'M' to listOf(l(.05f, 1f, .12f, 0f, .5f, .65f, .88f, 0f, .95f, 1f)),
        'N' to listOf(l(.12f, 1f, .12f, 0f, .88f, 1f, .88f, 0f)),
        'O' to listOf(capO),
        'P' to listOf(capP),
        'Q' to listOf(capO, l(.6f, .7f, .98f, 1.05f)),
        'R' to listOf(capP, l(.5f, .52f, .9f, 1f)),
        'S' to listOf(l(.88f, .12f, .6f, 0f, .3f, 0f, .1f, .15f, .15f, .38f, .5f, .5f, .85f, .62f, .9f, .85f, .65f, 1f, .3f, 1f, .08f, .88f)),
        'T' to listOf(l(.05f, 0f, .95f, 0f), l(.5f, 0f, .5f, 1f)),
        'U' to listOf(l(.12f, 0f) + arc(.5f, .64f, .38f, .36f, 180f, 0f) + l(.88f, 0f)),
        'V' to listOf(l(.02f, 0f, .5f, 1f, .98f, 0f)),
        'W' to listOf(l(0f, 0f, .22f, 1f, .5f, .35f, .78f, 1f, 1f, 0f)),
        'X' to listOf(l(.05f, 0f, .95f, 1f), l(.95f, 0f, .05f, 1f)),
        'Y' to listOf(l(.05f, 0f, .5f, .5f, .95f, 0f), l(.5f, .5f, .5f, 1f)),
        'Z' to listOf(l(.08f, 0f, .92f, 0f, .08f, 1f, .92f, 1f))
    )

    fun supports(text: String): Boolean = text.all { it in glyphs }

    /** Ink polylines for [text], left edge at (0, 0) and cap height 1. */
    fun polylines(text: String): List<List<InkPoint>> {
        val out = mutableListOf<List<InkPoint>>()
        var dx = 0f
        text.forEach { char ->
            val inset = if (char == '.' || char == ',') .24f else 0f
            glyphs[char]?.forEach { flat -> out.add(flat.chunked(2).map { p -> InkPoint(p[0] * WIDTH - inset + dx, p[1]) }) }
            dx += advance(char)
        }
        return out
    }

    /** How wide [text] is in glyph units, so a label can be centred on its tick. */
    fun width(text: String): Float = if (text.isEmpty()) 0f else text.sumOf { advance(it).toDouble() }.toFloat() - (ADVANCE - WIDTH)
}

/**
 * The frame a graph tool drag defines: a rectangle in page coordinates. A square graph grows to
 * the shorter side, since almost every exam graph is drawn 1:1.
 */
data class GraphFrame(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top

    /** Half-axis distance to the far edge along x. */
    fun halfX(style: GraphStyle): Float = if (style.origin.xBoth) width / 2f else width

    fun halfY(style: GraphStyle): Float = if (style.origin.yBoth) height / 2f else height

    companion object {
        /**
         * The frame a drag from [a] to [b] covers, or null when the drag is too small to hold
         * axes. Non-finite coordinates and a zero-width or zero-height box are refused, so a
         * stray tap can never scatter marks across the page.
         */
        fun of(a: InkPoint, b: InkPoint, style: GraphStyle): GraphFrame? {
            if (!listOf(a.x, a.y, b.x, b.y).all { it.isFinite() }) return null
            var left = min(a.x, b.x); var right = max(a.x, b.x)
            var top = min(a.y, b.y); var bottom = max(a.y, b.y)
            if (right - left <= 0f || bottom - top <= 0f) return null
            // A ranged graph with square cells takes the range's own shape; otherwise Square diagram
            // squares it. Either way it shrinks into the drag direction, so the corner the user
            // started from stays where they put it.
            val aspect = when {
                style.usesRange && style.squareCells ->
                    (((style.xMax - style.xMin) / style.xRangeStep) / ((style.yMax - style.yMin) / style.yUnit)).toFloat()
                style.square -> 1f
                else -> null
            }
            if (aspect != null) {
                val w = min(right - left, (bottom - top) * aspect)
                val h = w / aspect
                if (a.x <= b.x) right = left + w else left = right - w
                if (a.y <= b.y) bottom = top + h else top = bottom - h
                // A very narrow range can fit a side too thin for a Float at this page position.
                if (!(right - left > 0f && bottom - top > 0f)) return null
            }
            return GraphFrame(left, top, right, bottom)
        }
    }
}

/** A tick label such as "-15" or "0.5": at most three decimals, trailing zeros dropped. */
internal fun graphNumber(value: Double): String {
    val rounded = Math.round(value * 1000.0) / 1000.0
    if (rounded == 0.0) return "0"
    val text = if (rounded == Math.rint(rounded)) rounded.toLong().toString()
    else java.math.BigDecimal(rounded).setScale(3, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    return text
}

/** A range limit as typed and stored: every digit kept (0.0001 stays 0.0001), no exponent. */
internal fun rangeNumber(value: Double): String =
    if (value.isFinite()) java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    else value.toString()

/** The x label for the [index]th division of a π/[den] axis, e.g. "3π/2", "-π", "2π". */
internal fun graphPiLabel(index: Int, den: Int): String {
    if (index == 0 || den <= 0) return "0"
    var num = kotlin.math.abs(index); var bottom = den
    var a = num; var b = bottom
    while (b != 0) { val t = a % b; a = b; b = t }
    num /= a; bottom /= a
    val top = if (num == 1) "π" else "${num}π"
    return (if (index < 0) "-" else "") + if (bottom == 1) top else "$top/$bottom"
}
