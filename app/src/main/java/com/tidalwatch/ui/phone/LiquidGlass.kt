package com.tidalwatch.ui.phone

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalColors

// ---------------------------------------------------------------------------------------------
// Matériau « verre liquide » (prototype UI-Apple-test).
//
// Ce n'est pas un simple flou : le verre ÉCHANTILLONNE le contenu situé dessous (la « scène »)
// et le déforme comme une lentille épaisse. Sur Android 13+ un shader AGSL fait :
//  - la réfraction : sur une bande près du bord, le contenu est tiré vers l'intérieur selon un profil
//    circulaire (bord bombé), le centre reste net et à peine grossi (lensing) ;
//  - la dispersion chromatique : rouge, vert et bleu sont déviés différemment près du bord ;
//  - la vibrance : saturation légèrement renforcée sous le verre, comme le matériau d'Apple ;
//  - le reflet spéculaire : liseré lumineux dont l'intensité dépend de l'orientation du bord
//    face à une lumière venant d'en haut à gauche (contre-reflet en bas à droite) ;
//  - un léger flou en amont (verre « clair », pas dépoli).
// Android 12 : flou de la scène + liseré dessiné. Android 11 : teinte + liseré (aucun échantillonnage).
// ---------------------------------------------------------------------------------------------

/** La scène que le verre réfracte : le fond et le contenu défilant, enregistrés dans un calque. */
@Stable
class Backdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)

    /**
     * Le verre référence le calque de la scène, mais Android met en cache le rendu d'un calque à effet :
     * il faut le redessiner quand la scène change. [scene] lit les états qui la font bouger (défilement,
     * onglet) : lus pendant le dessin du verre, Compose le redessine dans la même image.
     * [touch] couvre le reste (apparition des cartes…).
     */
    var scene: () -> Unit = {}
    private var version by mutableIntStateOf(0)
    fun touch() { version++ }
    internal fun observe() { scene(); version }
}

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

/** À poser sur le conteneur de la scène. Un élément en verre ne doit jamais être DANS la scène qu'il réfracte. */
fun Modifier.backdropSource(b: Backdrop): Modifier = this
    .onGloballyPositioned { b.origin = it.positionInRoot() }
    .drawWithContent {
        b.layer.record { this@drawWithContent.drawContent() }
        drawLayer(b.layer)
    }

/**
 * Surface en verre liquide. [backdrop] null = verre « posé » sur une carte (pas d'échantillonnage) :
 * teinte, liseré et reflet seulement. [press] (0..1) gonfle la lentille et avive les reflets.
 */
fun Modifier.liquidGlass(
    backdrop: Backdrop?,
    radius: Dp,
    tint: Color,
    refraction: Dp = 18.dp,
    depth: Dp = 22.dp,
    blur: Dp = 3.dp,
    zoom: Float = 1.03f,
    dispersion: Float = 0.12f,
    highlight: Float = 1f,
    press: Float = 0f,
): Modifier = this then GlassElement(
    GlassParams(backdrop, radius, tint, refraction, depth, blur, zoom, dispersion, highlight, press),
)

internal data class GlassParams(
    val backdrop: Backdrop?,
    val radius: Dp,
    val tint: Color,
    val refraction: Dp,
    val depth: Dp,
    val blur: Dp,
    val zoom: Float,
    val dispersion: Float,
    val highlight: Float,
    val press: Float,
)

private data class GlassElement(val p: GlassParams) : ModifierNodeElement<GlassNode>() {
    override fun create() = GlassNode(p)
    override fun update(node: GlassNode) {
        node.p = p
        node.effectKey = null
        node.invalidateDraw()
    }
}

