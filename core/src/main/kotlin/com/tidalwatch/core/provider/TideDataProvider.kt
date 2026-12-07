package com.tidalwatch.core.provider

import com.tidalwatch.core.model.DataSource
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import java.time.Duration
import java.time.Instant

/**
 * Couche d'accès aux prédictions de marée, indépendante du fournisseur.
 * Fournisseur par défaut : [com.tidalwatch.core.harmonic.HarmonicTideProvider] (calcul local).
 * Pour ajouter un fournisseur (ex. Shom sous licence), implémenter cette interface
 * et l'enregistrer dans AppContainer : rien d'autre ne change.
 */
interface TideDataProvider {
    val source: DataSource

    /**
     * Prédictions (extrema + hauteurs régulières, coefficients si applicables) pour [port],
     * de [from] à [from] + [span]. Lève une [TideProviderException] en cas d'échec.
     */
    suspend fun fetch(port: Port, from: Instant, span: Duration): TideDataSet
}

/** Erreurs typées, traduites en messages clairs par l'interface. */
sealed class TideProviderException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** Lieu sans station de marée adaptée : on ne fabrique jamais de données. */
    class StationUnavailable(portName: String) : TideProviderException("Aucune station adaptée pour $portName")

    /** Erreur inattendue du fournisseur (calcul, lecture…). */
    class Unexpected(cause: Throwable) : TideProviderException("Erreur : ${cause.message}", cause)
}
