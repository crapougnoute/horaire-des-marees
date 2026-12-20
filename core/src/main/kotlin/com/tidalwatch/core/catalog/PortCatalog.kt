package com.tidalwatch.core.catalog

import com.tidalwatch.core.harmonic.WorldStations
import com.tidalwatch.core.model.Port
import java.text.Normalizer
import java.time.ZoneId
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ports disponibles. Les coordonnées sont celles des marégraphes / ports de référence ;
 * les constantes harmoniques viennent du marégraphe le plus proche (voir HarmonicData),
 * dont le nom est affiché dans les Paramètres.
 */
object PortCatalog {
    private val PARIS: ZoneId = ZoneId.of("Europe/Paris")

    val ports: List<Port> = listOf(
        Port("dunkerque", "Dunkerque", "Mer du Nord", 51.0480, 2.3668, PARIS, "Dunkerque"),
        Port("le-havre", "Le Havre", "Baie de Seine", 49.4819, 0.1061, PARIS, "Le Havre"),
        Port("cherbourg", "Cherbourg", "Cotentin – Manche", 49.6513, -1.6356, PARIS, "Cherbourg", aliases = listOf("Cherbourg-en-Cotentin")),
        Port("saint-malo", "Saint-Malo", "Bretagne nord", 48.6406, -2.0283, PARIS, "Saint-Malo", aliases = listOf("Dinard")),
        Port("roscoff", "Roscoff", "Bretagne nord", 48.7183, -3.9661, PARIS, "Roscoff"),
        Port("brest", "Brest", "Finistère – Iroise", 48.3829, -4.4950, PARIS, "Brest"),
        Port("concarneau", "Concarneau", "Bretagne sud", 47.8733, -3.9067, PARIS, "Concarneau"),
        Port("saint-nazaire", "Saint-Nazaire", "Estuaire de la Loire", 47.2669, -2.2019, PARIS, "Saint-Nazaire"),
        Port(
            "nantes", "Nantes", "Estuaire de la Loire", 47.2063, -1.5640, PARIS, "—",
            aliases = listOf("Loire"),
            dataAvailable = false,
            alternativeId = "saint-nazaire",
            note = "La marée à Nantes dépend fortement du débit de la Loire. Le marégraphe « Nantes (Chantenay) » " +
                "est proposé dans la recherche, à titre indicatif ; Saint-Nazaire (embouchure) est plus fiable.",
        ),
        Port("les-sables", "Les Sables-d'Olonne", "Vendée", 46.4997, -1.7930, PARIS, "Les Sables-d'Olonne", aliases = listOf("Olonne")),
        Port("la-rochelle", "La Rochelle – La Pallice", "Charente-Maritime", 46.1583, -1.2206, PARIS, "La Rochelle-La Pallice", aliases = listOf("La Rochelle", "La Pallice", "Ré")),
        Port("arcachon", "Arcachon (Eyrac)", "Bassin d'Arcachon", 44.6650, -1.1636, PARIS, "Arcachon-Eyrac", aliases = listOf("Arcachon", "Cap Ferret")),
        Port(
            "boucau", "Boucau-Bayonne", "Côte basque", 43.5276, -1.5148, PARIS, "Boucau-Bayonne",
            aliases = listOf("Biarritz", "Bayonne", "Anglet"),
            note = "Station la plus proche de Biarritz (≈ 6 km). Aucune correction n'est appliquée pour Biarritz.",
        ),
    )

    /** Ports ci-dessus + marégraphes du monde entier (TICON-3), chargés au premier besoin. */
    val all: List<Port> by lazy { ports + WorldStations.entries.values.map { it.port } }

    // Ports principaux sans charger les 2 200 marégraphes du monde : le premier écran s'affiche sans attendre.
    private val mainById = ports.associateBy { it.id }

    const val DEFAULT_PORT_ID = "brest"
    /** Le coefficient de marée français est défini à partir de la marée à Brest. */
    const val COEFFICIENT_REFERENCE_ID = "brest"

    fun byId(id: String?): Port? = id?.let { mainById[it] ?: WorldStations.entry(it)?.port }

    fun require(id: String): Port = byId(id) ?: error("Port inconnu : $id")

    private fun searchFields(p: Port) = (listOf(p.name, p.zone, p.referenceStation) + p.aliases).map(::normalize)
    private val searchText by lazy { all.associate { p -> p.id to searchFields(p) } }
    private val mainSearchText by lazy { ports.associate { p -> p.id to searchFields(p) } }

    /**
     * Recherche insensible à la casse et aux accents, sur le nom, la zone (ou le pays) et les alias,
     * dans le monde entier. Sans texte : la liste des ports principaux. Noms commençant par la
     * recherche d'abord ; résultats limités à [limit] pour rester fluide sur la montre.
     */
    fun search(query: String, limit: Int = 80): List<Port> {
        val q = normalize(query)
        if (q.isBlank()) return ports
        // Monde entier cherché par Rust ; même ordre que le repli : noms commençant par la recherche d'abord,
        // ports principaux avant les marégraphes du monde.
        WorldStations.search(query, limit)?.let { world ->
            val main = ports.filter { p -> mainSearchText.getValue(p.id).any { it.contains(q) } }
                .map { it to normalize(it.name).startsWith(q) }
            val (first, rest) = (main + world).partition { it.second }
            return (first + rest).map { it.first }.take(limit)
        }
        return all.filter { p -> searchText.getValue(p.id).any { it.contains(q) } }
            .sortedBy { if (normalize(it.name).startsWith(q)) 0 else 1 }
            .take(limit)
    }

    /** Port (avec données) le plus proche d'une position GPS, partout dans le monde, avec sa distance en km. */
    fun nearest(latitude: Double, longitude: Double): Pair<Port, Double> {
        WorldStations.nearest(latitude, longitude)?.let { world ->
            val main = ports.filter { it.dataAvailable }.map { it to distanceKm(latitude, longitude, it.latitude, it.longitude) }
            return (main + world).minBy { it.second }
        }
        return all.filter { it.dataAvailable }
            .map { it to distanceKm(latitude, longitude, it.latitude, it.longitude) }
            .minBy { it.second }
    }

    private val MARKS = Regex("\\p{M}+")
    private val NON_ALNUM = Regex("[^a-z0-9]+")

    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(MARKS, "")
            .lowercase()
            .replace(NON_ALNUM, " ")
            .trim()

    /** Distance orthodromique (haversine). */
    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }
}
