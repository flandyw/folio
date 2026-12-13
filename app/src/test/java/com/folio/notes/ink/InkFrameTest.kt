package com.folio.notes.ink

import com.folio.notes.model.Stroke
import com.folio.notes.model.Tool
import org.junit.Assert.*
import org.junit.Test

class InkFrameTest {
    @Test fun repeatedFramesReadThePrefixOnce() {
        var reads = 0
        val stroke = Stroke(Tool.PEN, -1, 3f, emptyList())
        val page = object : AbstractList<Stroke>() {
            override val size = 10000
            override fun get(index: Int): Stroke { reads++; return stroke }
        }
        val next = List(page.size + 1) { stroke }
        val prefix = InkPrefix()
        repeat(120) { assertEquals(page.size, prefix.start(page, next)) }
        assertEquals(page.size, reads)
        assertEquals(0, prefix.start(page, listOf(stroke.copy()) + next))
        assertEquals(0, prefix.start(next, page))
        prefix.clear()
        assertEquals(page.size, prefix.start(page, next))
    }

    @Test fun repairIncludesBridgesCrossingsAndPressureAndResetsOnNewStroke() {
        val blocks = StrokeBlocks()
        val points = FloatArray(3 * 130)
        fun point(i: Int, x: Float, width: Float = 2f) {
            points[i * 3] = x
            points[i * 3 + 2] = width
        }
        fun hits(count: Int, x: Float) = buildList {
            blocks.intersecting(count, x, 0f, x + 1, 1f) { start, end -> add(start to end) }
        }
        repeat(130) { point(it, if (it in 33..127) 100f else 0f) }
        point(66, 100f, 32f)
        repeat(130) { blocks.append(points, it, it + 1) }
        assertEquals(listOf(32 to 65, 96 to 129), hits(130, 50f))
        assertTrue(64 to 97 in hits(130, 115f))
        assertTrue(hits(1, 0f).isEmpty())
        repeat(130) { point(it, 200f) }
        blocks.append(points, 0, 130)
        assertTrue(hits(130, 50f).isEmpty())
        assertEquals(128 to 130, hits(130, 200f).last())
    }
}
