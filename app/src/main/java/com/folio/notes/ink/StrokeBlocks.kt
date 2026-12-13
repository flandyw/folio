package com.folio.notes.ink

/**
 * Render-thread index for repairing a predicted tip. Each block owns 32 segments,
 * including the segment from the preceding block. Crossings must replay in order.
 * Reuse the storage on the next stroke by starting again at point zero.
 */
internal class StrokeBlocks {
    private var bounds = FloatArray(32)

    fun append(points: FloatArray, from: Int, until: Int) {
        for (i in maxOf(1, from) until until) {
            val offset = (i - 1) / SIZE * 4
            if (offset >= bounds.size) bounds = bounds.copyOf(bounds.size * 2)
            val b = i * 3
            val a = b - 3
            val radius = maxOf(points[a + 2], points[b + 2]) * .5f + 1f
            val left = minOf(points[a], points[b]) - radius
            val top = minOf(points[a + 1], points[b + 1]) - radius
            val right = maxOf(points[a], points[b]) + radius
            val bottom = maxOf(points[a + 1], points[b + 1]) + radius
            val first = (i - 1) % SIZE == 0
            bounds[offset] = if (first) left else minOf(bounds[offset], left)
            bounds[offset + 1] = if (first) top else minOf(bounds[offset + 1], top)
            bounds[offset + 2] = if (first) right else maxOf(bounds[offset + 2], right)
            bounds[offset + 3] = if (first) bottom else maxOf(bounds[offset + 3], bottom)
        }
    }

    inline fun intersecting(count: Int, left: Float, top: Float, right: Float, bottom: Float, draw: (Int, Int) -> Unit) {
        var start = 0
        while (start < count - 1) {
            val offset = start / SIZE * 4
            if (bounds[offset] <= right && bounds[offset + 1] <= bottom &&
                bounds[offset + 2] >= left && bounds[offset + 3] >= top) {
                draw(start, minOf(start + SIZE + 1, count))
            }
            start += SIZE
        }
    }

    companion object { const val SIZE = 32 }
}
