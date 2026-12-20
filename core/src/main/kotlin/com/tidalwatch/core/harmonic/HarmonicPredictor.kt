package com.tidalwatch.core.harmonic

import com.tidalwatch.core.model.TideEvent
import com.tidalwatch.core.rust.RustCore
import com.tidalwatch.core.model.TideHeight
import com.tidalwatch.core.model.TideType
import java.time.Duration
import java.time.Instant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Constituante harmonique : amplitude (m) et phase de Greenwich (degrés, UTC). */
internal data class C(val name: String, val amplitudeM: Double, val phaseDeg: Double)

/** Constantes d'un marégraphe + niveau moyen (NM) au-dessus du zéro hydrographique. */
internal data class HarmonicStation(
    val meanLevelM: Double,
    val gaugeLatitude: Double,
    val gaugeLongitude: Double,
    val records: String,
    val ramSite: String,
    val constituents: List<C>,
)

/**
 * Prédiction harmonique classique : h(t) = Z0 + Σ f·H·cos(V0 + u − g)
 * - V0 : argument astronomique (conventions de Schureman, phases de Greenwich en UTC),
 * - f, u : corrections nodales (cycle lunaire de 18,6 ans),
 * - Z0 : niveau moyen au-dessus du zéro hydrographique (RAM du Shom).
 * Calcul entièrement local : aucun réseau, aucune clé.
 */
