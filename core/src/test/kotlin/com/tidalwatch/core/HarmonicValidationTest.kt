package com.tidalwatch.core

import com.tidalwatch.core.harmonic.HarmonicData
import com.tidalwatch.core.harmonic.HarmonicPredictor
import com.tidalwatch.core.model.TideType
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.abs

/**
 * Comparaison avec l'annuaire officiel (prédictions Shom pour Brest, 7–13 décembre 2026,
 * heures UTC+1, relevées sur maree.info) : écarts maximaux tolérés 10 min et 10 cm.
 */
class HarmonicValidationTest {
    private val SEMI = setOf("M2", "S2", "N2", "K2", "2N2", "MI2", "NI2", "L2", "T2", "LM2", "EP2", "R2", "MKS", "MA2", "MB2")
    private data class Ref(val time: String, val type: TideType, val height: Double, val coef: Int?)

    private val brest = listOf(
        Ref("2026-12-07T03:36", TideType.HIGH, 6.39, 69), Ref("2026-12-07T09:57", TideType.LOW, 1.99, null),
        Ref("2026-12-07T15:56", TideType.HIGH, 6.33, 70), Ref("2026-12-07T22:16", TideType.LOW, 1.97, null),
        Ref("2026-12-08T04:15", TideType.HIGH, 6.52, 72), Ref("2026-12-08T10:37", TideType.LOW, 1.90, null),
        Ref("2026-12-08T16:34", TideType.HIGH, 6.39, 73), Ref("2026-12-08T22:54", TideType.LOW, 1.94, null),
        Ref("2026-12-09T04:52", TideType.HIGH, 6.60, 74), Ref("2026-12-09T11:14", TideType.LOW, 1.84, null),
        Ref("2026-12-09T17:10", TideType.HIGH, 6.40, 74), Ref("2026-12-09T23:29", TideType.LOW, 1.94, null),
        Ref("2026-12-10T05:27", TideType.HIGH, 6.63, 74), Ref("2026-12-10T11:50", TideType.LOW, 1.84, null),
        Ref("2026-12-10T17:44", TideType.HIGH, 6.37, 73), Ref("2026-12-11T00:04", TideType.LOW, 1.98, null),
        Ref("2026-12-11T06:01", TideType.HIGH, 6.59, 72), Ref("2026-12-11T12:25", TideType.LOW, 1.88, null),
        Ref("2026-12-11T18:18", TideType.HIGH, 6.29, 71), Ref("2026-12-12T00:38", TideType.LOW, 2.07, null),
        Ref("2026-12-12T06:36", TideType.HIGH, 6.50, 69), Ref("2026-12-12T13:00", TideType.LOW, 1.97, null),
        Ref("2026-12-12T18:53", TideType.HIGH, 6.16, 67), Ref("2026-12-13T01:13", TideType.LOW, 2.19, null),
        Ref("2026-12-13T07:11", TideType.HIGH, 6.36, 65), Ref("2026-12-13T13:35", TideType.LOW, 2.10, null),
        Ref("2026-12-13T19:27", TideType.HIGH, 6.00, 63),
    )

    @Test fun brestMatchesOfficialTable() {
        val p = HarmonicPredictor(HarmonicData.stations.getValue("brest"))
        val from = LocalDateTime.parse("2026-12-07T00:00").toInstant(ZoneOffset.ofHours(1))
        val events = p.extrema(from, Duration.ofDays(7))
        var maxDt = 0L
        var maxDh = 0.0
        for (r in brest) {
            val t = LocalDateTime.parse(r.time).toInstant(ZoneOffset.ofHours(1))
            val e = events.filter { it.type == r.type }.minBy { abs(Duration.between(it.time, t).seconds) }
            val dt = Duration.between(t, e.time).toMinutes()
            val dh = e.heightM - r.height
            println("%s %s officiel %.2f m | calculé %s %.2f m | Δ %+d min %+.2f m".format(r.time, r.type, r.height, e.time, e.heightM, dt, dh))
            maxDt = maxOf(maxDt, abs(dt)); maxDh = maxOf(maxDh, abs(dh))
        }
        // Coefficients : méthode « semi-diurne seule » et méthode « marnage ».
        val semi = HarmonicPredictor(HarmonicData.stations.getValue("brest")) { it in SEMI }
        val semiEv = semi.extrema(from.minusSeconds(43200), Duration.ofDays(8))
        for (r in brest.filter { it.coef != null }) {
            val t = LocalDateTime.parse(r.time).toInstant(ZoneOffset.ofHours(1))
            val i = semiEv.indices.filter { semiEv[it].type == TideType.HIGH }.minBy { abs(Duration.between(semiEv[it].time, t).seconds) }
            val lows = listOfNotNull(semiEv.getOrNull(i - 1), semiEv.getOrNull(i + 1)).map { it.heightM }.average()
            val halfRange = (semiEv[i].heightM - lows) / 2
            println("coef officiel ${r.coef} | semi-diurne %.1f".format(halfRange / 3.05 * 100))
        }
        println("ÉCART MAX : $maxDt min, %.2f m".format(maxDh))
        assertTrue("écart horaire $maxDt min", maxDt <= 10)
        assertTrue("écart de hauteur $maxDh m", maxDh <= 0.10)
    }
}
