package com.fluxdata.tracker.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Relevé incrémental enregistré toutes les 15 minutes par WorkManager.
 * Stocke uniquement le delta consommé sur l'intervalle pour permettre un historique illimité
 * et résister aux redémarrages du téléphone (remise à zéro des compteurs système).
 */
@Entity(
    tableName = "usage_snapshots",
    indices = [
        Index(value = ["timestampMs"]),
        Index(value = ["uid", "timestampMs"]),
        Index(value = ["packageName"])
    ]
)
data class UsageSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val uid: Int,
    val packageName: String,
    val networkType: String, // "WIFI" ou "MOBILE"
    val subId: Int,          // -1 pour Wi-Fi ou global, subscriptionId pour double SIM
    val rxBytes: Long,
    val txBytes: Long,
    val fgBytes: Long,
    val bgBytes: Long
)

@Entity(tableName = "app_info_cache")
data class AppInfoCacheEntity(
    @PrimaryKey val packageName: String,
    val uid: Int,
    val appName: String,
    val isSystem: Boolean,
    val updatedAtMs: Long
)

@Entity(
    tableName = "alert_log",
    indices = [Index(value = ["alertKey"], unique = true)]
)
data class AlertLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alertKey: String,
    val triggeredAtMs: Long
)