internal class HarmonicPredictor(
    private val station: HarmonicStation,
    /** false : force le calcul Kotlin (comparaison Rust/Kotlin dans les tests). */
    private val useNative: Boolean = RustCore.enabled,
    constituentFilter: (String) -> Boolean = { true },
) {

    private val terms = station.constituents.filter { it.name in ARGUMENTS && constituentFilter(it.name) }

    // Constantes passées au cœur Rust (RustCore) ; calcul Kotlin si la bibliothèque n'est pas chargée.
    private val names = terms.map { it.name }.toTypedArray()
    private val amps = DoubleArray(terms.size) { terms[it].amplitudeM }
    private val phases = DoubleArray(terms.size) { terms[it].phaseDeg }

    /** Corrections nodales et arguments V0 d'un jour UTC : objet immuable, publié d'un bloc. */
    private class DayCache(
        val day: Long,
        val f: DoubleArray,
        val u: DoubleArray,
        val speed: DoubleArray, // degrés / heure
        val v0: DoubleArray, // degrés à minuit UTC du jour
    )

    // Recalculé au plus une fois par jour (variation lente) ; champ @Volatile car partagé entre threads.
    @Volatile
    private var cache: DayCache? = null

    fun height(t: Instant): Double {
        val day = Math.floorDiv(t.epochSecond, 86_400L)
        val c = cache?.takeIf { it.day == day } ?: prepare(day)
        val hours = (t.epochSecond - day * 86_400L) / 3600.0
        var h = station.meanLevelM
        for (i in terms.indices) {
            val arg = c.v0[i] + c.speed[i] * hours + c.u[i] - terms[i].phaseDeg
            h += c.f[i] * terms[i].amplitudeM * cos(arg * DEG)
        }
        return h
    }

    private fun prepare(day: Long): DayCache {
        val t0 = Instant.ofEpochSecond(day * 86_400L)
        val a0 = Astro.at(t0)
        val a1 = Astro.at(t0.plusSeconds(3600))
        val f = DoubleArray(terms.size)
        val u = DoubleArray(terms.size)
        val speed = DoubleArray(terms.size)
        val v0 = DoubleArray(terms.size)
        terms.forEachIndexed { i, c ->
            val arg = ARGUMENTS.getValue(c.name)
            val v = arg.v(a0)
            var sp = arg.v(a1) - v
            sp = ((sp % 360) + 360) % 360 // vitesse angulaire réelle (< 360°/h)
            v0[i] = v
            speed[i] = sp
            val (ff, uu) = Nodal.fu(c.name, a0)
            f[i] = ff
            u[i] = uu
        }
        val result = DayCache(day, f, u, speed, v0)
        cache = result
        return result
    }

    /** Hauteurs régulières sur [from, from+span]. */
    fun series(from: Instant, span: Duration, step: Duration): List<TideHeight> {
        if (useNative) {
            RustCore.series(names, amps, phases, station.meanLevelM, from.epochSecond, span.seconds, step.seconds)?.let { h ->
                return h.indices.map { TideHeight(from.plusSeconds(it * step.seconds), h[it]) }
            }
        }
        val out = ArrayList<TideHeight>()
        var t = from
        val end = from.plus(span)
        while (!t.isAfter(end)) {
            out += TideHeight(t, height(t))
            t = t.plus(step)
        }
        return out
    }

    /**
     * Pleines et basses mers : balayage toutes les 6 min puis affinage par recherche du zéro
     * de la dérivée (précision < 10 s). Les « doubles pleines mers » (ex. Le Havre) sont gérées :
     * on ne garde que des extrema alternés, en retenant le plus marqué.
     */
    fun extrema(from: Instant, span: Duration): List<TideEvent> {
        if (useNative) {
            RustCore.extrema(names, amps, phases, station.meanLevelM, from.epochSecond, span.seconds)?.let { f ->
                return (0 until f.size / 3).map { i ->
                    TideEvent(Instant.ofEpochSecond(f[3 * i].toLong()), f[3 * i + 1], if (f[3 * i + 2] == 1.0) TideType.HIGH else TideType.LOW)
                }
            }
        }
        val step = 360L
        val raw = ArrayList<TideEvent>()
        val n = span.seconds / step
        fun hs(k: Long) = height(from.plusSeconds(k * step))
        var prev = hs(0)
        var cur = hs(1)
        for (k in 1 until n) {
            val next = hs(k + 1)
            val isMax = cur > prev && cur >= next
            val isMin = cur < prev && cur <= next
            if (isMax || isMin) {
                val t = refine(from.plusSeconds((k - 1) * step), from.plusSeconds((k + 1) * step), isMax)
                raw += TideEvent(t, height(t), if (isMax) TideType.HIGH else TideType.LOW)
            }
            prev = cur
            cur = next
        }
        return alternate(raw)
    }

    private fun refine(a: Instant, b: Instant, max: Boolean): Instant {
        // Recherche par section dorée de l'extremum sur [a, b].
        var lo = a.epochSecond.toDouble()
        var hi = b.epochSecond.toDouble()
        val g = (sqrt5 - 1) / 2
        fun f(x: Double): Double { val h = height(Instant.ofEpochSecond(x.toLong())); return if (max) -h else h }
        var x1 = hi - g * (hi - lo)
        var x2 = lo + g * (hi - lo)
        var f1 = f(x1)
        var f2 = f(x2)
        while (hi - lo > 5) {
            if (f1 < f2) { hi = x2; x2 = x1; f2 = f1; x1 = hi - g * (hi - lo); f1 = f(x1) }
            else { lo = x1; x1 = x2; f1 = f2; x2 = lo + g * (hi - lo); f2 = f(x2) }
        }
        // Arrondi à la minute, comme les annuaires.
        val sec = ((lo + hi) / 2).toLong()
        return Instant.ofEpochSecond(Math.round(sec / 60.0) * 60)
    }

    private fun alternate(events: List<TideEvent>): List<TideEvent> {
        val out = ArrayList<TideEvent>()
        for (e in events) {
            val last = out.lastOrNull()
            if (last != null && last.type == e.type) {
                val better = if (e.type == TideType.HIGH) e.heightM > last.heightM else e.heightM < last.heightM
                if (better) out[out.size - 1] = e
            } else {
                out += e
            }
        }
        return out
    }

    private companion object {
        const val DEG = PI / 180
        val sqrt5 = kotlin.math.sqrt(5.0)
    }
}

