@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.folio.notes.editor.follow

import com.folio.notes.ui.FolioIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.folio.notes.input.guardUiTouches
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.IconButton

/** A dock around the real page editor. Controls do not overlay the writing surface. */
@Composable
internal fun ZoomWritingPane(
    height: Dp, status: WritingFollowStatus, hand: WritingHand,
    onResize: (Float) -> Unit, onAhead: () -> Unit, onNext: () -> Unit,
    onBack: () -> Unit, onPause: () -> Unit, onOptions: () -> Unit, onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    Surface(Modifier.fillMaxWidth().height(height), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            Box(Modifier.fillMaxWidth().height(16.dp).guardUiTouches()
                .semantics { contentDescription = "Drag to resize zoom pane" }
                .pointerInput(density) {
                    detectVerticalDragGestures { change, amount ->
                        change.consume()
                        onResize(with(density) { -amount.toDp().value })
                    }
                }, contentAlignment = Alignment.Center) {
                Box(Modifier.width(40.dp).height(3.dp).background(MaterialTheme.colorScheme.outlineVariant))
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).guardUiTouches(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (hand == WritingHand.RIGHT) Arrangement.Start else Arrangement.End) {
                Text("Zoom pane", Modifier.padding(horizontal = FolioSpacing.dp12), style = MaterialTheme.typography.titleSmall)
                PaneButton(FolioIcons.Undo, "Back view", status.canGoBack, onBack)
                PaneButton(FolioIcons.Forward, "Reveal ahead on this line", true, onAhead)
                PaneButton(FolioIcons.Return, "Next line", true, onNext)
                PaneButton(if (status.paused) FolioIcons.Play else FolioIcons.Pause,
                    if (status.paused) "Resume writing follow" else "Pause writing follow", true, onPause)
                PaneButton(FolioIcons.Tune, "Writing follow options", true, onOptions)
                PaneButton(FolioIcons.Close, "Close zoom pane", true, onClose)
            }
            Text(status.message, Modifier.padding(horizontal = FolioSpacing.dp16, vertical = FolioSpacing.dp2),
                style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.fillMaxWidth().weight(1f)) { content() }
        }
    }
}

@Composable private fun PaneButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String,
                                  enabled: Boolean, onClick: () -> Unit) {
    TooltipBox(positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } }, state = rememberTooltipState()) {
        IconButton(onClick, enabled = enabled, modifier = Modifier.size(48.dp)) { Icon(icon, label) }
    }
}
