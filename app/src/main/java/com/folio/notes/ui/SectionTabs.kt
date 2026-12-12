@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.folio.notes.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** One horizontally scrollable group. A restored selection follows the pane through resizes. */
@Composable
fun FolioSectionTabs(tabs: List<Pair<String, ImageVector>>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    val target = remember { BringIntoViewRequester() }
    Row(
        modifier.fillMaxWidth().horizontalScroll(scroll)
            .padding(start = FolioDestinationInset, end = FolioDestinationInset, bottom = FolioSpacing.dp12)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp4),
    ) {
        tabs.forEach { (label, icon) ->
            key(label) {
                val active = label == selected
                SectionTab(label, icon, active, if (active) Modifier.bringIntoViewRequester(target) else Modifier) {
                    onSelect(label)
                }
            }
        }
    }
    LaunchedEffect(selected, scroll.viewportSize, scroll.maxValue) {
        if (scroll.viewportSize > 0 && scroll.maxValue > 0 && tabs.any { it.first == selected }) target.bringIntoView()
    }
}

@Composable private fun SectionTab(label: String, icon: ImageVector, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val container by animateColorAsState(if (active) scheme.primary else scheme.surfaceContainer,
        motion.fastEffectsSpec(), label = "Tab background")
    val content by animateColorAsState(if (active) scheme.onPrimary else scheme.onSurfaceVariant,
        motion.fastEffectsSpec(), label = "Tab content")
    Surface(modifier.clip(FolioShapes.shape).selectable(active, role = Role.Tab, onClick = onClick),
        shape = FolioShapes.shape, color = container, contentColor = content) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = FolioSpacing.dp16),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
            Icon(icon, null, Modifier.size(20.dp).folioSelected(active))
            Text(label, style = if (active) MaterialTheme.typography.labelLargeEmphasized else MaterialTheme.typography.labelLarge,
                maxLines = 1)
        }
    }
}
