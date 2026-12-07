package com.tidalwatch.core.provider

import com.tidalwatch.core.model.DataSource
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import java.time.Duration
import java.time.Instant

/**
 * Couche d'accès aux prédictions de marée, indépendante du fournisseur.
 * Pour ajouter un fournisseur (ex. SHOM sous licence), implémenter cette interface
 * et l'enregistrer dans la fabrique de l'application : rien d'autre ne change.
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
    class MissingApiKey : TideProviderException("Clé API absente")
    class Network(cause: Throwable) : TideProviderException("Erreur réseau : ${cause.message}", cause)
    class Http(val code: Int, detail: String?) : TideProviderException("HTTP $code${detail?.let { " : $it" } ?: ""}")
    class Unauthorized(detail: String?) : TideProviderException("Clé API refusée${detail?.let { " : $it" } ?: ""}")
    class QuotaExceeded(detail: String?) : TideProviderException("Crédits API épuisés${detail?.let { " : $it" } ?: ""}")
    class InvalidResponse(detail: String) : TideProviderException("Réponse invalide : $detail")
    class StationUnavailable(portName: String) : TideProviderException("Aucune station adaptée pour $portName")
}
