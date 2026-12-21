package com.fluxdata.tracker.data.collector

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import com.fluxdata.tracker.data.local.AppInfoCacheEntity

class AppCatalog(private val context: Context) {

    private val pm: PackageManager = context.packageManager

    fun loadInstalledApps(): List<AppInfoCacheEntity> {
        val now = System.currentTimeMillis()
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }
        return apps.map { info ->
            val label = runCatching { pm.getApplicationLabel(info).toString() }
                .getOrDefault(info.packageName)
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            AppInfoCacheEntity(
                packageName = info.packageName,
                uid = info.uid,
                appName = label,
                isSystem = isSystem,
                updatedAtMs = now
            )
        }
    }

    fun getAppNameForUid(uid: Int, cachedByUid: Map<Int, AppInfoCacheEntity>): Pair<String, String> {
        cachedByUid[uid]?.let { return it.packageName to it.appName }
        val special = when (uid) {
            android.app.usage.NetworkStats.Bucket.UID_REMOVED -> "removed" to "Applications supprimées"
            android.app.usage.NetworkStats.Bucket.UID_TETHERING -> "tethering" to "Partage de connexion"
            0 -> "android.kernel" to "Système Android (noyau)"
            1000 -> "android.system" to "Système Android"
            else -> null
        }
        if (special != null) return special

        val pkgs = pm.getPackagesForUid(uid)
        val pkg = pkgs?.firstOrNull() ?: return "uid.$uid" to "UID $uid"
        val label = runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, 0)
            }
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(pkg)
        return pkg to label
    }

    fun getAppIcon(packageName: String): Drawable? {
        return runCatching { pm.getApplicationIcon(packageName) }.getOrNull()
    }
}