/** Arguments astronomiques (degrés) au temps t. */
internal data class Astro(
    val T: Double, // angle horaire du soleil moyen à Greenwich (180° + 15°·heure UTC)
    val s: Double, // longitude moyenne de la Lune
    val h: Double, // longitude moyenne du Soleil
    val p: Double, // longitude du périgée lunaire
    val N: Double, // longitude du nœud ascendant lunaire
    val p1: Double, // longitude du périhélie
) {
    companion object {
        fun at(t: Instant): Astro {
            val jd = t.epochSecond / 86_400.0 + 2440587.5
            val c = (jd - 2451545.0) / 36525.0
            val hoursUtc = ((t.epochSecond % 86_400L) + 86_400L) % 86_400L / 3600.0
            return Astro(
                T = 180.0 + 15.0 * hoursUtc,
                s = 218.3164477 + 481267.88123421 * c,
                h = 280.46646 + 36000.76983 * c,
                p = 83.3532465 + 4069.0137287 * c,
                N = 125.04452 - 1934.136261 * c,
                p1 = 282.93735 + 1.71946 * c,
            )
        }
    }
}

/** V0 d'une constituante en fonction des arguments astronomiques (Schureman). */
internal fun interface Argument { fun v(a: Astro): Double }

internal val ARGUMENTS: Map<String, Argument> = mapOf(
    // Longues périodes
    "SA" to Argument { it.h },
    "SSA" to Argument { 2 * it.h },
    "MM" to Argument { it.s - it.p },
    "MSF" to Argument { 2 * it.s - 2 * it.h },
    "MF" to Argument { 2 * it.s },
    "MTM" to Argument { 3 * it.s - it.p },
    "MSQ" to Argument { 4 * it.s - 2 * it.h },
    // Diurnes
    "2Q1" to Argument { it.T - 4 * it.s + it.h + 2 * it.p + 90 },
    "Q1" to Argument { it.T - 3 * it.s + it.h + it.p + 90 },
    "O1" to Argument { it.T - 2 * it.s + it.h + 90 },
    "M1" to Argument { it.T - it.s + it.h + it.p - 90 },
    "P1" to Argument { it.T - it.h + 90 },
    "S1" to Argument { it.T },
    "K1" to Argument { it.T + it.h - 90 },
    "J1" to Argument { it.T + it.s + it.h - it.p - 90 },
    "OO1" to Argument { it.T + 2 * it.s + it.h - 90 },
    // Semi-diurnes
    "EP2" to Argument { 2 * it.T - 5 * it.s + 4 * it.h + it.p },
    "2N2" to Argument { 2 * it.T - 4 * it.s + 2 * it.h + 2 * it.p },
    "MI2" to Argument { 2 * it.T - 4 * it.s + 4 * it.h },
    "N2" to Argument { 2 * it.T - 3 * it.s + 2 * it.h + it.p },
    "NI2" to Argument { 2 * it.T - 3 * it.s + 4 * it.h - it.p },
    "M2" to Argument { 2 * it.T - 2 * it.s + 2 * it.h },
    "MA2" to Argument { 2 * it.T - 2 * it.s + it.h },
    "MB2" to Argument { 2 * it.T - 2 * it.s + 3 * it.h },
    "LM2" to Argument { 2 * it.T - it.s + it.p + 180 },
    "L2" to Argument { 2 * it.T - it.s + 2 * it.h - it.p + 180 },
    "T2" to Argument { 2 * it.T - it.h + it.p1 },
    "S2" to Argument { 2 * it.T },
    "R2" to Argument { 2 * it.T + it.h - it.p1 + 180 },
    "K2" to Argument { 2 * it.T + 2 * it.h },
    "MKS" to Argument { 2 * it.T - 2 * it.s + 4 * it.h },
    // Tiers-diurnes et eaux peu profondes
    "M3" to Argument { 3 * it.T - 3 * it.s + 3 * it.h },
    "S3" to Argument { 3 * it.T },
    "MN4" to Argument { 4 * it.T - 5 * it.s + 4 * it.h + it.p },
    "M4" to Argument { 4 * it.T - 4 * it.s + 4 * it.h },
    "N4" to Argument { 4 * it.T - 6 * it.s + 4 * it.h + 2 * it.p },
    "MS4" to Argument { 4 * it.T - 2 * it.s + 2 * it.h },
    "S4" to Argument { 4 * it.T },
    "M6" to Argument { 6 * it.T - 6 * it.s + 6 * it.h },
    "M8" to Argument { 8 * it.T - 8 * it.s + 8 * it.h },
)

