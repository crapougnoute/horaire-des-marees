package com.tidalwatch.core.provider.worldtides

import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.model.DataSource
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.model.TideEvent
import com.tidalwatch.core.model.TideHeight
import com.tidalwatch.core.model.TideType
import com.tidalwatch.core.provider.TideDataProvider
import com.tidalwatch.core.provider.TideProviderException
import com.tidalwatch.core.tide.CoefficientCalculator
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Fournisseur WorldTides v3 (clé API requise, crédits payants ; voir README).
 * Coût par actualisation d'un port : hauteurs (1 crédit / 7 j) + extrema (1 crédit / 7 j)
 * + extrema de Brest pour les coefficients (1 crédit), soit 3 crédits.
 * Hauteurs exprimées par rapport au zéro des cartes (datum « CD »), comme les annuaires français.
 */
class WorldTidesProvider(
    private val apiKey: String,
    private val api: WorldTidesApi = createApi(),
    private val clock: Clock = Clock.systemUTC(),
) : TideDataProvider {

    override val source = DataSource.WORLDTIDES

    override suspend fun fetch(port: Port, from: Instant, span: Duration): TideDataSet {
        if (apiKey.isBlank()) throw TideProviderException.MissingApiKey()
        if (!port.dataAvailable) throw TideProviderException.StationUnavailable(port.name)

        val main = call(port.latitude, port.longitude, from, span, listOf("heights", "extremes"))
        var events = main.extremes.map { it.toEvent() }.sortedBy { it.time }
        val heights = main.heights.map { TideHeight(Instant.ofEpochSecond(it.dt), it.height) }.sortedBy { it.time }
        if (events.isEmpty()) throw TideProviderException.InvalidResponse("aucun extremum renvoyé")

        if (port.coefficientApplicable) {
            // Les coefficients se calculent sur la marée de Brest, sur une fenêtre élargie d'un jour.
            val brestEvents = if (port.id == PortCatalog.COEFFICIENT_REFERENCE_ID) {
                events
            } else {
                val brest = PortCatalog.require(PortCatalog.COEFFICIENT_REFERENCE_ID)
                call(brest.latitude, brest.longitude, from.minus(Duration.ofHours(12)), span.plusHours(24), listOf("extremes"))
                    .extremes.map { it.toEvent() }.sortedBy { it.time }
            }
            events = CoefficientCalculator.apply(events, brestEvents)
        }

        return TideDataSet(
            portId = port.id,
            source = source,
            events = events,
            heights = heights,
            fetchedAt = clock.instant(),
            sourceStationName = main.station,
            datum = main.responseDatum ?: DATUM,
            copyright = main.copyright,
        )
    }

    private suspend fun call(lat: Double, lon: Double, from: Instant, span: Duration, flags: List<String>): WorldTidesResponse {
        val response = try {
            api.tides(
                lat = lat, lon = lon,
                startEpochSeconds = from.epochSecond,
                lengthSeconds = span.seconds,
                datum = DATUM,
                key = apiKey,
                stepSeconds = if ("heights" in flags) STEP_SECONDS else null,
                flags = flags,
            )
        } catch (e: IOException) {
            throw TideProviderException.Network(e)
        }
        val raw = (if (response.isSuccessful) response.body() else response.errorBody())?.string().orEmpty()
        val parsed = try {
            if (raw.isBlank()) null else json.decodeFromString(WorldTidesResponse.serializer(), raw)
        } catch (e: SerializationException) {
            throw TideProviderException.InvalidResponse(e.message ?: "JSON illisible")
        } catch (e: IllegalArgumentException) {
            throw TideProviderException.InvalidResponse(e.message ?: "JSON illisible")
        }
        val code = parsed?.status?.takeIf { it != 0 } ?: response.code()
        if (!response.isSuccessful || code != 200) {
            val detail = parsed?.error
            throw when {
                code == 401 || code == 403 || detail?.contains("key", ignoreCase = true) == true ->
                    TideProviderException.Unauthorized(detail)
                code == 402 || detail?.contains("credit", ignoreCase = true) == true ->
                    TideProviderException.QuotaExceeded(detail)
                else -> TideProviderException.Http(code, detail)
            }
        }
        return parsed ?: throw TideProviderException.InvalidResponse("réponse vide")
    }

    private fun WtExtreme.toEvent() = TideEvent(
        time = Instant.ofEpochSecond(dt),
        heightM = height,
        type = if (type.equals("High", ignoreCase = true)) TideType.HIGH else TideType.LOW,
    )

    companion object {
        const val BASE_URL = "https://www.worldtides.info/"
        const val DATUM = "CD"
        const val STEP_SECONDS = 1800

        internal val json = Json { ignoreUnknownKeys = true; isLenient = true }

        fun createApi(baseUrl: String = BASE_URL, client: OkHttpClient = defaultClient()): WorldTidesApi =
            Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .build()
                .create(WorldTidesApi::class.java)

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(40, TimeUnit.SECONDS)
            .build()
    }
}
