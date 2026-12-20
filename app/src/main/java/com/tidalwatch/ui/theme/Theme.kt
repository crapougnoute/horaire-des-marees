package com.tidalwatch.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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

/**
 * Thèmes de couleurs au choix (montre et téléphone). Chaque thème a une version sombre et une version claire ;
 * « Océan » reprend la charte d'origine.
 */
enum class AppTheme(
    val label: String,
    private val night: Color,
    private val deep: Color,
    private val accentDark: Color,
    private val brightDark: Color,
    private val accentLight: Color,
    private val warm: Color = Brand.SoftOrange,
) {
    OCEAN("Océan", Brand.Night, Brand.Ocean, Brand.Turquoise, Brand.Cyan, Color(0xFF0B8E9A)),
    LAGOON("Lagon", Color(0xFF04201C), Color(0xFF0A3A33), Color(0xFF2ED3A0), Color(0xFF7CF5CE), Color(0xFF0E8A66)),
    SUNSET("Coucher de soleil", Color(0xFF1A1030), Color(0xFF3A1D4A), Color(0xFFFF8A5B), Color(0xFFFFC27A), Color(0xFFC4532A), Color(0xFFFF6F91)),
    AURORA("Aurore boréale", Color(0xFF0B0F24), Color(0xFF1B2150), Color(0xFF9B8CFF), Color(0xFF5CF2C0), Color(0xFF5B4BD6)),
    CORAL("Corail", Color(0xFF1C0E14), Color(0xFF3A1A26), Color(0xFFFF6F91), Color(0xFFFFA3B8), Color(0xFFC23A5E), Color(0xFFFFC56B)),
    STORM("Tempête", Color(0xFF111418), Color(0xFF242A31), Color(0xFFB8C7D6), Color(0xFFE3ECF5), Color(0xFF4A5D70)),
    AMOLED("Noir intégral", Color.Black, Color.Black, Brand.Turquoise, Brand.Cyan, Color(0xFF0B8E9A)),
    ;

    fun colors(dark: Boolean): TidalColors = if (this == OCEAN) {
        if (dark) DarkTidalColors else LightTidalColors
    } else if (dark) {
        DarkTidalColors.copy(
            backgroundTop = deep, backgroundBottom = night,
            surface = if (this == AMOLED) Color(0xFF0E0E0E) else lerp(night, accentDark, 0.10f),
            surfaceHigh = if (this == AMOLED) Color(0xFF1C1C1C) else lerp(deep, accentDark, 0.16f),
            accent = accentDark, accentBright = brightDark, alert = warm,
            curveFill = accentDark.copy(alpha = 0.22f),
        )
    } else {
        LightTidalColors.copy(
            backgroundBottom = lerp(Color(0xFFF4F8FA), accentLight, 0.10f),
            surfaceHigh = lerp(Color.White, accentLight, 0.10f),
            accent = accentLight, accentBright = lerp(accentLight, Color.White, 0.15f),
            curveFill = accentLight.copy(alpha = 0.18f),
        )
    }

    /** Pastille d'aperçu dans les réglages. */
    val swatch: Color get() = accentDark

    companion object {
        fun of(name: String?): AppTheme = entries.firstOrNull { it.name == name } ?: OCEAN
    }
}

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
fun TidalTheme(dark: Boolean, ambient: Boolean, reduceMotion: Boolean, theme: AppTheme = AppTheme.OCEAN, content: @Composable () -> Unit) {
    val colors = if (ambient) AmbientTidalColors else theme.colors(dark)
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