private class GlassNode(var p: GlassParams) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    private var layer: GraphicsLayer? = null
    private var position = Offset.Zero
    private val shader: RuntimeShader? =
        if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(GLASS_SHADER) }.getOrNull() else null
    var effectKey: Any? = null
    private var effect: androidx.compose.ui.graphics.RenderEffect? = null

    override fun onAttach() {
        layer = requireGraphicsContext().createGraphicsLayer()
    }

    override fun onDetach() {
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val pos = coordinates.positionInRoot()
        if (pos != position) { position = pos; invalidateDraw() }
    }

    override fun ContentDrawScope.draw() {
        val r = p.radius.toPx().coerceAtMost(size.minDimension / 2)
        val src = p.backdrop
        val l = layer
        val canSample = src != null && l != null && Build.VERSION.SDK_INT >= 31
        val lens = canSample && shader != null
        if (canSample) {
            src!!.observe()
            l!!.renderEffect = effectFor(size, r)
            l.clip = true
            val o = position - src.origin
            l.record { translate(-o.x, -o.y) { drawLayer(src.layer) } }
            if (lens) drawLayer(l) else clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }) { drawLayer(l) }
        }
        if (!lens) drawGlassDecor(r, p, sampled = canSample)
        drawContent()
    }

    private fun DrawScope.effectFor(size: Size, r: Float): androidx.compose.ui.graphics.RenderEffect? {
        val key = Triple(size, r, density)
        if (key == effectKey) return effect
        effectKey = key
        val blurPx = p.blur.toPx()
        val blur = if (blurPx > 0.5f && Build.VERSION.SDK_INT >= 31) RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP) else null
        val e = if (shader != null && Build.VERSION.SDK_INT >= 33) lensEffect(shader, size, r, blur) else blur
        effect = e?.asComposeRenderEffect()
        return effect
    }

    @RequiresApi(33)
    private fun DrawScope.lensEffect(s: RuntimeShader, size: Size, r: Float, blur: RenderEffect?): RenderEffect {
        val k = p.press
        s.setFloatUniform("size", size.width, size.height)
        s.setFloatUniform("radius", r)
        s.setFloatUniform("depth", p.depth.toPx().coerceAtMost(size.minDimension / 2) * (1f + 0.25f * k))
        s.setFloatUniform("amount", p.refraction.toPx() * (1f + 0.6f * k))
        s.setFloatUniform("dispersion", p.dispersion)
        s.setFloatUniform("zoom", p.zoom + 0.06f * k)
        s.setFloatUniform("tint", p.tint.red, p.tint.green, p.tint.blue, p.tint.alpha)
        s.setFloatUniform("highlight", p.highlight * (1f + 0.8f * k))
        s.setFloatUniform("rim", 1.6.dp.toPx())
        s.setFloatUniform("saturation", 1.25f)
        val lens = RenderEffect.createRuntimeShaderEffect(s, "content")
        return if (blur != null) RenderEffect.createChainEffect(lens, blur) else lens
    }
}

/** Repli sans shader : teinte, liseré lumineux en dégradé et voile de brillance en haut. */
private fun DrawScope.drawGlassDecor(r: Float, p: GlassParams, sampled: Boolean) {
    val cr = CornerRadius(r)
    // Sans échantillonnage (Android 11, verre posé sur une carte), la teinte doit porter seule la lisibilité.
    val tint = if (sampled || p.backdrop == null) p.tint else p.tint.copy(alpha = (p.tint.alpha * 2.2f).coerceAtMost(0.9f))
    drawRoundRect(tint, cornerRadius = cr)
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f * p.highlight), Color.Transparent), endY = size.height * 0.6f),
        cornerRadius = cr,
    )
    val w = 1.2.dp.toPx()
    drawRoundRect(
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.55f * p.highlight), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.28f * p.highlight)),
            start = Offset.Zero, end = Offset(size.width, size.height),
        ),
        topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius((r - w / 2).coerceAtLeast(0f)), style = Stroke(w),
    )
}

/** AGSL : lentille en verre sur un rectangle arrondi (voir l'en-tête du fichier). */
private const val GLASS_SHADER = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float depth;
uniform float amount;
uniform float dispersion;
uniform float zoom;
uniform float4 tint;
uniform float highlight;
uniform float rim;
uniform float saturation;

float sdRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r;
}