/** Corrections nodales f (facteur) et u (degrés), formules usuelles en fonction de N. */
internal object Nodal {
    /** L2 dépend aussi du périgée lunaire (Schureman, éq. 215 et 214). */
    private fun l2(a: Astro, fM2: Double, uM2: Double): Pair<Double, Double> {
        val n = Math.toRadians(a.N)
        val i = kotlin.math.acos(0.91370 - 0.03569 * kotlin.math.cos(n))
        val nu = kotlin.math.asin(0.08968 * kotlin.math.sin(n) / kotlin.math.sin(i))
        val xi = n - 2 * kotlin.math.atan(0.64412 * kotlin.math.tan(n / 2)) - nu
        val bigP = Math.toRadians(a.p) - xi
        val t2 = kotlin.math.tan(i / 2).let { it * it }
        val raInv = kotlin.math.sqrt(1 - 12 * t2 * kotlin.math.cos(2 * bigP) + 36 * t2 * t2)
        val r = Math.toDegrees(kotlin.math.atan2(kotlin.math.sin(2 * bigP), 1 / (6 * t2) - kotlin.math.cos(2 * bigP)))
        return (fM2 * raInv) to (uM2 - r)
    }

    private fun c(x: Double) = cos(Math.toRadians(x))
    private fun s(x: Double) = sin(Math.toRadians(x))

    fun fu(name: String, a: Astro): Pair<Double, Double> {
        val n = a.N
        val fM2 = 1.0004 - 0.0373 * c(n) + 0.0002 * c(2 * n)
        val uM2 = -2.14 * s(n)
        val fO1 = 1.0089 + 0.1871 * c(n) - 0.0147 * c(2 * n) + 0.0014 * c(3 * n)
        val uO1 = 10.80 * s(n) - 1.34 * s(2 * n) + 0.19 * s(3 * n)
        val fK1 = 1.0060 + 0.1150 * c(n) - 0.0088 * c(2 * n) + 0.0006 * c(3 * n)
        val uK1 = -8.86 * s(n) + 0.68 * s(2 * n) - 0.07 * s(3 * n)
        val fK2 = 1.0241 + 0.2863 * c(n) + 0.0083 * c(2 * n) - 0.0015 * c(3 * n)
        val uK2 = -17.74 * s(n) + 0.68 * s(2 * n) - 0.04 * s(3 * n)
        val fMf = 1.043 + 0.414 * c(n)
        val uMf = -23.7 * s(n) + 2.7 * s(2 * n) - 0.4 * s(3 * n)
        return when (name) {
            "SA", "SSA", "S1", "P1", "S2", "T2", "R2", "S3", "S4" -> 1.0 to 0.0
            "MM" -> (1.0 - 0.130 * c(n)) to 0.0
            "MF", "MTM", "MSQ" -> fMf to uMf
            "MSF" -> fM2 to -uM2
            "O1", "Q1", "2Q1", "M1" -> fO1 to uO1
            "K1" -> fK1 to uK1
            "J1" -> (1.0129 + 0.1676 * c(n) - 0.0170 * c(2 * n) + 0.0016 * c(3 * n)) to (-12.94 * s(n) + 1.34 * s(2 * n) - 0.19 * s(3 * n))
            "OO1" -> (1.1027 + 0.6504 * c(n) + 0.0317 * c(2 * n) - 0.0014 * c(3 * n)) to (-36.68 * s(n) + 4.02 * s(2 * n) - 0.57 * s(3 * n))
            "K2" -> fK2 to uK2
            "MKS" -> (fM2 * fK2) to (uM2 + uK2)
            "M3" -> Math.pow(fM2, 1.5) to 1.5 * uM2
            "M4", "MN4", "N4" -> (fM2 * fM2) to 2 * uM2
            "MS4" -> fM2 to uM2
            "L2" -> l2(a, fM2, uM2)
            "M6" -> Math.pow(fM2, 3.0) to 3 * uM2
            "M8" -> Math.pow(fM2, 4.0) to 4 * uM2
            else -> fM2 to uM2 // M2, N2, 2N2, MI2, NI2, LM2, L2, EP2, MA2, MB2
        }
    }
}
