package com.folio.notes.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.folio.notes.ui.FolioLogo
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.semanticsLabel

/** Only composed while the catalogue loads. A cached library can go straight to the shelf. */
@Composable internal fun FolioSplash() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(480)) }
    Column(
        Modifier.fillMaxSize().semanticsLabel("Loading notebooks"),
        verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp16, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FolioLogo(
            Modifier.size(96.dp),
            fan = { (progress.value * 2).coerceAtMost(1f) },
            write = { (progress.value * 2 - 1).coerceAtLeast(0f) },
        )
        Text("Folio", style = MaterialTheme.typography.headlineMedium,
            fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
    }
}
