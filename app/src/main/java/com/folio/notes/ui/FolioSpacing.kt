package com.folio.notes.ui

import androidx.compose.ui.unit.dp

/**
 * The one spacing scale for the app: a 4 dp grid.
 *
 * Feeds `padding`, `Arrangement.spacedBy` and `Spacer` gaps, so screens share a rhythm instead
 * of drifting value by value. The steps are named by their value:
 *
 * `2 -> 4 -> 8 -> 12 -> 16 -> 24 -> 32`
 *
 * `2` is the only half step, for hairline gaps inside dense rows. There is no 6, 10, 14 or 20;
 * spacing between two steps means a screen picked a number by feel. Larger clearances (a
 * toolbar's height, room under a floating button) are layout sizes, not spacing, and stay
 * multiples of 4.
 */
object FolioSpacing {
    val dp2 = 2.dp
    val dp4 = 4.dp
    val dp8 = 8.dp
    val dp12 = 12.dp
    val dp16 = 16.dp
    val dp24 = 24.dp
    val dp32 = 32.dp
}
