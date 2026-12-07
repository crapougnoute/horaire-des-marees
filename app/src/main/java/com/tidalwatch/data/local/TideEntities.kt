package com.tidalwatch.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** En-tête d'un jeu de prédictions (un par port et par source). */
@Entity(tableName = "tide_datasets")
data class TideDatasetEntity(
    @PrimaryKey val datasetKey: String,
    val portId: String,
    val portName: String,
    val latitude: Double,
    val longitude: Double,
    val timeZone: String,
    val source: String,
    val sourceStationName: String?,
    val datum: String?,
    val copyright: String?,
    /** Dernière actualisation (epoch s, UTC). */
    val fetchedAtEpoch: Long,
)

@Entity(
    tableName = "tide_events",
    primaryKeys = ["datasetKey", "epochSeconds"],
    indices = [Index("datasetKey")],
)
data class TideEventEntity(
    val datasetKey: String,
    /** Instant UTC (epoch s) : l'heure locale est recalculée à l'affichage avec le fuseau du port. */
    val epochSeconds: Long,
    val heightM: Double,
    val type: String,
    val coefficient: Int?,
)

@Entity(
    tableName = "tide_heights",
    primaryKeys = ["datasetKey", "epochSeconds"],
    indices = [Index("datasetKey")],
)
data class TideHeightEntity(
    val datasetKey: String,
    val epochSeconds: Long,
    val heightM: Double,
)
