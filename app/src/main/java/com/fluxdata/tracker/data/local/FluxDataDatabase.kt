package com.fluxdata.tracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UsageSnapshotEntity::class,
        AppInfoCacheEntity::class,
        AlertLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FluxDataDatabase : RoomDatabase() {
    abstract fun usageDao(): UsageDao

    companion object {
        @Volatile
        private var INSTANCE: FluxDataDatabase? = null

        fun getInstance(context: Context): FluxDataDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FluxDataDatabase::class.java,
                    "fluxdata.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
