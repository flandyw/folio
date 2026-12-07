package com.folio.notes.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconToggleButtonShapes
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.ui.unit.dp

/**
 * The one corner radius for the app.
 *
 * Every rounded surface (cards, rows, sheets, dialogs, inputs, chips, icon tiles, the editor
 * chrome) uses [shape]; there are no tiers. A surface shorter than twice the radius rounds
 * fully, which is how bars and small chips get their ends. `CircleShape` is only for things
 * that are circles: dots, swatches, avatars and handles.
 *
 * Use [radius] only when a shape needs per-corner radii or a canvas draws the corner itself.
 */
object FolioShapes {
    val radius = 16.dp
    val shape = RoundedCornerShape(radius)
}

/** Expressive toggle shape sets held to the one radius: pressed and checked states keep the same corner. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal object FolioButtonShapes {
    val iconToggle = IconToggleButtonShapes(FolioShapes.shape, FolioShapes.shape, FolioShapes.shape)
    val toggle = ToggleButtonShapes(FolioShapes.shape, FolioShapes.shape, FolioShapes.shape)
}
