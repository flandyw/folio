package com.folio.notes.editor.page

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/** Pointer travel and consumed scrolling are independent, both in window pixels. */
internal class PageReorder(private val stride: Float, private val last: Int) {
    var source by mutableIntStateOf(-1)
        private set
    private var travel by mutableFloatStateOf(0f)
    private var scroll by mutableFloatStateOf(0f)
    private var startY = 0f
    val target by derivedStateOf {
        if (source < 0) -1 else (source + ((travel + scroll) / stride).roundToInt()).coerceIn(0, last)
    }

    @Composable fun ScrollAtEdges(grid: LazyGridState) {
        val density = LocalDensity.current.density
        LaunchedEffect(source, grid, density) {
            if (source < 0) return@LaunchedEffect
            var previous = withFrameNanos { it }
            while (source >= 0) {
                val now = withFrameNanos { it }
                val height = grid.layoutInfo.viewportSize.height.toFloat()
                val edge = minOf(56f * density, height / 3f)
                val y = startY + travel
                val speed = when {
                    edge <= 0f -> 0f
                    y < edge -> (y - edge) / edge
                    y > height - edge -> (y - height + edge) / edge
                    else -> 0f
                }
                val seconds = (now - previous).coerceAtMost(50_000_000L) / 1e9f
                previous = now
                if (speed != 0f) scroll += grid.scrollBy(speed.coerceIn(-1f, 1f) * 720f * density * seconds)
            }
        }
    }

    @Composable fun modifier(grid: LazyGridState, id: String, index: Int, color: Color, move: (Int, Int) -> Unit): Modifier {
        val active = source == index
        val pinnable = LocalPinnableContainer.current
        DisposableEffect(active, pinnable) {
            val handle = if (active) pinnable?.pin() else null
            onDispose { handle?.release() }
        }
        return Modifier.zIndex(if (active) 1f else 0f).drawBehind {
            if (!active && index == target) {
                val y = if (index > source) size.height else 0f
                drawLine(color, Offset(0f, y), Offset(size.width, y), 4.dp.toPx())
            }
        }.graphicsLayer { translationY = if (active) travel + scroll else 0f }
            .pointerInput(this, id, index) {
                try {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { point ->
                            val item = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }
                            startY = (item?.offset?.y ?: 0) - grid.layoutInfo.viewportStartOffset + point.y
                            travel = 0f
                            scroll = 0f
                            source = index
                        },
                        onDrag = { change, amount -> change.consume(); travel += amount.y },
                        onDragEnd = {
                            val to = target
                            source = -1
                            if (to >= 0 && to != index) move(index, to)
                        },
                        onDragCancel = { source = -1 },
                    )
                } finally {
                    if (source == index) source = -1
                }
            }
    }
}
