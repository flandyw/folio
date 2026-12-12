package com.folio.notes.ink

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import com.folio.notes.model.Stroke
import java.util.concurrent.Executors
import kotlin.math.ceil
import kotlin.math.floor

/** First stroke needing paint; a changed prefix requires clearing and replaying the layer. */
internal fun appendedInkStart(previous: List<Stroke>, current: List<Stroke>): Int {
    if (previous === current) return current.size
    if (current.size < previous.size) return 0
    for (i in previous.indices) if (previous[i] !== current[i]) return 0
    return previous.size
}

/** Appended strokes drawn as vectors over the raster before they are painted into it. */
internal const val INK_TAIL_MAX = 16

/**
 * Where the vector tail starts when [current] is the rastered [previous] plus at most [limit] strokes;
 * -1 when the raster itself has to be painted. Painting into the bitmap makes the GPU take the whole
 * page-sized texture again, so doing it once per [limit] strokes instead of on every pen-up is what
 * keeps the frame after a stroke lands cheap.
 */
internal fun vectorTailStart(previous: List<Stroke>, current: List<Stroke>, limit: Int = INK_TAIL_MAX): Int {
    return tailStart(appendedInkStart(previous, current), current.size, limit)
}

private fun tailStart(start: Int, size: Int, limit: Int = INK_TAIL_MAX) =
    if (start == 0 || size - start > limit) -1 else start

/** Page lists are immutable snapshots. Check their shared prefix only once per revision. */
internal class InkPrefix {
    private var raster: List<Stroke>? = null
    private var page: List<Stroke>? = null
    private var start = 0

    fun start(previous: List<Stroke>, current: List<Stroke>): Int {
        if (previous !== raster || current !== page) {
            start = appendedInkStart(previous, current)
            raster = previous
            page = current
        }
        return start
    }

    fun clear() {
        raster = null
        page = null
    }
}

/**
 * The strokes that were removed from or added to [previous] to make [current], when every stroke the
 * two share kept its order; null when shared ink was reordered, which can change the picture anywhere.
 * Repainting just where these strokes sit is then the same picture as repainting everything, so an
 * undo, an eraser lift or a lasso pick on a dense page costs its own area instead of the whole screen.
 */
internal fun changedInk(previous: List<Stroke>, current: List<Stroke>): List<Stroke>? {
    var head = 0
    val shared = minOf(previous.size, current.size)
    while (head < shared && previous[head] === current[head]) head++
    var tail = 0
    while (tail < shared - head && previous[previous.size - 1 - tail] === current[current.size - 1 - tail]) tail++
    val before = previous.subList(head, previous.size - tail)
    val after = current.subList(head, current.size - tail)
    fun identities(list: List<Stroke>) = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Stroke, Boolean>(list.size)).apply { addAll(list) }
    val kept = identities(after); val held = identities(before)
    val changed = ArrayList<Stroke>()
    var i = 0; var j = 0
    while (i < before.size || j < after.size) {
        if (i < before.size && before[i] !in kept) changed += before[i++]
        else if (j < after.size && after[j] !in held) changed += after[j++]
        else if (i < before.size && j < after.size && before[i] === after[j]) { i++; j++ }
        else return null
    }
    return changed
}

/**
 * Screen-resolution, transparent ink for the current viewport. Stable writing frames cost one
 * bitmap draw, independent of page density; a commit paints only its appended strokes. Paper,
 * pictures and text stay outside this layer so their ordering and independent edits are preserved.
 * The viewport key also supports negative coordinates on infinite canvases.
 */
