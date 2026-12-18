package com.tidalwatch.data.local

import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.model.DataSource
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.model.TideEvent
import com.tidalwatch.core.model.TideHeight
import com.tidalwatch.core.model.TideType
import com.tidalwatch.core.repository.TideCache
import java.time.Instant

/** Implémentation Room du cache de prédictions (mode hors ligne). */
class RoomTideCache(private val dao: TideDao) : TideCache {

    override suspend fun load(portId: String, source: DataSource): TideDataSet? {
        val key = key(portId, source)
        val (d, events, heights) = dao.load(key) ?: return null
        // Valeur inconnue (cache d'une autre version) : on traite comme un cache absent, il sera recalculé.
        return try {
            TideDataSet(
                portId = d.portId,
                source = source,
                events = events.map {
                    TideEvent(Instant.ofEpochSecond(it.epochSeconds), it.heightM, TideType.valueOf(it.type), it.coefficient)
                },
                heights = heights.map { TideHeight(Instant.ofEpochSecond(it.epochSeconds), it.heightM) },
                fetchedAt = Instant.ofEpochSecond(d.fetchedAtEpoch),
                sourceStationName = d.sourceStationName,
                datum = d.datum,
                copyright = d.copyright,
            )
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    override suspend fun save(data: TideDataSet) {
        val key = key(data.portId, data.source)
        val port = PortCatalog.byId(data.portId) ?: return // port inconnu : rien à mettre en cache
        dao.replace(
            TideDatasetEntity(
                datasetKey = key,
                portId = port.id,
                portName = port.name,
                latitude = port.latitude,
                longitude = port.longitude,
                timeZone = port.timeZone.id,
                source = data.source.name,
                sourceStationName = data.sourceStationName,
                datum = data.datum,
                copyright = data.copyright,
                fetchedAtEpoch = data.fetchedAt.epochSecond,
            ),
            data.events.map { TideEventEntity(key, it.time.epochSecond, it.heightM, it.type.name, it.coefficient) },
            data.heights.map { TideHeightEntity(key, it.time.epochSecond, it.heightM) },
        )
    }

    private fun key(portId: String, source: DataSource) = "$portId|${source.name}"
}
