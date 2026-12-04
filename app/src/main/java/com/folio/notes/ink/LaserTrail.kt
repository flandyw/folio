package com.folio.notes.ink

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import com.folio.notes.model.InkPoint
import kotlin.math.min
import kotlin.math.roundToInt

enum class LaserDuration(val label: String, val tailMs: Long, val lingerMs: Long, val fadeMs: Long) {
    SHORT("Short", 700, 225, 225),
    STANDARD("Standard", 1400, 450, 450),
    LONG("Long", 2800, 900, 900);

    internal fun alpha(sampleTime: Long, liftedAt: Long, now: Long): Float {
        val tailFade = now - sampleTime - tailMs
        val liftFade = if (liftedAt < 0) 0L else now - liftedAt - lingerMs
        return (1f - maxOf(tailFade, liftFade).toFloat() / fadeMs).coerceIn(0f, 1f)
    }
}

/**
 * The laser tool's presenter trail, in page units. Each stroke keeps its samples' times; the
 * tail of a long stroke fades while it is drawn and a whole stroke fades shortly after the pen
 * lifts, so circling and underlining stay readable without the screen filling up. Nothing reaches
 * the page, the journal or undo.
 */
internal class LaserTrail {
    private class Sample(val x: Float, val y: Float, val time: Long)
    private class Trail(val samples: ArrayList<Sample> = ArrayList(), var liftedAt: Long = -1L)
    private val strokes = ArrayList<Trail>()
    /** A stroke fed by the document input coordinator rather than this view's own pen. */
    private var documentStroke: Trail? = null
    /** True while the pen draws the newest stroke. */
    var down = false
        private set
    /** Where a hovering pen points while the laser is in hand, or null. */
    var hover: InkPoint? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()

    val isEmpty: Boolean get() = strokes.isEmpty() && hover == null

    fun clear() { strokes.clear(); documentStroke = null; down = false; hover = null }

    /** Starts a stroke at [start]. Older strokes stay to fade on their own; only the very oldest go when there are many. */
    fun begin(start: InkPoint) {
        down = true
        hover = null
        newStroke()
        add(start)
    }

    fun add(p: InkPoint) {
        strokes.lastOrNull()?.samples?.add(Sample(p.x, p.y, SystemClock.uptimeMillis()))
    }

    fun lift() {
        down = false
        strokes.lastOrNull()?.let { if (it.liftedAt < 0) it.liftedAt = SystemClock.uptimeMillis() }
    }

    fun addDocument(points: List<InkPoint>) {
        val stroke = documentStroke ?: newStroke().also { documentStroke = it }
        val now = SystemClock.uptimeMillis()
        points.forEach { stroke.samples += Sample(it.x, it.y, now) }
    }

    fun finishDocument() {
        documentStroke?.liftedAt = SystemClock.uptimeMillis()
        documentStroke = null
    }

    private fun newStroke(): Trail {
        while (strokes.size >= MAX_STROKES) strokes.removeAt(0)
        return Trail().also { strokes += it }
    }

    /**
     * A glowing trail: a wide soft halo, the coloured line and a bright core. Runs of samples with
     * the same (quantized) opacity share one path, so overlapping round joins never darken it.
     * [width] is the selected trail width in page units; [showHead] draws the pointer dot.
     * Returns true while something is still fading, so the caller keeps animating.
     */
    fun draw(canvas: Canvas, color: Int, width: Float, duration: LaserDuration, showHead: Boolean): Boolean {
        val now = SystemClock.uptimeMillis()
        val horizon = duration.tailMs + duration.fadeMs
        strokes.removeAll { stroke ->
            // Samples that have fully faded go, so a long stroke never costs more than its visible tail.
            var drop = 0
            while (drop < stroke.samples.size - 1 && now - stroke.samples[drop].time > horizon) drop++
            if (drop > 0) stroke.samples.subList(0, drop).clear()
            stroke.samples.isEmpty() || (stroke.liftedAt >= 0 && now - stroke.liftedAt >= duration.lingerMs + duration.fadeMs) ||
                (stroke.liftedAt >= 0 && stroke.samples.size == 1 && now - stroke.samples[0].time > horizon)
        }
        val colour = color or 0xFF000000.toInt()
        var fading = false
        fun stroke(alpha: Float) {
            if (alpha <= 0f) return
            paint.color = colour; paint.alpha = (alpha * 0.22f * 255).toInt(); paint.strokeWidth = width * 3.2f
            canvas.drawPath(path, paint)
            paint.alpha = (alpha * 255).toInt(); paint.strokeWidth = width
            canvas.drawPath(path, paint)
            paint.color = Color.WHITE; paint.alpha = (alpha * 0.85f * 255).toInt(); paint.strokeWidth = width * 0.35f
            canvas.drawPath(path, paint)
        }
        for (trail in strokes) {
            val samples = trail.samples
            if (now - samples.last().time < horizon) fading = true
            if (samples.size == 1) {
                val a = duration.alpha(samples[0].time, trail.liftedAt, now)
                dotPaint.color = colour; dotPaint.alpha = (a * 255).toInt()
                canvas.drawCircle(samples[0].x, samples[0].y, width * 0.5f, dotPaint)
                continue
            }
            path.rewind()
            var bucket = -1
            for (i in 1 until samples.size) {
                val from = samples[i - 1]; val to = samples[i]
                val a = min(duration.alpha(from.time, trail.liftedAt, now), duration.alpha(to.time, trail.liftedAt, now))
                val b = (a * ALPHA_STEPS).roundToInt()
                if (b != bucket) {
                    if (bucket > 0) stroke(bucket.toFloat() / ALPHA_STEPS)
                    path.rewind(); path.moveTo(from.x, from.y); bucket = b
                }
                path.lineTo(to.x, to.y)
            }
            if (bucket > 0) stroke(bucket.toFloat() / ALPHA_STEPS)
        }
        // The pointer itself: the live tip while drawing, or where a hovering pen points.
        val head = if (down) strokes.lastOrNull()?.samples?.lastOrNull()?.let { InkPoint(it.x, it.y) } else hover
        if (head != null && showHead) {
            dotPaint.color = colour; dotPaint.alpha = 0x40
            canvas.drawCircle(head.x, head.y, width * 2.4f, dotPaint)
            dotPaint.alpha = 0xFF
            canvas.drawCircle(head.x, head.y, width * 1.1f, dotPaint)
            dotPaint.color = Color.WHITE; dotPaint.alpha = 0xD0
            canvas.drawCircle(head.x, head.y, width * 0.45f, dotPaint)
        }
        return fading
    }

    private companion object {
        const val MAX_STROKES = 24
        const val ALPHA_STEPS = 12
    }
}