internal class CommittedInkCache(
    private val maxPixels: Long = 8_000_000L,
    /** Called on the UI thread when a deferred raster has landed, so the view can draw it. */
    private val onRasterReady: () -> Unit = {}
) {
    /** One raster being built off the UI thread for an exact viewport and scale. */
    private class Job(val strokes: List<Stroke>, val area: Rect, val pixelsPerUnit: Float) {
        @Volatile var cancelled = false
        @Volatile var failed = false
        @Volatile var bitmap: Bitmap? = null
    }

    private var job: Job? = null
    /** Set once a worker raster could not be built (out of memory); drawing then stays inline. */
    private var deferBroken = false
    private val staleDestination = RectF()
    private var bitmap: Bitmap? = null
    private val prefix = InkPrefix()
    private var strokes: List<Stroke> = emptyList()
        set(value) {
            prefix.clear()
            field = value
        }
    private val viewport = Rect()
    private val clip = Rect()
    private val dirty = Rect()
    private val destination = RectF()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var scale = 0f

    fun clear() {
        job?.cancelled = true; job = null
        // Do not recycle: the hardware renderer may still hold the previous frame's bitmap.
        bitmap = null
        strokes = emptyList()
        scale = 0f
    }

    /**
     * Gives the raster up without losing it: a page that scrolls away and comes back (or whose view
     * is recycled for another page) finds it again instead of paying for the whole page a second time.
     */
    fun release() {
        val layer = bitmap
        if (layer != null && strokes.isNotEmpty() && scale > 0f) InkRasterStore.put(strokes, viewport, scale, layer)
        clear()
    }

    /**
     * Starts building the raster for [area] now, so it is ready (or nearly) by the first frame that
     * needs it. A raster already held, in flight, or kept from an earlier visit is left alone.
     */
    fun prewarm(current: List<Stroke>, area: Rect, pixelsPerUnit: Float) {
        if (deferBroken || area.isEmpty || current.size < DEFER_MIN_STROKES || !pixelsPerUnit.isFinite() || pixelsPerUnit <= 0f) return
        val width = ceil(area.width() * pixelsPerUnit.toDouble()).toInt()
        val height = ceil(area.height() * pixelsPerUnit.toDouble()).toInt()
        if (width <= 0 || height <= 0 || width.toLong() * height > maxPixels) return
        // Only a cache with nothing at all: while it holds a raster or a build, the frame that needs
        // a different one asks for it itself, so a pinch cannot queue a bitmap per step.
        if (bitmap != null || job != null) return
        clip.set(area)
        obtainDeferred(current, pixelsPerUnit, area)
    }

    /**
     * Installs the raster for the current viewport if one is ready or kept, and reports true; otherwise
     * makes sure one is being built and reports false. It also reports true when deferring has been
     * given up on, so the caller carries on and rasterizes inline. A viewport or scale the cache is not holding used to be
     * rasterized inside the frame that asked for it, which is what a dense page entering the screen
     * paid for in one go.
     */
    private fun obtainDeferred(current: List<Stroke>, pixelsPerUnit: Float, required: Rect, submit: Boolean = true): Boolean {
        val running = job
        if (running != null) {
            if (running.failed) { job = null; deferBroken = true; return true }
            // A build that already covers the screen is kept: a glide moving a few pixels per frame
            // used to cancel it every frame, so nothing landed until the motion stopped.
            if (running.area.contains(required) && running.pixelsPerUnit == pixelsPerUnit &&
                appendedInkStart(running.strokes, current) == running.strokes.size) {
                val done = running.bitmap ?: return false
                install(done, running.strokes, running.area, pixelsPerUnit)
                job = null
                return true
            }
            running.cancelled = true; job = null
        }
        InkRasterStore.take(current, required, pixelsPerUnit)?.let { kept ->
            install(kept.bitmap, kept.strokes, kept.viewport, pixelsPerUnit)
            return true
        }
        if (!submit) return false
        val width = ceil(clip.width() * pixelsPerUnit.toDouble()).toInt()
        val height = ceil(clip.height() * pixelsPerUnit.toDouble()).toInt()
        val next = Job(current, Rect(clip), pixelsPerUnit)
        job = next
        InkRasterWorker.submit {
            try {
                if (next.cancelled) return@submit
                val layer = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(layer)
                canvas.scale(pixelsPerUnit, pixelsPerUnit)
                canvas.translate(-next.area.left.toFloat(), -next.area.top.toFloat())
                // Straight from the strokes: the view's geometry caches belong to the UI thread.
                for (stroke in next.strokes) {
                    if (next.cancelled) return@submit
                    if (InkRenderer.boundsVisible(InkRenderer.rawBounds(stroke), stroke.width, next.area)) {
                        InkRenderer.drawRendered(canvas, stroke, InkRenderer.shared(stroke))
                    }
                }
                next.bitmap = layer
            } catch (_: Throwable) {
                next.failed = true
            }
            if (!next.cancelled) InkRasterWorker.onMain(onRasterReady)
        }
        return false
    }

    private fun install(layer: Bitmap, drawn: List<Stroke>, area: Rect, pixelsPerUnit: Float) {
        bitmap = layer
        strokes = drawn
        viewport.set(area)
        clip.set(area)
        scale = pixelsPerUnit
    }

    /** Reproject existing pixels during navigation, without rasterizing or allocating. */
    fun drawSnapshot(
        canvas: Canvas, current: List<Stroke>, required: Rect,
        boundsOf: (Stroke) -> FloatArray, renderOf: (Stroke) -> InkRenderer.RenderedStroke
    ): Boolean {
        val layer = bitmap ?: return false
        val tail = tailStart(prefix.start(strokes, current), current.size)
        if (tail < 0 || !viewport.contains(required)) return false
        canvas.drawBitmap(layer, null, destination, paint)
        drawRange(canvas, current, tail, viewport, boundsOf, renderOf)
        return true
    }

    fun draw(
        canvas: Canvas,
        current: List<Stroke>,
        pixelsPerUnit: Float,
        boundsOf: (Stroke) -> FloatArray,
        renderOf: (Stroke) -> InkRenderer.RenderedStroke,
        rasterViewport: Rect? = null,
        /** When true, pen strokes draw as one uniform path (preview); settled frames use full taper. */
        fastPreview: Boolean = false,
        /** Build a dense page's raster off the UI thread instead of inside this frame (finite pages). */
        deferred: Boolean = false,
        /**
         * What is actually on screen, inside [rasterViewport]. A raster held (or being built) at this
         * scale that covers it keeps serving, so the overscan absorbs a pan without a rebuild.
         */
        visible: Rect? = null,
        /** Draws a cheap stand-in while a deferred raster is built, so revealed ink never pops in from blank. */
        placeholder: ((Canvas) -> Unit)? = null,
        /** A pan or pinch is in progress: a raster with no overscan would be stale by the next frame. */
        moving: Boolean = false
    ) {
        if (rasterViewport != null) clip.set(rasterViewport) else canvas.getClipBounds(clip)
        if (clip.isEmpty || current.isEmpty()) {
            clear()
            return
        }
        val required = visible ?: clip
        val held = bitmap
        if (held != null && scale == pixelsPerUnit && viewport.contains(required)) clip.set(viewport)
        var width = ceil(clip.width() * pixelsPerUnit.toDouble()).toInt()
        var height = ceil(clip.height() * pixelsPerUnit.toDouble()).toInt()
        // Bound memory per visible page (32 MB). Oversized surfaces keep full vector quality.
        if (!pixelsPerUnit.isFinite() || pixelsPerUnit <= 0f || width <= 0 || height <= 0 ||
            width.toLong() * height > maxPixels) {
            clear()
            drawRange(canvas, current, 0, clip, boundsOf, renderOf, fastPreview)
            return
        }
        val holdsThisView = held != null && viewport == clip && scale == pixelsPerUnit
        if (!holdsThisView && deferred && !fastPreview && !deferBroken && current.size >= DEFER_MIN_STROKES &&
            // Zoomed to the raster budget there is no overscan, so a build started mid-pan never lands and only
            // churns full-screen bitmaps; keep the stale raster and build once the motion ends.
            !obtainDeferred(current, pixelsPerUnit, required, submit = !(moving && held != null && clip == required))) {
            // Until the new raster lands, what the cache last held is still the closest picture;
            // the stand-in fills only what it does not cover, so translucent ink is not doubled.
            val stale = held != null && scale > 0f
            if (stale) staleDestination.set(viewport.left.toFloat(), viewport.top.toFloat(),
                viewport.left + held!!.width / scale, viewport.top + held.height / scale)
            if (placeholder != null) {
                canvas.save()
                if (stale) canvas.clipOutRect(staleDestination)
                placeholder(canvas)
                canvas.restore()
            }
            if (stale) canvas.drawBitmap(held!!, null, staleDestination, paint)
            return
        }
        // A landed raster may cover more than was asked for (its own overscan).
        width = ceil(clip.width() * pixelsPerUnit.toDouble()).toInt()
        height = ceil(clip.height() * pixelsPerUnit.toDouble()).toInt()
        var layer = bitmap
        val viewportChanged = layer == null || viewport != clip || scale != pixelsPerUnit
        if (layer == null || layer.width != width || layer.height != height) {
            layer = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap = layer
        }
        val start = if (viewportChanged) 0 else prefix.start(strokes, current)
        val tail = tailStart(start, current.size)
        if (tail < 0) {
            // An edit inside the rastered ink repaints only where its strokes sit, when that is known.
            val repair = start == 0 && !viewportChanged && dirtyArea(changedInk(strokes, current), boundsOf)
            val recording = Canvas(layer)
            if (repair) {
                // Whole pixels, so the edge of the repainted area is not blended twice.
                recording.clipRect(floor((dirty.left - clip.left) * pixelsPerUnit).toInt(), floor((dirty.top - clip.top) * pixelsPerUnit).toInt(),
                    ceil((dirty.right - clip.left) * pixelsPerUnit).toInt(), ceil((dirty.bottom - clip.top) * pixelsPerUnit).toInt())
                recording.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                // The pixel edge may reach just past the area, and ink there must be repainted too.
                val edge = ceil(1f / pixelsPerUnit).toInt()
                dirty.inset(-edge, -edge)
            } else if (start == 0) layer.eraseColor(Color.TRANSPARENT)
            recording.scale(pixelsPerUnit, pixelsPerUnit)
            recording.translate(-clip.left.toFloat(), -clip.top.toFloat())
            // An empty area is a change wholly outside the raster: nothing to paint.
            if (!repair || !dirty.isEmpty) drawRange(recording, current, start, if (repair) dirty else clip, boundsOf, renderOf, fastPreview)
            viewport.set(clip)
            scale = pixelsPerUnit
            strokes = current
        }
        destination.set(clip.left.toFloat(), clip.top.toFloat(),
            clip.left + width / pixelsPerUnit, clip.top + height / pixelsPerUnit)
        canvas.drawBitmap(layer, null, destination, paint)
        if (tail >= 0) drawRange(canvas, current, tail, clip, boundsOf, renderOf, fastPreview)
    }

    /**
     * Sets [dirty] to the part of the raster that [changed] strokes touch (empty when none do) and
     * reports true; false when the change is unknown and the whole raster has to be repainted.
     */
    private fun dirtyArea(changed: List<Stroke>?, boundsOf: (Stroke) -> FloatArray): Boolean {
        if (changed == null) return false
        dirty.setEmpty()
        for (stroke in changed) {
            if (stroke.points.isEmpty()) continue
            val bounds = boundsOf(stroke)
            // The same reach [InkRenderer.boundsVisible] allows a stroke's ink beyond its samples.
            val margin = stroke.width * 2f + 8f
            dirty.union(floor(bounds[0] - margin).toInt(), floor(bounds[1] - margin).toInt(),
                ceil(bounds[2] + margin).toInt(), ceil(bounds[3] + margin).toInt())
        }
        if (!dirty.intersect(clip)) dirty.setEmpty()
        return true
    }

    private fun drawRange(
        canvas: Canvas, strokes: List<Stroke>, start: Int, clip: Rect,
        boundsOf: (Stroke) -> FloatArray, renderOf: (Stroke) -> InkRenderer.RenderedStroke,
        fastPreview: Boolean = false
    ) {
        for (i in start until strokes.size) {
            val stroke = strokes[i]
            if (InkRenderer.boundsVisible(boundsOf(stroke), stroke.width, clip)) {
                val rendered = renderOf(stroke)
                if (fastPreview) InkRenderer.drawPreview(canvas, stroke, rendered)
                else InkRenderer.drawRendered(canvas, stroke, rendered)
            }
        }
    }

    private companion object {
        /** Below this a page rasterizes inline in well under a frame; dense pages go to the worker. */
        const val DEFER_MIN_STROKES = 40
    }
}

