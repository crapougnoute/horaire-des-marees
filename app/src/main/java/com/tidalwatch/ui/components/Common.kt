package com.tidalwatch.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Text
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalType

/** Carte arrondie aux couleurs de la charte (liste d'événements, infos). */
@Composable
fun TidalCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val c = LocalTidalColors.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(c.surface)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) { content() }
}

/** Ligne « libellé — valeur » dans une carte. */
@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
    val c = LocalTidalColors.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Le libellé garde sa largeur ; une valeur longue (nom de station) passe sur 2 lignes.
        Text(label, style = TidalType.caption, color = c.textMuted, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        Text(
            value, style = TidalType.value, color = if (highlight) c.accentBright else c.text, textAlign = TextAlign.End,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
    }
}

/** Titre de section en capitales espacées. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val c = LocalTidalColors.current
    Text(
        text.uppercase(),
        style = TidalType.label,
        color = c.accent,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
    )
}

/** Texte explicatif (sources, limites) lisible sur petit écran. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, alert: Boolean = false) {
    val c = LocalTidalColors.current
    Text(
        text,
        style = TidalType.caption,
        color = if (alert) c.alert else c.textMuted,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp),
    )
}
