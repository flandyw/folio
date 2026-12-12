package com.folio.notes.editor.toolbar

import com.folio.notes.model.Tool

/** Widths in dp. Keep the active tool reachable before spending space on redo or presets. */
internal data class ToolStripPlan(
    val primary: List<ToolbarSlot>,
    val undo: Boolean,
    val redo: Boolean,
    val presets: Boolean,
)

internal fun ToolbarLayout.planStrip(
    available: Float, button: Float, slot: Float, tool: Tool, history: UndoButtons, presetCount: Int,
): ToolStripPlan {
    val slots = visible
    val pitch = slot + 2f
    // More + options, and a divider with 6dp of breathing space and two 2dp gaps.
    var space = available - button * 2 - 11f
    val minimum = minOf(slots.size, 2) * pitch
    val undo = history != UndoButtons.NONE && space >= minimum + button + 11f
    if (undo) space -= button + 11f
    val redo = undo && history == UndoButtons.BOTH && space >= minOf(slots.size, 4) * pitch + button + 2f
    if (redo) space -= button + 2f
    val count = (space / pitch).toInt().coerceIn(0, slots.size)
    val primary = slots.take(count).toMutableList()
    val active = slots.firstOrNull { tool in it.tools }
    if (count > 0 && active != null && active !in primary) primary[count - 1] = active
    return ToolStripPlan(primary, undo, redo, count == slots.size && space >= count * pitch + presetCount * 106f)
}
