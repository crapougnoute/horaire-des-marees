package com.tidalwatch.core.harmonic

import com.tidalwatch.core.model.Port
import com.tidalwatch.core.rust.RustCore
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

    @Volatile private var names: List<String> = emptyList()
    private val countryNames = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun country(cc: String) = countryNames.getOrPut(cc) { Locale("", cc).getDisplayCountry(Locale.FRENCH).ifBlank { cc } }

    /** Toutes les stations analysées en Kotlin : repli sans bibliothèque Rust, et tests. */
    val entries: Map<String, Entry> by lazy { load() }

    private fun text(): ByteArray? = WorldStations::class.java.getResourceAsStream(RESOURCE)?.let { GZIPInputStream(it).use { s -> s.readBytes() } }

    /**
     * Catalogue analysé par Rust (premier accès) : la recherche et le port le plus proche ne créent plus
     * 2 200 objets Kotlin ; une station n'est analysée ici que lorsqu'on l'ouvre.
     */
    private val rustLoaded: Boolean by lazy {
        RustCore.available && runCatching {
            val head = RustCore.catalogLoad(text() ?: return@runCatching false) ?: return@runCatching false
            names = head.first().split(' ')
            val codes = head.drop(1)
            RustCore.catalogCountries(codes.toTypedArray(), codes.map(::country).toTypedArray())
            true
        }.getOrDefault(false)
    }

    private fun rust() = RustCore.enabled && rustLoaded

    private val parsed = java.util.concurrent.ConcurrentHashMap<String, Entry>()

    fun entry(id: String): Entry? =
        if (rust()) parsed[id] ?: RustCore.catalogLine(id)?.let(::parse)?.also { parsed[id] = it } else entries[id]

    /** (port, le nom commence par la recherche) dans l'ordre du fichier ; null : utiliser le repli Kotlin. */
    fun search(query: String, limit: Int): List<Pair<Port, Boolean>>? {
        if (!rust()) return null
        val ids = RustCore.catalogSearch(query, limit) ?: return null
        return ids.mapNotNull { t -> entry(t.substring(1))?.let { it.port to (t[0] == '1') } }
    }

    /** Station la plus proche et sa distance (km) ; null : utiliser le repli Kotlin. */
    fun nearest(lat: Double, lon: Double): Pair<Port, Double>? {
        if (!rust()) return null
        val (id, d) = RustCore.catalogNearest(lat, lon)?.split('\t') ?: return null
        return entry(id)?.let { it.port to d.toDouble() }
    }

    /**
     * id, nom, pays, zone, lat, lon, fuseau, niveau moyen, réf. (Z = zéro hydro, L = PBMA estimée),
     * coefficient (1/0), période de mesure, grande ville proche (recherche), constantes.
     * Ligne invalide (fuseau inconnu, champ manquant…) : null, les autres restent utilisables.
     */
    private fun parse(line: String): Entry? = runCatching {
        val f = line.split('\t')
        val country = country(f[2])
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
        Entry(port, f[7].toDouble(), f[8] == "Z", f[10], f[12])
    }.getOrNull()

    private fun load(): Map<String, Entry> {
        val stream = WorldStations::class.java.getResourceAsStream(RESOURCE) ?: return emptyMap()
        val out = LinkedHashMap<String, Entry>(8192)
        GZIPInputStream(stream).bufferedReader().useLines { lines ->
            for (line in lines) {
                if (line.startsWith("#")) { names = line.substring(1).split(' '); continue }
                parse(line)?.let { out[it.port.id] = it }
            }
        }
        return out
    }
}
