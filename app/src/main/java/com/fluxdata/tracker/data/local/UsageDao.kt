package com.fluxdata.tracker.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class NetworkTotalTuple(
    val networkType: String,
    val rxBytes: Long,
    val txBytes: Long,
    val fgBytes: Long,
    val bgBytes: Long
)

data class AppAggregateTuple(
    val uid: Int,
    val packageName: String,
    val wifiRx: Long,
    val wifiTx: Long,
    val mobileRx: Long,
    val mobileTx: Long,
    val fgBytes: Long,
    val bgBytes: Long,
    val lastUsedMs: Long
)

@Dao
interface UsageDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshots(items: List<UsageSnapshotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApps(items: List<AppInfoCacheEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlertLog(log: AlertLogEntity): Long

    @Query("SELECT EXISTS(SELECT 1 FROM alert_log WHERE alertKey = :key)")
    suspend fun hasAlert(key: String): Boolean

    @Query("SELECT MAX(timestampMs) FROM usage_snapshots")
    suspend fun getLastSnapshotTime(): Long?

    @Query(
        """
        SELECT networkType,
               COALESCE(SUM(rxBytes), 0) AS rxBytes,
               COALESCE(SUM(txBytes), 0) AS txBytes,
               COALESCE(SUM(fgBytes), 0) AS fgBytes,
               COALESCE(SUM(bgBytes), 0) AS bgBytes
        FROM usage_snapshots
        WHERE timestampMs >= :startMs AND timestampMs <= :endMs
        GROUP BY networkType
        """
    )
    suspend fun getTotalsByNetwork(startMs: Long, endMs: Long): List<NetworkTotalTuple>

    @Query(
        """
        SELECT COALESCE(SUM(rxBytes + txBytes), 0)
        FROM usage_snapshots
        WHERE networkType = 'MOBILE' AND timestampMs >= :startMs AND timestampMs <= :endMs
        """
    )
    suspend fun getMobileTotal(startMs: Long, endMs: Long): Long

    @Query(
        """
        SELECT uid,
               packageName,
               COALESCE(SUM(CASE WHEN networkType = 'WIFI' THEN rxBytes ELSE 0 END), 0) AS wifiRx,
               COALESCE(SUM(CASE WHEN networkType = 'WIFI' THEN txBytes ELSE 0 END), 0) AS wifiTx,
               COALESCE(SUM(CASE WHEN networkType = 'MOBILE' THEN rxBytes ELSE 0 END), 0) AS mobileRx,
               COALESCE(SUM(CASE WHEN networkType = 'MOBILE' THEN txBytes ELSE 0 END), 0) AS mobileTx,
               COALESCE(SUM(fgBytes), 0) AS fgBytes,
               COALESCE(SUM(bgBytes), 0) AS bgBytes,
               MAX(timestampMs) AS lastUsedMs
        FROM usage_snapshots
        WHERE timestampMs >= :startMs AND timestampMs <= :endMs
        GROUP BY uid, packageName
        """
    )
    suspend fun getPerAppAggregates(startMs: Long, endMs: Long): List<AppAggregateTuple>

    @Query(
        """
        SELECT * FROM usage_snapshots
        WHERE timestampMs >= :startMs AND timestampMs <= :endMs
        ORDER BY timestampMs ASC
        """
    )
    suspend fun getSnapshotsInRange(startMs: Long, endMs: Long): List<UsageSnapshotEntity>

    @Query(
        """
        SELECT * FROM usage_snapshots
        WHERE packageName = :packageName AND timestampMs >= :startMs AND timestampMs <= :endMs
        ORDER BY timestampMs ASC
        """
    )
    suspend fun getAppSnapshots(packageName: String, startMs: Long, endMs: Long): List<UsageSnapshotEntity>

    @Query("SELECT * FROM usage_snapshots ORDER BY timestampMs ASC")
    suspend fun getAllSnapshotsForExport(): List<UsageSnapshotEntity>

    @Query("SELECT * FROM app_info_cache")
    suspend fun getAllCachedApps(): List<AppInfoCacheEntity>

    @Query("SELECT COUNT(*) FROM usage_snapshots")
    fun observeSnapshotCount(): Flow<Int>

    @Query("DELETE FROM usage_snapshots WHERE timestampMs < :olderThanMs")
    suspend fun pruneOldSnapshots(olderThanMs: Long)
}
