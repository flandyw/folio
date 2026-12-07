package com.folio.notes.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** A task still running in the background: shown, never blocking, until it finishes. */
data class InAppNotice(val key: String, val text: String, val onClick: (() -> Unit)? = null)

/** Stacked progress cards above the snackbar; only the cards themselves take touches. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InAppNotices(notices: List<InAppNotice>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp16), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
        notices.forEach { notice ->
            key(notice.key) {
                    Surface(Modifier.widthIn(max = 560.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
                        .then(notice.onClick?.let { Modifier.clickable(onClick = it) } ?: Modifier),
                        shape = FolioShapes.shape, color = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface, shadowElevation = 6.dp) {
                        Row(Modifier.padding(horizontal = FolioSpacing.dp16, vertical = FolioSpacing.dp12),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp12)) {
                            LoadingIndicator(Modifier.size(28.dp), color = MaterialTheme.colorScheme.inversePrimary)
                            Text(notice.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
            }
        }
    }
}
