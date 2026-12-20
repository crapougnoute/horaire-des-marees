package com.tidalwatch.ui.phone

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tidalwatch.R
import com.tidalwatch.ui.theme.Brand
import com.tidalwatch.ui.theme.LocalReduceMotion
import com.tidalwatch.ui.theme.LocalTidalColors

// ---------------------------------------------------------------------------------------------
// Système graphique du téléphone : espacements, rayons, typographie et composants de base.
// Couleurs : palette de la charte (ui/theme/Theme.kt), inchangée.
// ---------------------------------------------------------------------------------------------

/** Espacements (grille de 4 dp) et rayons d'arrondi. */
object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 20.dp
    val xxl = 28.dp
    /** Écart vertical entre deux cartes. */
    val cardGap = 14.dp
    /** Marge intérieure d'une carte. */
    val cardPadding = 20.dp
    /** Zone tactile minimale (recommandation Android / iOS). */
    val touch = 48.dp
}

object Radius {
    val card = 26.dp
    val control = 14.dp
    val pill = 50.dp
}

/** Hiérarchie typographique : chiffres tabulaires pour les heures et hauteurs. */
object PhoneType {
    val largeTitle = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
    val title = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    val headline = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    val body = TextStyle(fontSize = 15.sp, fontFeatureSettings = "tnum")
    val bodyStrong = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
    val callout = TextStyle(fontSize = 14.sp)
    val caption = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
    val overline = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
    val tab = TextStyle(fontSize = 11.sp, letterSpacing = 0.2.sp)
}

/** Carte standard : surface de la charte, ombre teintée, liseré lumineux en haut. */
@Composable
internal fun PhoneCard(modifier: Modifier = Modifier, padding: androidx.compose.ui.unit.Dp = Space.cardPadding, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalTidalColors.current
    val shape = RoundedCornerShape(Radius.card)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = c.surface.copy(alpha = if (c.isDark) 0.86f else 1f)),
        modifier = modifier.fillMaxWidth()
            .shadow(
                elevation = if (c.isDark) 12.dp else 6.dp, shape = shape,
                ambientColor = if (c.isDark) c.accent.copy(alpha = 0.30f) else Brand.Night.copy(alpha = 0.18f),
                spotColor = if (c.isDark) Color.Black else Brand.Night.copy(alpha = 0.22f),
            )
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (c.isDark) 0.10f else 0.7f), Color.Transparent)), shape)
            .animateContentSize(),
    ) { Column(Modifier.padding(padding), content = content) }
}

/** Titre de section : capitales espacées, pastille d'icône facultative. */
@Composable
internal fun SectionTitle(text: String, icon: Int? = null) {
    val c = LocalTidalColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Box(Modifier.size(26.dp).background(c.accent.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), null, Modifier.size(15.dp), tint = c.accent)
            }
            Spacer(Modifier.width(Space.s))
        }
        Text(text.uppercase(), color = c.accent, style = PhoneType.overline)
    }
    Spacer(Modifier.height(Space.m))
}

/** Ligne libellé / valeur alignée à droite. */
@Composable
internal fun InfoLine(label: String, value: String, highlight: Boolean = false, dot: Color? = null) {
    val c = LocalTidalColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        // Pastille de la couleur du graphique : relie la ligne à sa bande sur la frise.
        if (dot != null) {
            Box(Modifier.size(10.dp).background(dot, androidx.compose.foundation.shape.CircleShape))
            Spacer(Modifier.width(Space.s))
        }
        Text(label, color = c.textMuted, style = PhoneType.body, maxLines = 2, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(Space.m))
        Text(
            value, color = if (highlight) c.accentBright else c.text, style = PhoneType.bodyStrong,
            textAlign = TextAlign.End, maxLines = 1, softWrap = false,
        )
    }
}

/** Petite case « libellé / valeur » (coefficient, lune, marée suivante…). */
@Composable
internal fun RowScope.StatTile(label: String, value: String, valueColor: Color = LocalTidalColors.current.text, leading: (@Composable () -> Unit)? = null) {
    val c = LocalTidalColors.current
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(Radius.control)).background(c.surfaceHigh.copy(alpha = if (c.isDark) 0.55f else 1f))
            .padding(horizontal = Space.m, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FitText(label.uppercase(), c.textMuted, PhoneType.overline.copy(fontSize = 10.sp, letterSpacing = 0.8.sp))
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            leading?.invoke()
            FitText(value, valueColor, PhoneType.headline.copy(fontFeatureSettings = "tnum"))
        }
    }
}

