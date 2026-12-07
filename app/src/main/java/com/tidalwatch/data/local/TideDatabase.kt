package com.tidalwatch.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TideDatasetEntity::class, TideEventEntity::class, TideHeightEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class TideDatabase : RoomDatabase() {
    abstract fun tideDao(): TideDao

    companion object {
        fun create(context: Context): TideDatabase =
            Room.databaseBuilder(context, TideDatabase::class.java, "tides.db")
                // Le cache se reconstruit au prochain téléchargement : aucune donnée utilisateur perdue.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
