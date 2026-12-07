package com.tidalwatch.core.model

import java.time.Instant
import java.time.ZoneId

/** Type d'extremum de marée. */
enum class TideType { HIGH, LOW }

/** Pleine mer (HIGH) ou basse mer (LOW). Hauteur en mètres au-dessus du zéro des cartes. */
data class TideEvent(
    val time: Instant,
    val heightM: Double,
    val type: TideType,
    /** Coefficient (20–120) pour les pleines mers des ports français, sinon null. */
    val coefficient: Int? = null,
)

/** Hauteur d'eau prédite à un instant donné. */
data class TideHeight(val time: Instant, val heightM: Double)

/** Origine des données (prévu pour ajouter d'autres fournisseurs, ex. Shom sous licence). */
enum class DataSource {
    /** Calcul harmonique local (constantes ouvertes, sans réseau). */
    HARMONIC,
}

/**
 * Port ou zone côtière sélectionnable.
 * [dataAvailable] = false : aucune station adaptée ; l'app renvoie vers [alternativeId].
 */
data class Port(
    val id: String,
    val name: String,
    val zone: String,
    val latitude: Double,
    val longitude: Double,
    val timeZone: ZoneId,
    /** Nom de la station de mesure / référence utilisée. */
    val referenceStation: String,
    /** Termes de recherche supplémentaires (villes voisines, anciens noms…). */
    val aliases: List<String> = emptyList(),
    /** Le coefficient (référence Brest) s'applique-t-il à ce port ? */
    val coefficientApplicable: Boolean = true,
    val dataAvailable: Boolean = true,
    val alternativeId: String? = null,
    /** Remarque affichée à l'utilisateur (référence, limites…). */
    val note: String? = null,
)

/** Jeu de prédictions pour un port, tel qu'obtenu d'un fournisseur puis mis en cache. */
data class TideDataSet(
    val portId: String,
    val source: DataSource,
    /** Extrema triés par date. */
    val events: List<TideEvent>,
    /** Hauteurs régulières triées par date (peut être vide : interpolation cosinus). */
    val heights: List<TideHeight>,
    /** Date de récupération auprès du fournisseur (dernière actualisation). */
    val fetchedAt: Instant,
    /** Nom de la station renvoyé par le fournisseur, si connu. */
    val sourceStationName: String? = null,
    /** Référentiel vertical des hauteurs (« ZH » = zéro hydrographique). */
    val datum: String? = null,
    /** Mention de copyright à afficher (exigée par certains fournisseurs). */
    val copyright: String? = null,
) {
    val coverageStart: Instant? get() = listOfNotNull(events.firstOrNull()?.time, heights.firstOrNull()?.time).minOrNull()
    val coverageEnd: Instant? get() = listOfNotNull(events.lastOrNull()?.time, heights.lastOrNull()?.time).maxOrNull()

    fun covers(instant: Instant): Boolean {
        val s = coverageStart ?: return false
        val e = coverageEnd ?: return false
        return !instant.isBefore(s) && !instant.isAfter(e)
    }
}
