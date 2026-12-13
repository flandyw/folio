package com.folio.notes.editor.toolbar

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.folio.notes.model.Tool
import com.folio.notes.ui.ExpressiveMark
import com.folio.notes.ui.FolioIcons
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.MarkTone

/** Gestures for tools that have no brush or pressure options. */
@Composable internal fun ToolGuide(tool: Tool) {
    when (tool) {
        Tool.HAND -> {
            Gesture(FolioIcons.Hand, "Move around", "Drag the page to pan. Pinch to zoom across pages.")
            Gesture(FolioIcons.Image, "Adjust a picture", "Tap a picture to move, resize or crop it.")
        }
        Tool.LASSO -> {
            Gesture(FolioIcons.Lasso, "Select", "Loop around ink, text or pictures. Drag inside the loop to move them together.")
            Gesture(FolioIcons.Resize, "Resize or rotate", "Drag the corner handle to resize or the top handle to rotate.")
            Gesture(FolioIcons.Copy, "Edit the selection", "Use the menu beside the loop to copy, restyle, tidy or delete.")
        }
        Tool.TEXT -> {
            Gesture(FolioIcons.Text, "Type", "Tap the page to start or tap existing text to edit it. Format it in the toolbar.")
            Gesture(FolioIcons.Move, "Position the box", "Drag the upper grip to move the box or the lower grip to change its width.")
            Gesture(FolioIcons.Check, "Finish", "Tap outside the box or choose Done. Undo reverses the edit.")
        }
        Tool.STICKY_NOTE -> {
            Gesture(FolioIcons.Sticky, "Place a note", "Tap for a standard note or drag to choose its size. Notes outside the page stay out of exports.")
            Gesture(FolioIcons.Pen, "Write or type", "Ink that starts on a note moves with it. Tap for the menu and tap again to type.")
        }
        Tool.IMAGE -> Gesture(FolioIcons.Image, "Add a picture", "Tap an empty spot to place a picture, or select an existing one to move, resize or crop it.")
        Tool.MARK_AREA -> Gesture(FolioIcons.MarkArea, "Mark an allocation", "Draw a box around a marks label the scan missed.")
        else -> Unit
    }
}

@Composable private fun Gesture(icon: ImageVector, title: String, hint: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = FolioSpacing.dp4),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
        ExpressiveMark(icon, 36.dp, MarkTone.Secondary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp2)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
