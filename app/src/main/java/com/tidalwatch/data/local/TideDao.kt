package com.tidalwatch.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface TideDao {
    @Query("SELECT * FROM tide_datasets WHERE datasetKey = :key")
    suspend fun dataset(key: String): TideDatasetEntity?

    @Query("SELECT * FROM tide_events WHERE datasetKey = :key ORDER BY epochSeconds")
    suspend fun events(key: String): List<TideEventEntity>

    @Query("SELECT * FROM tide_heights WHERE datasetKey = :key ORDER BY epochSeconds")
    suspend fun heights(key: String): List<TideHeightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDataset(d: TideDatasetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(e: List<TideEventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHeights(h: List<TideHeightEntity>)

    @Query("DELETE FROM tide_events WHERE datasetKey = :key")
    suspend fun deleteEvents(key: String)

    @Query("DELETE FROM tide_heights WHERE datasetKey = :key")
    suspend fun deleteHeights(key: String)

    /** Lecture cohérente (une seule transaction) de l'en-tête, des événements et des hauteurs. */
    @Transaction
    suspend fun load(key: String): Triple<TideDatasetEntity, List<TideEventEntity>, List<TideHeightEntity>>? {
        val d = dataset(key) ?: return null
        return Triple(d, events(key), heights(key))
    }

    /** Remplacement atomique : jamais de mélange entre ancienne et nouvelle actualisation. */
    @Transaction
    suspend fun replace(d: TideDatasetEntity, e: List<TideEventEntity>, h: List<TideHeightEntity>) {
        deleteEvents(d.datasetKey)
        deleteHeights(d.datasetKey)
        insertDataset(d)
        insertEvents(e)
        insertHeights(h)
    }
}
