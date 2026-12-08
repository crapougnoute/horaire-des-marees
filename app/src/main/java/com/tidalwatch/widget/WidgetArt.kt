package com.tidalwatch.widget

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import com.tidalwatch.core.astro.LightBand
import com.tidalwatch.core.model.TideType
import com.tidalwatch.ui.components.bandColor
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Dessins des widgets (RemoteViews n'accepte que des images) : mêmes formes et couleurs que l'application. */
object WidgetArt {
    private const val CYAN = 0xFF43E4E8.toInt()
    private const val ORANGE = 0xFFFFB45C.toInt()
    private const val OFF_WHITE = 0xFFF4F8FA.toInt()
    private const val BLUE_GREY = 0xFF8FA8B8.toInt()
    private const val NIGHT = 0xFF071827.toInt()

    private fun paint(block: Paint.() -> Unit = {}) = Paint(Paint.ANTI_ALIAS_FLAG).apply(block)

    /** Lune éclairée selon l'élongation (terminateur elliptique), avec un léger halo. */
    fun moon(elongationDeg: Double, sizePx: Int): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val cx = sizePx / 2f
        val r = sizePx / 2f * 0.8f
        cv.drawCircle(cx, cx, sizePx / 2f, paint {
            shader = RadialGradient(cx, cx, sizePx / 2f, intArrayOf(0x3343E4E8, 0x0043E4E8), null, Shader.TileMode.CLAMP)
        })
        cv.drawCircle(cx, cx, r, paint { color = 0xFF16324A.toInt() })
        val e = Math.toRadians(((elongationDeg % 360) + 360) % 360)
        val waxing = e < Math.PI
        val k = (cos(e) * r).toFloat()
        val path = Path().apply {
            moveTo(cx, cx - r)
            arcTo(RectF(cx - r, cx - r, cx + r, cx + r), -90f, if (waxing) 180f else -180f, false)
            val sweep = if (waxing == (k > 0)) -180f else 180f
            arcTo(RectF(cx - abs(k), cx - r, cx + abs(k), cx + r), 90f, sweep, false)
            close()
        }
        cv.drawPath(path, paint { color = 0xFFE9F1F4.toInt() })
        return bmp
    }

    /** Horloge des marées : PM en haut, BM en bas, aiguille orange selon la progression du cycle. */
    fun tideClock(previousType: TideType, progress: Float, sizePx: Int, density: Float, pm: String, bm: String): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val stroke = 4 * density
        val c = sizePx / 2f
        val radius = c - 5 * density - stroke / 2
        val oval = RectF(c - radius, c - radius, c + radius, c + radius)
        cv.drawArc(oval, -90f, 180f, false, paint { style = Paint.Style.STROKE; strokeWidth = stroke; color = 0x2E8FA8B8 })
        cv.drawArc(oval, 90f, 180f, false, paint { style = Paint.Style.STROKE; strokeWidth = stroke; color = 0x2919C7D5 })
        val angle = (if (previousType == TideType.HIGH) 0f else 180f) + 180f * progress.coerceIn(0f, 1f)
        val start = if (previousType == TideType.HIGH) 0f else 180f
        if (angle - start > 0.5f) {
            cv.drawArc(oval, start - 90f, angle - start, false, paint {
                style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND
                shader = SweepGradient(c, c, intArrayOf(0x4D19C7D5, CYAN), null)
            })
        }
        for (i in 0 until 12) {
            val major = i == 0 || i == 6
            val a = Math.toRadians(i * 30.0 - 90)
            val r0 = radius - stroke
            val r1 = r0 - (if (major) 9 else 4) * density
            cv.drawLine(
                c + cos(a).toFloat() * r0, c + sin(a).toFloat() * r0, c + cos(a).toFloat() * r1, c + sin(a).toFloat() * r1,
                paint { color = if (major) OFF_WHITE else 0xB38FA8B8.toInt(); strokeWidth = (if (major) 2f else 1.2f) * density; strokeCap = Paint.Cap.ROUND },
            )
        }
        val label = paint { color = BLUE_GREY; textSize = 10 * density; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.1f }
        cv.drawText(pm, c, c - radius + stroke + 13 * density + label.textSize * 0.8f, label)
        cv.drawText(bm, c, c + radius - stroke - 13 * density, label)
        val rad = Math.toRadians(angle - 90.0)
        val dx = cos(rad).toFloat()
        val dy = sin(rad).toFloat()
        val bx = c + dx * radius
        val by = c + dy * radius
        val tipR = radius - 20 * density
        val w = 3 * density
        val needle = Path().apply {
            moveTo(c + dx * tipR, c + dy * tipR)
            lineTo(bx - dy * w, by + dx * w)
            lineTo(bx + dy * w, by - dx * w)
            close()
        }
        cv.drawPath(needle, paint { color = ORANGE })
        cv.drawCircle(bx, by, 11 * density, paint { shader = RadialGradient(bx, by, 11 * density, intArrayOf(0x73FFB45C, 0x00FFB45C), null, Shader.TileMode.CLAMP) })
        cv.drawCircle(bx, by, 4.5f * density, paint { color = ORANGE })
        cv.drawCircle(bx, by, 1.8f * density, paint { color = NIGHT })
        return bmp
    }

    /** Frise de lumière de la journée (nuit → heure bleue → heure dorée → jour) avec le repère de l'heure actuelle. */
    fun lightTimeline(bands: List<LightBand>, nowFraction: Float?, w: Int, h: Int, density: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        if (bands.isEmpty()) return bmp
        val cv = Canvas(bmp)
        val radius = 6 * density
        val clip = Path().apply { addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, Path.Direction.CW) }
        cv.clipPath(clip)
        val step = w.toFloat() / bands.size
        val p = paint()
        bands.forEachIndexed { i, b ->
            p.color = bandColor(b).toArgb()
            cv.drawRect(i * step, 0f, (i + 1) * step + 0.5f, h.toFloat(), p)
        }
        if (nowFraction != null && nowFraction in 0f..1f) {
            val x = nowFraction * w
            cv.drawLine(x, 0f, x, h.toFloat(), paint { color = 0x66000000; strokeWidth = 4 * density; maskFilter = BlurMaskFilter(2 * density, BlurMaskFilter.Blur.NORMAL) })
            cv.drawLine(x, 0f, x, h.toFloat(), paint { color = OFF_WHITE; strokeWidth = 2 * density })
        }
        return bmp
    }

    /** Pastille de couleur (lumière actuelle, phase…) avec un fin liseré. */
    fun dot(color: Int, sizePx: Int): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val c = sizePx / 2f
        cv.drawCircle(c, c, c, paint { this.color = color })
        cv.drawCircle(c, c, c - 1, paint { style = Paint.Style.STROKE; strokeWidth = 1.5f; this.color = 0x40FFFFFF })
        return bmp
    }
}
