@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.folio.notes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal enum class MarkTone { Primary, Secondary, Tertiary }

/** Decorative artwork inside a labelled control. The parent owns the hit area and semantics. */
@Composable internal fun ExpressiveMark(icon: ImageVector, size: Dp = 40.dp, tone: MarkTone = MarkTone.Primary) {
    val colors = MaterialTheme.colorScheme
    val polygon = when (tone) {
        MarkTone.Primary -> MaterialShapes.Cookie9Sided
        MarkTone.Secondary -> MaterialShapes.PuffyDiamond
        MarkTone.Tertiary -> MaterialShapes.Clover4Leaf
    }
    val fill = when (tone) {
        MarkTone.Primary -> colors.primaryContainer
        MarkTone.Secondary -> colors.secondaryContainer
        MarkTone.Tertiary -> colors.tertiaryContainer
    }
    val tint = when (tone) {
        MarkTone.Primary -> colors.onPrimaryContainer
        MarkTone.Secondary -> colors.onSecondaryContainer
        MarkTone.Tertiary -> colors.onTertiaryContainer
    }
    Box(Modifier.size(size).background(fill, polygon.toShape()), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * .5f), tint = tint)
    }
}