/**
 * Finished page rasters of views that have gone away, so a page scrolled out of view and back
 * reuses its picture instead of rebuilding it. Process-wide and bounded by bytes; an entry names
 * the exact stroke list, viewport and scale it was drawn for, and is handed to one view at a time
 * because that view then appends to it in place.
 */
internal object InkRasterStore {
    class Kept(val strokes: List<Stroke>, val viewport: Rect, val bitmap: Bitmap)
    private class Entry(val strokes: List<Stroke>, val viewport: Rect, val scale: Float, val bitmap: Bitmap)

    private val entries = ArrayDeque<Entry>()
    /** 64 MB holds about four full-screen pages; a roomier device keeps more, so scrolling back stays one bitmap draw. */
    @Volatile private var maxBytes = 64L * 1024 * 1024

    /** Sized once from the device's RAM: 1/48 of it, between 64 and 320 MB (low-RAM devices keep 64). */
    fun configure(context: android.content.Context) {
        val manager = context.getSystemService(android.app.ActivityManager::class.java) ?: return
        if (manager.isLowRamDevice) return
        val memory = android.app.ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
        maxBytes = (memory.totalMem / 48).coerceIn(64L * 1024 * 1024, 320L * 1024 * 1024)
    }

    @Synchronized fun put(strokes: List<Stroke>, viewport: Rect, scale: Float, bitmap: Bitmap) {
        entries.addLast(Entry(strokes, Rect(viewport), scale, bitmap))
        var bytes = entries.sumOf { it.bitmap.allocationByteCount.toLong() }
        // Dropped, never recycled: a frame in flight may still be reading the bitmap.
        while (bytes > maxBytes && entries.size > 1) bytes -= entries.removeFirst().bitmap.allocationByteCount
    }

    /** The newest raster drawn for these strokes (or an earlier prefix of them) at this scale that covers [visible]. */
    @Synchronized fun take(strokes: List<Stroke>, visible: Rect, scale: Float): Kept? {
        for (i in entries.indices.reversed()) {
            val entry = entries[i]
            if (entry.scale != scale || !entry.viewport.contains(visible)) continue
            if (appendedInkStart(entry.strokes, strokes) != entry.strokes.size) continue
            entries.removeAt(i)
            return Kept(entry.strokes, entry.viewport, entry.bitmap)
        }
        return null
    }

    @Synchronized fun clear() = entries.clear()
}

/** One low-priority thread for page rasters, so a burst of pages queues instead of competing with the UI thread. */
internal object InkRasterWorker {
    private val pool by lazy {
        Executors.newSingleThreadExecutor { task ->
            Thread(task, "ink-raster").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }
        }
    }
    private val main by lazy { Handler(Looper.getMainLooper()) }
    fun submit(task: () -> Unit) { pool.execute(task) }
    fun onMain(task: () -> Unit) { main.post(task) }
}
