package com.folio.notes.editor.toolbar

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.folio.notes.ui.FolioSpacing

/** Shared toolbar overlay container. Every layout gets the same tool owner and text-draft controls. */
@Composable internal fun BoxScope.EditorToolbarHost(music: Boolean,
    onHeight: (Int) -> Unit, tools: @Composable () -> Unit, text: @Composable () -> Unit) {
    Column(Modifier.align(Alignment.TopCenter).zIndex(11f).fillMaxWidth()
        .then(if (!music) Modifier
            else Modifier.padding(top = FolioSpacing.dp4, start = FolioSpacing.dp4, end = FolioSpacing.dp4))
        .onSizeChanged { onHeight(it.height) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
        tools()
        text()
    }
}
