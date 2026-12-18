package com.tidalwatch.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

/** Palette de la charte Horaire des Marées. */
object Brand {
    val Night = Color(0xFF071827)
    val Ocean = Color(0xFF0B2940)
    val Turquoise = Color(0xFF19C7D5)
    val Cyan = Color(0xFF43E4E8)
    val OffWhite = Color(0xFFF4F8FA)
    val BlueGrey = Color(0xFF8FA8B8)
    val SoftOrange = Color(0xFFFFB45C)
}

/** Jetons de couleur utilisés par les composants dessinés sur mesure. */
@Immutable
data class TidalColors(
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val accentBright: Color,
    val alert: Color,
    val curveFill: Color,
    val grid: Color,
    val isDark: Boolean,
)

val DarkTidalColors = TidalColors(
    backgroundTop = Brand.Ocean,
    backgroundBottom = Brand.Night,
    surface = Color(0xFF0F3350),
    surfaceHigh = Color(0xFF15405F),
    text = Brand.OffWhite,
    textMuted = Brand.BlueGrey,
    accent = Brand.Turquoise,
    accentBright = Brand.Cyan,
    alert = Brand.SoftOrange,
    curveFill = Brand.Turquoise.copy(alpha = 0.22f),
    grid = Brand.BlueGrey.copy(alpha = 0.18f),
    isDark = true,
)

val LightTidalColors = TidalColors(
    backgroundTop = Brand.OffWhite,
    backgroundBottom = Color(0xFFDCEBF1),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFE6F2F6),
    text = Brand.Night,
    textMuted = Color(0xFF4E6A7C),
    accent = Color(0xFF0B8E9A),
    accentBright = Color(0xFF0FA9B5),
    alert = Color(0xFFC46A00),
    curveFill = Color(0xFF0B8E9A).copy(alpha = 0.18f),
    grid = Color(0xFF4E6A7C).copy(alpha = 0.18f),
    isDark = false,
)

/** Version « écran ambiant » : noir pur, aucun aplat lumineux (économie OLED). */
val AmbientTidalColors = DarkTidalColors.copy(
    backgroundTop = Color.Black,
    backgroundBottom = Color.Black,
    surface = Color.Black,
    surfaceHigh = Color.Black,
    text = Color(0xFFDDDDDD),
    textMuted = Color(0xFF9A9A9A),
    accent = Color(0xFFBBBBBB),
    accentBright = Color(0xFFDDDDDD),
    alert = Color(0xFFBBBBBB),
    curveFill = Color.Transparent,
    grid = Color(0x33FFFFFF),
)

val LocalTidalColors = staticCompositionLocalOf { DarkTidalColors }
/** true quand la montre est en mode ambiant : pas d'animation, affichage minimal. */
val LocalAmbient = staticCompositionLocalOf { false }
/** true si les animations doivent être coupées (ambiant ou économiseur de batterie). */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Typographie : grands chiffres tabulaires, libellés en capitales espacées. */
object TidalType {
    val hero = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp, fontFeatureSettings = "tnum")
    val big = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Normal, fontFeatureSettings = "tnum")
    val value = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
    val body = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal)
    val label = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
    val caption = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal)
}

@Composable
fun TidalTheme(dark: Boolean, ambient: Boolean, reduceMotion: Boolean, content: @Composable () -> Unit) {
    val colors = when {
        ambient -> AmbientTidalColors
        dark -> DarkTidalColors
        else -> LightTidalColors
    }
    val scheme = ColorScheme(
        primary = colors.accent,
        // Thème clair : texte quasi noir sur l'accent #0B8E9A (contraste ≈ 4,9:1 ; le blanc n'en donnait que 3,9:1).
        onPrimary = if (colors.isDark) Brand.Night else Color(0xFF031018),
        primaryContainer = colors.surfaceHigh,
        onPrimaryContainer = colors.text,
        secondary = colors.accentBright,
        onSecondary = Brand.Night,
        tertiary = colors.alert,
        onTertiary = Brand.Night,
        surfaceContainerLow = colors.surface,
        surfaceContainer = colors.surface,
        surfaceContainerHigh = colors.surfaceHigh,
        onSurface = colors.text,
        onSurfaceVariant = colors.textMuted,
        outline = colors.textMuted,
        background = colors.backgroundBottom,
        onBackground = colors.text,
        error = colors.alert,
    )
    CompositionLocalProvider(
        LocalTidalColors provides colors,
        LocalAmbient provides ambient,
        LocalReduceMotion provides (ambient || reduceMotion),
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
