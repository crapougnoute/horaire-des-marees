package com.tidalwatch.core.harmonic

import com.tidalwatch.core.model.Port
import java.time.ZoneId
import java.util.Locale
import java.util.zip.GZIPInputStream

/**
 * Marégraphes du monde entier (TICON-3), générés par tools/generate_world.py dans
 * resources/tides/world.tsv.gz. Le fichier entier est lu et ses métadonnées analysées au premier
 * accès à [entries] (chargement paresseux) ; seules les constantes harmoniques d'une station
 * ne sont décodées que lorsqu'on la consulte. Une ligne invalide (ex. fuseau inconnu du
 * système) est ignorée sans empêcher le chargement des autres.
 */
internal object WorldStations {
    const val RESOURCE = "/tides/world.tsv.gz"

    class Entry(val port: Port, val meanLevelM: Double, val chartDatum: Boolean, val records: String, private val raw: String) {
        val station: HarmonicStation by lazy {
            HarmonicStation(
                meanLevelM = meanLevelM,
                gaugeLatitude = port.latitude,
                gaugeLongitude = port.longitude,
                records = records,
                ramSite = port.name,
                constituents = raw.split(' ').map { t ->
                    val (i, a, p) = t.split(':')
                    C(names[i.toInt()], a.toInt() / 1000.0, p.toInt() / 10.0)
                },
            )
        }
    }

    private lateinit var names: List<String>

    val entries: Map<String, Entry> by lazy { load() }

    private fun load(): Map<String, Entry> {
        val stream = WorldStations::class.java.getResourceAsStream(RESOURCE) ?: return emptyMap()
        val out = LinkedHashMap<String, Entry>(8192)
        val countries = HashMap<String, String>()
        GZIPInputStream(stream).bufferedReader().useLines { lines ->
            for (line in lines) {
                if (line.startsWith("#")) { names = line.substring(1).split(' '); continue }
                // id, nom, pays, zone, lat, lon, fuseau, niveau moyen, réf. (Z = zéro hydro, L = PBMA estimée),
                // coefficient (1/0), période de mesure, grande ville proche (recherche), constantes
                // Ligne invalide (fuseau inconnu, champ manquant…) : ignorée, les autres restent chargées.
                runCatching {
                    val f = line.split('\t')
                    val cc = f[2]
                    val country = countries.getOrPut(cc) { Locale("", cc).getDisplayCountry(Locale.FRENCH).ifBlank { cc } }
                    val port = Port(
                        id = f[0],
                        name = f[1],
                        zone = f[3].ifBlank { country },
                        latitude = f[4].toDouble(),
                        longitude = f[5].toDouble(),
                        timeZone = ZoneId.of(f[6]),
                        referenceStation = f[1],
                        aliases = listOf(country, f[11]),
                        coefficientApplicable = f[9] == "1",
                    )
                    out[port.id] = Entry(port, f[7].toDouble(), f[8] == "Z", f[10], f[12])
                }
            }
        }
        return out
    }
}