half4 main(float2 coord) {
    float2 hs = size * 0.5;
    float2 p = coord - hs;
    float d = sdRoundRect(p, hs, radius);
    if (d > 0.5) return half4(0.0);
    float2 ex = float2(1.0, 0.0);
    float2 ey = float2(0.0, 1.0);
    float2 g = float2(sdRoundRect(p + ex, hs, radius) - sdRoundRect(p - ex, hs, radius),
                      sdRoundRect(p + ey, hs, radius) - sdRoundRect(p - ey, hs, radius));
    float2 n = g / max(length(g), 0.0001);

    // Bord bombé : profil circulaire sur la bande [bord - depth, bord].
    float t = clamp(1.0 + d / depth, 0.0, 1.0);
    float bend = 1.0 - sqrt(max(1.0 - t * t, 0.0));
    float2 base = hs + p / zoom;
    float2 off = -n * bend * amount;

    float4 col;
    col.r = float(content.eval(base + off * (1.0 + dispersion)).r);
    col.g = float(content.eval(base + off).g);
    col.b = float(content.eval(base + off * (1.0 - dispersion)).b);
    col.a = 1.0;

    float lum = dot(col.rgb, float3(0.2126, 0.7152, 0.0722));
    col.rgb = mix(float3(lum), col.rgb, saturation);
    col.rgb = mix(col.rgb, tint.rgb, tint.a);

    // Reflets : liseré spéculaire orienté (lumière en haut à gauche), halo interne, brillance du haut.
    float2 light = normalize(float2(-0.55, -0.85));
    float facing = dot(n, light);
    float edge = 1.0 - smoothstep(0.0, rim, -d);
    float spec = edge * (0.22 + 0.78 * pow(abs(facing), 2.5));
    float inner = (1.0 - smoothstep(0.0, depth, -d)) * max(facing, 0.0) * 0.12;
    float sheen = (1.0 - coord.y / size.y) * 0.05;
    col.rgb += highlight * (spec * 0.6 + inner + sheen);

    float aa = clamp(0.5 - d, 0.0, 1.0);
    return half4(col * aa);
}
"""

// ---------------------------------------------------------------------------------------------
// Palette « Liquid Glass » : couleurs système d'Apple (bleu, cyan, orange) sur un fond profond.
// ---------------------------------------------------------------------------------------------

val DarkGlassColors = TidalColors(
    backgroundTop = Color(0xFF0A1B33),
    backgroundBottom = Color(0xFF02060D),
    surface = Color(0xFF16263B),
    surfaceHigh = Color(0xFF22344C),
    text = Color.White,
    textMuted = Color(0xFFEBEBF5).copy(alpha = 0.62f),
    accent = Color(0xFF64D2FF),
    accentBright = Color(0xFF8BE0FF),
    alert = Color(0xFFFF9F0A),
    curveFill = Color(0xFF64D2FF).copy(alpha = 0.22f),
    grid = Color.White.copy(alpha = 0.12f),
    isDark = true,
)

val LightGlassColors = TidalColors(
    backgroundTop = Color(0xFFEFF6FC),
    backgroundBottom = Color(0xFFD5E6F3),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFF2F5F9),
    text = Color(0xFF0B0B0F),
    textMuted = Color(0xFF3C3C43).copy(alpha = 0.66f),
    accent = Color(0xFF007AFF),
    accentBright = Color(0xFF0091D5),
    alert = Color(0xFFE07800),
    curveFill = Color(0xFF007AFF).copy(alpha = 0.16f),
    grid = Color(0xFF3C3C43).copy(alpha = 0.14f),
    isDark = false,
)

/** Teinte du verre flottant (barre d'onglets, boutons) : légère, pour laisser passer la scène. */
val TidalColors.glassTint: Color get() = if (isDark) Color(0xFF101A2A).copy(alpha = 0.38f) else Color.White.copy(alpha = 0.58f)

/** Remplissage des cartes de contenu (matériau « standard », sous la couche de navigation). */
val TidalColors.cardFill: Color get() = if (isDark) Color.White.copy(alpha = 0.075f) else Color.White.copy(alpha = 0.62f)

/**
 * Fond de scène : dégradé profond et halos colorés très doux, en parallaxe avec le défilement.
 * C'est ce que le verre réfracte : sans couleurs dessous, il n'y aurait rien à voir à travers.
 * Aucune animation permanente (batterie) : le fond ne bouge qu'avec le défilement.
 */
@Composable
fun GlassScene(scroll: () -> Float, modifier: Modifier = Modifier) {
    val c = LocalTidalColors.current
    val a = if (c.isDark) 1f else 0.75f
    val blobs = listOf(
        Triple(c.accent.copy(alpha = 0.42f * a), Offset(0.05f, 0.08f), 0.75f),
        Triple(Color(0xFF5E5CE6).copy(alpha = 0.40f * a), Offset(1.0f, 0.38f), 0.70f),
        Triple(c.alert.copy(alpha = 0.26f * a), Offset(0.0f, 0.78f), 0.65f),
        Triple(Color(0xFF30D158).copy(alpha = 0.16f * a), Offset(0.95f, 1.0f), 0.60f),
    )
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(c.backgroundTop, c.backgroundBottom)))
        val shift = -scroll() * 0.18f
        blobs.forEachIndexed { i, (color, at, radius) ->
            val r = size.width * radius
            val center = Offset(size.width * at.x, size.height * at.y + shift * (0.6f + 0.25f * i))
            drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, r), r, center)
        }
    }
}
