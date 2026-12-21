package com.fluxdata.tracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.fluxdata.tracker.MainActivity
import com.fluxdata.tracker.R
import com.fluxdata.tracker.data.local.FluxDataDatabase
import com.fluxdata.tracker.data.preferences.UserPreferences
import com.fluxdata.tracker.domain.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DataUsageWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                for (id in appWidgetIds) {
                    updateSingleWidget(context, appWidgetManager, id)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        suspend fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, DataUsageWidgetProvider::class.java)
            )
            for (id in ids) {
                updateSingleWidget(context, manager, id)
            }
        }

        private suspend fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val db = FluxDataDatabase.getInstance(context)
            val dao = db.usageDao()
            val prefs = UserPreferences(context)
            val settings = prefs.getSettings()
            val now = System.currentTimeMillis()
            val dayStart = Formatters.startOfDay(now)

            val todayRows = dao.getTotalsByNetwork(dayStart, now)
            val wifi = todayRows.firstOrNull { it.networkType == "WIFI" }?.let { it.rxBytes + it.txBytes } ?: 0L
            val mobile = todayRows.firstOrNull { it.networkType == "MOBILE" }?.let { it.rxBytes + it.txBytes } ?: 0L
            val total = wifi + mobile

            val (cycleStart, _) = Formatters.computeCycleBounds(settings, now)
            val usedCycle = dao.getMobileTotal(cycleStart, now)
            val quota = settings.quotaBytes.coerceAtLeast(1L)
            val remaining = (quota - usedCycle).coerceAtLeast(0L)
            val pct = ((usedCycle.toFloat() / quota.toFloat()) * 100f).toInt().coerceIn(0, 100)

            val views = RemoteViews(context.packageName, R.layout.widget_data_usage)
            views.setTextViewText(R.id.widget_total, Formatters.formatBytes(total, settings.unit))
            views.setTextViewText(
                R.id.widget_breakdown,
                "Mobile : ${Formatters.formatBytes(mobile, settings.unit)} • Wi-Fi : ${Formatters.formatBytes(wifi, settings.unit)}"
            )
            views.setProgressBar(R.id.widget_progress, 100, pct, false)
            views.setTextViewText(
                R.id.widget_remaining,
                "Forfait restant : ${Formatters.formatBytes(remaining, settings.unit)}"
            )

            val intent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
