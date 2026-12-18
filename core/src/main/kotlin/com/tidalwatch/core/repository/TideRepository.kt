package com.tidalwatch.core.repository

import com.tidalwatch.core.model.DataSource
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.provider.TideDataProvider
import com.tidalwatch.core.provider.TideProviderException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

/** Stockage local des prédictions (Room dans l'app, mémoire dans les tests). */
interface TideCache {
    suspend fun load(portId: String, source: DataSource): TideDataSet?
    suspend fun save(data: TideDataSet)
}

/** Résultat d'une demande de prédictions. */
sealed interface TideResult {
    /** Données récupérées à l'instant auprès du fournisseur. */
    data class Fresh(val data: TideDataSet) : TideResult

    /** Données du cache. [error] non nul = l'actualisation a échoué (affichage « hors ligne »). */
    data class Cached(val data: TideDataSet, val error: TideProviderException?) : TideResult

    /** Rien d'utilisable : pas de cache valide et échec du fournisseur. */
    data class Failure(val error: TideProviderException, val expired: TideDataSet? = null) : TideResult
}

/**
 * Point d'accès unique aux prédictions : cache d'abord, recalcul seulement si nécessaire.
 * Le cache est indexé par port et par source : des données de sources différentes ne se mélangent jamais.
 */
class TideRepository(
    private val cache: TideCache,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val mutex = Mutex()

    /**
     * @param maxAge âge au-delà duquel on tente une actualisation.
     * @param minAhead couverture future minimale exigée du cache.
     */
    suspend fun get(
        port: Port,
        provider: TideDataProvider,
        forceRefresh: Boolean = false,
        maxAge: Duration = Duration.ofHours(24),
        minAhead: Duration = Duration.ofDays(7),
    ): TideResult = mutex.withLock {
        val now = clock.instant()
        // Cache en erreur (SQLite…) = cache absent, jamais fatal.
        val cached = try {
            cache.load(port.id, provider.source)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        val cacheUsable = cached != null && cached.covers(now)
        // Durée négative (horloge reculée depuis la sauvegarde) = périmé.
        val cacheFresh = cacheUsable &&
            Duration.between(cached!!.fetchedAt, now).let { !it.isNegative && it < maxAge } &&
            (cached.coverageEnd?.isAfter(now.plus(minAhead)) == true)

        if (cacheFresh && !forceRefresh) return@withLock TideResult.Cached(cached!!, null)

        try {
            val data = provider.fetch(port, fetchStart(now, port), FETCH_SPAN)
            try {
                cache.save(data)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Échec d'écriture du cache : les données fraîches restent valables.
            }
            TideResult.Fresh(data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TideProviderException) {
            if (cacheUsable) TideResult.Cached(cached!!, e) else TideResult.Failure(e, cached)
        } catch (e: Exception) {
            val err = TideProviderException.Unexpected(e)
            if (cacheUsable) TideResult.Cached(cached!!, err) else TideResult.Failure(err, cached)
        }
    }

    /** Lecture du cache seul (complications, notifications) : jamais de réseau. */
    suspend fun cachedOnly(portId: String, source: DataSource): TideDataSet? =
        cache.load(portId, source)?.takeIf { it.covers(clock.instant()) }

    companion object {
        /** Veille + 14 jours : consultation de J-1 à J+14, même sans recalcul. */
        val FETCH_SPAN: Duration = Duration.ofDays(15)

        /** Minuit de la veille, heure locale du port (gère les changements d'heure). */
        fun fetchStart(now: Instant, port: Port): Instant =
            ZonedDateTime.ofInstant(now, port.timeZone).toLocalDate().minusDays(1).atStartOfDay(port.timeZone).toInstant()
    }
}

/** Cache en mémoire (tests, aperçus). */
class InMemoryTideCache : TideCache {
    private val map = HashMap<Pair<String, DataSource>, TideDataSet>()
    override suspend fun load(portId: String, source: DataSource) = map[portId to source]
    override suspend fun save(data: TideDataSet) { map[data.portId to data.source] = data }
}