/** Léger enfoncement (ressort) pendant l'appui sur un élément touchable. Coupé en mode économie d'énergie. */
@Composable
internal fun Modifier.pressScale(pressedScale: Float = 0.97f): Modifier {
    if (LocalReduceMotion.current) return this
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "press",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            pressed = true
            waitForUpOrCancellation()
            pressed = false
        }
    }
}

/** Ligne de réglage cliquable (icône, titre, sous-titre, chevron), hauteur tactile confortable. */
@Composable
internal fun NavRow(icon: Int, title: String, subtitle: String? = null, onClick: () -> Unit) {
    val c = LocalTidalColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).pressScale().clip(RoundedCornerShape(Radius.control)).clickable(onClick = onClick)
            .padding(vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(c.accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(20.dp), tint = c.accent)
        }
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, style = PhoneType.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = c.textMuted, style = PhoneType.callout, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(20.dp), tint = c.textMuted)
    }
}

/**
 * Barre d'onglets fixe en bas de l'écran, façon iOS : icône + libellé, pastille animée derrière
 * l'icône de l'onglet actif. Respecte la barre de navigation système (gestes ou boutons).
 */
@Composable
internal fun BottomTabBar(selected: PhonePage, onSelect: (PhonePage) -> Unit) {
    val c = LocalTidalColors.current
    val hairline = c.textMuted.copy(alpha = 0.22f)
    Box(
        Modifier.fillMaxWidth()
            .background(if (c.isDark) Brand.Night.copy(alpha = 0.97f) else Color.White.copy(alpha = 0.97f))
            .drawBehind { drawLine(hairline, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            Modifier.widthIn(max = 600.dp).fillMaxWidth().height(64.dp).padding(horizontal = Space.xs).selectableGroup(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            PhonePage.entries.forEach { p -> TabItem(p, p == selected) { onSelect(p) } }
        }
    }
}

@Composable
private fun RowScope.TabItem(page: PhonePage, selected: Boolean, onClick: () -> Unit) {
    val c = LocalTidalColors.current
    val reduce = LocalReduceMotion.current
    val progress by animateFloatAsState(
        if (selected) 1f else 0f,
        if (reduce) snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "tab",
    )
    val tint by animateColorAsState(if (selected) c.accent else c.textMuted, label = "tabTint")
    Column(
        Modifier.weight(1f).fillMaxHeight()
            .selectable(
                selected = selected, onClick = onClick, role = Role.Tab,
                interactionSource = remember { MutableInteractionSource() }, indication = ripple(bounded = false, radius = 36.dp),
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(width = 58.dp, height = 30.dp), contentAlignment = Alignment.Center) {
            // Pastille de l'onglet actif : s'étire depuis le centre.
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer { scaleX = 0.5f + 0.5f * progress; alpha = progress }
                    .background(c.accent.copy(alpha = if (c.isDark) 0.20f else 0.14f), CircleShape),
            )
            Icon(
                painterResource(page.icon), null,
                Modifier.size(22.dp).graphicsLayer { val s = 1f + 0.06f * progress; scaleX = s; scaleY = s },
                tint = tint,
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            stringResource(page.tab), color = tint, maxLines = 1,
            style = PhoneType.tab.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
        )
    }
}

/** Texte sur une seule ligne qui rétrécit (jusqu'à 60 %) plutôt que d'être coupé ou de déborder. */
@Composable
internal fun FitText(text: String, color: Color, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier) {
    var scale by remember(text, style) { mutableStateOf(1f) }
    Text(
        text, color = color, style = style.copy(fontSize = style.fontSize * scale), maxLines = 1, softWrap = false,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = modifier,
        onTextLayout = { if ((it.hasVisualOverflow || it.isLineEllipsized(0)) && scale > 0.6f) scale *= 0.9f },
    )
}
