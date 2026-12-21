package com.fluxdata.tracker.data.collector

import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fluxdata.tracker.FluxDataApp
import com.fluxdata.tracker.R
import com.fluxdata.tracker.data.local.AlertLogEntity
import com.fluxdata.tracker.data.local.FluxDataDatabase
import com.fluxdata.tracker.data.preferences.UserPreferences
import com.fluxdata.tracker.domain.Formatters
import com.fluxdata.tracker.widget.DataUsageWidgetProvider
import java.util.concurrent.TimeUnit

class UsageCollectionWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val helper = UsageStatsHelper(context)
        if (!helper.hasUsageStatsPermission()) {
            return Result.success()
        }

        val db = FluxDataDatabase.getInstance(context)
        val dao = db.usageDao()
        val prefs = UserPreferences(context)
        val catalog = AppCatalog(context)

        val nowMs = System.currentTimeMillis()
        val currentBootMs = helper.getCurrentBootTimeMs()
        val previousBootMs = prefs.getLastBootTimeMs()
        val rebootDetected = previousBootMs > 0L && kotlin.math.abs(currentBootMs - previousBootMs) > 60_000L

        val lastCollection = prefs.getLastCollectionMs()
        // Au premier lancement, on amorce l'historique sur les 30 derniers jours disponibles côté système
        val startMs = when {
            lastCollection <= 0L -> nowMs - 30L * 24L * 3600_000L
            rebootDetected -> maxOf(lastCollection, currentBootMs)
            else -> lastCollection
        }

        // Rafraîchit le cache des applications installées
        val installedApps = catalog.loadInstalledApps()
        if (installedApps.isNotEmpty()) {
            dao.upsertApps(installedApps)
        }
        val appsByUid = dao.getAllCachedApps().associateBy { it.uid }

        // Collecte des deltas sur l'intervalle
        val snapshots = helper.collectIntervalSnapshots(startMs, nowMs, appsByUid)
        if (snapshots.isNotEmpty()) {
            dao.insertSnapshots(snapshots)
        }

        // Nettoyage optionnel : conserve 12 mois d'historique
        val twelveMonthsAgo = nowMs - 365L * 24L * 3600_000L
        dao.pruneOldSnapshots(twelveMonthsAgo)

        prefs.setLastCollectionMs(nowMs)
        prefs.setLastBootTimeMs(currentBootMs)

        // Vérification des alertes de forfait (50 %, 80 %, 100 %) et par application
        checkAndSendAlerts(context, dao, prefs, nowMs)

        // Mise à jour du widget d'écran d'accueil
        DataUsageWidgetProvider.updateAllWidgets(context)

        return Result.success()
    }

    private suspend fun checkAndSendAlerts(
        context: Context,
        dao: com.fluxdata.tracker.data.local.UsageDao,
        prefs: UserPreferences,
        nowMs: Long
    ) {
        val settings = prefs.getSettings()
        val (cycleStart, _) = Formatters.computeCycleBounds(settings, nowMs)
        val mobileUsed = dao.getMobileTotal(cycleStart, nowMs)
        val quota = settings.quotaBytes.coerceAtLeast(1L)
        val pct = (mobileUsed.toFloat() / quota.toFloat()) * 100f

        val cycleKey = cycleStart.toString()
        if (settings.alert50Enabled && pct >= 50f) {
            triggerOnce(context, dao, "plan_50_$cycleKey", 1050,
                "Forfait mobile à 50 %",
                "Vous avez consommé ${Formatters.formatBytes(mobileUsed, settings.unit)} sur ${Formatters.formatBytes(quota, settings.unit)}."
            )
        }
        if (settings.alert80Enabled && pct >= 80f) {
            triggerOnce(context, dao, "plan_80_$cycleKey", 1080,
                "Forfait mobile à 80 %",
                "Attention : il vous reste ${Formatters.formatBytes((quota - mobileUsed).coerceAtLeast(0L), settings.unit)} sur ce cycle."
            )
        }
        if (settings.alert100Enabled && pct >= 100f) {
            triggerOnce(context, dao, "plan_100_$cycleKey", 1100,
                "Forfait mobile épuisé (100 %)",
                "Vous avez atteint ${Formatters.formatBytes(mobileUsed, settings.unit)} pour un forfait de ${Formatters.formatBytes(quota, settings.unit)}."
            )
        }

        // Alerte quotidienne par application
        val dayStart = Formatters.startOfDay(nowMs)
        val thresholdBytes = settings.perAppDailyAlertMb * 1024L * 1024L
        val appsToday = dao.getPerAppAggregates(dayStart, nowMs)
        val cachedByPkg = dao.getAllCachedApps().associateBy { it.packageName }
        for (app in appsToday) {
            val total = app.wifiRx + app.wifiTx + app.mobileRx + app.mobileTx
            if (total >= thresholdBytes) {
                val appName = cachedByPkg[app.packageName]?.appName ?: app.packageName
                val key = "app_${app.packageName}_$dayStart"
                triggerOnce(
                    context,
                    dao,
                    key,
                    2000 + (app.uid and 0x0FFF),
                    "Alerte conso : $appName",
                    "$appName a déjà consommé ${Formatters.formatBytes(total, settings.unit)} aujourd'hui."
                )
            }
        }
    }

    private suspend fun triggerOnce(
        context: Context,
        dao: com.fluxdata.tracker.data.local.UsageDao,
        key: String,
        notificationId: Int,
        title: String,
        text: String
    ) {
        if (dao.hasAlert(key)) return
        dao.insertAlertLog(AlertLogEntity(alertKey = key, triggeredAtMs = System.currentTimeMillis()))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val notif = NotificationCompat.Builder(context, FluxDataApp.CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_data)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notif)
    }

    companion object {
        const val WORK_NAME = "fluxdata_periodic_collection"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UsageCollectionWorker>(
                15, TimeUnit.MINUTES
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
