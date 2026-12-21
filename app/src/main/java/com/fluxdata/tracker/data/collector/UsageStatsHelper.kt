package com.fluxdata.tracker.data.collector

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.fluxdata.tracker.data.local.AppInfoCacheEntity
import com.fluxdata.tracker.data.local.UsageSnapshotEntity

data class SimInfo(
    val subscriptionId: Int,
    val label: String,
    val subscriberId: String?
)

class UsageStatsHelper(private val context: Context) {

    private val networkStatsManager =
        context.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
    private val appCatalog = AppCatalog(context)

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /**
     * Retourne l'instant approximatif du dernier démarrage (epoch ms).
     * Si cette valeur change, le téléphone a redémarré.
     */
    fun getCurrentBootTimeMs(): Long = System.currentTimeMillis() - SystemClock.elapsedRealtime()

    @SuppressLint("MissingPermission", "HardwareIds")
    fun getActiveSims(): List<SimInfo> {
        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPhoneState) {
            return listOf(SimInfo(subscriptionId = -1, label = "Mobile", subscriberId = null))
        }

        val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
        val activeList = runCatching { subManager?.activeSubscriptionInfoList }.getOrNull()

        if (activeList.isNullOrEmpty()) {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val subId = runCatching {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    @Suppress("DEPRECATION")
                    tm?.subscriberId
                } else null
            }.getOrNull()
            return listOf(SimInfo(subscriptionId = -1, label = "SIM principale", subscriberId = subId))
        }

        return activeList.mapIndexed { idx, info ->
            val carrier = info.carrierName?.toString()?.takeIf { it.isNotBlank() } ?: "SIM ${idx + 1}"
            val subscriberId = runCatching {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    val tm = (context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager)
                        ?.createForSubscriptionId(info.subscriptionId)
                    @Suppress("DEPRECATION")
                    tm?.subscriberId
                } else {
                    // Sur Android 10+, subscriberId est restreint aux apps privilégiées.
                    // NetworkStatsManager accepte null pour agréger le trafic mobile.
                    null
                }
            }.getOrNull()
            SimInfo(
                subscriptionId = info.subscriptionId,
                label = carrier,
                subscriberId = subscriberId
            )
        }
    }

    /**
     * Collecte les deltas sur [startMs, endMs] par application (UID), en séparant
     * Wi-Fi/Mobile, Upload(tx)/Download(rx), et Premier plan/Arrière-plan.
     */
    fun collectIntervalSnapshots(
        startMs: Long,
        endMs: Long,
        cachedAppsByUid: Map<Int, AppInfoCacheEntity>
    ): List<UsageSnapshotEntity> {
        if (!hasUsageStatsPermission() || endMs <= startMs) return emptyList()

        val result = mutableListOf<UsageSnapshotEntity>()

        // 1. Collecte Wi-Fi
        collectForNetwork(
            networkType = ConnectivityManager.TYPE_WIFI,
            networkLabel = "WIFI",
            subscriberId = null,
            subId = -1,
            startMs = startMs,
            endMs = endMs,
            cachedAppsByUid = cachedAppsByUid,
            out = result
        )

        // 2. Collecte Mobile (gère la double SIM lorsque subscriberId est accessible, sinon agrégé)
        val sims = getActiveSims()
        val queriedKeys = mutableSetOf<String>()
        for (sim in sims) {
            val key = sim.subscriberId ?: "GLOBAL_MOBILE"
            if (!queriedKeys.add(key)) continue
            collectForNetwork(
                networkType = ConnectivityManager.TYPE_MOBILE,
                networkLabel = "MOBILE",
                subscriberId = sim.subscriberId,
                subId = sim.subscriptionId,
                startMs = startMs,
                endMs = endMs,
                cachedAppsByUid = cachedAppsByUid,
                out = result
            )
        }

        return result
    }

    private fun collectForNetwork(
        networkType: Int,
        networkLabel: String,
        subscriberId: String?,
        subId: Int,
        startMs: Long,
        endMs: Long,
        cachedAppsByUid: Map<Int, AppInfoCacheEntity>,
        out: MutableList<UsageSnapshotEntity>
    ) {
        data class Acc(var rx: Long = 0L, var tx: Long = 0L, var fg: Long = 0L, var bg: Long = 0L)
        val byUid = mutableMapOf<Int, Acc>()

        val stats = runCatching {
            networkStatsManager.querySummary(networkType, subscriberId, startMs, endMs)
        }.getOrNull() ?: return

        try {
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                val rx = bucket.rxBytes.coerceAtLeast(0L)
                val tx = bucket.txBytes.coerceAtLeast(0L)
                if (rx == 0L && tx == 0L) continue

                val acc = byUid.getOrPut(bucket.uid) { Acc() }
                acc.rx += rx
                acc.tx += tx
                val sum = rx + tx
                when (bucket.state) {
                    NetworkStats.Bucket.STATE_FOREGROUND -> acc.fg += sum
                    else -> acc.bg += sum
                }
            }
        } finally {
            stats.close()
        }

        for ((uid, acc) in byUid) {
            val (pkg, _) = appCatalog.getAppNameForUid(uid, cachedAppsByUid)
            out.add(
                UsageSnapshotEntity(
                    timestampMs = endMs,
                    uid = uid,
                    packageName = pkg,
                    networkType = networkLabel,
                    subId = subId,
                    rxBytes = acc.rx,
                    txBytes = acc.tx,
                    fgBytes = acc.fg,
                    bgBytes = acc.bg
                )
            )
        }
    }
}
