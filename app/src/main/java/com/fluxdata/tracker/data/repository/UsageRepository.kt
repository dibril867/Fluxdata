package com.fluxdata.tracker.data.repository

import android.content.Context
import com.fluxdata.tracker.data.collector.AppCatalog
import com.fluxdata.tracker.data.collector.UsageStatsHelper
import com.fluxdata.tracker.data.export.CsvExporter
import com.fluxdata.tracker.data.local.FluxDataDatabase
import com.fluxdata.tracker.data.local.UsageSnapshotEntity
import com.fluxdata.tracker.data.preferences.UserPreferences
import com.fluxdata.tracker.domain.AppDetailUiState
import com.fluxdata.tracker.domain.AppUsageRow
import com.fluxdata.tracker.domain.ChartsUiState
import com.fluxdata.tracker.domain.DashboardUiState
import com.fluxdata.tracker.domain.Formatters
import com.fluxdata.tracker.domain.HeatmapCell
import com.fluxdata.tracker.domain.NetworkFilter
import com.fluxdata.tracker.domain.PlanForecast
import com.fluxdata.tracker.domain.PlanSettings
import com.fluxdata.tracker.domain.SortOption
import com.fluxdata.tracker.domain.TimePeriod
import com.fluxdata.tracker.domain.TimePoint
import com.fluxdata.tracker.domain.UsageTotals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.Calendar

class UsageRepository(private val context: Context) {

    private val db = FluxDataDatabase.getInstance(context)
    private val dao = db.usageDao()
    val preferences = UserPreferences(context)
    val helper = UsageStatsHelper(context)
    val catalog = AppCatalog(context)
    private val csvExporter = CsvExporter(context, dao)

    val settingsFlow: Flow<PlanSettings> = preferences.settingsFlow

    fun hasUsagePermission(): Boolean = helper.hasUsageStatsPermission()

    suspend fun collectNow() = withContext(Dispatchers.IO) {
        if (!helper.hasUsageStatsPermission()) return@withContext
        val nowMs = System.currentTimeMillis()
        val currentBootMs = helper.getCurrentBootTimeMs()
        val prevBootMs = preferences.getLastBootTimeMs()
        val rebootDetected = prevBootMs > 0L && kotlin.math.abs(currentBootMs - prevBootMs) > 60_000L

        val lastCollection = preferences.getLastCollectionMs()
        val startMs = when {
            lastCollection <= 0L -> nowMs - 30L * 24L * 3600_000L
            rebootDetected -> maxOf(lastCollection, currentBootMs)
            else -> lastCollection
        }

        val apps = catalog.loadInstalledApps()
        if (apps.isNotEmpty()) dao.upsertApps(apps)
        val byUid = dao.getAllCachedApps().associateBy { it.uid }

        val snapshots = helper.collectIntervalSnapshots(startMs, nowMs, byUid)
        if (snapshots.isNotEmpty()) dao.insertSnapshots(snapshots)

        preferences.setLastCollectionMs(nowMs)
        preferences.setLastBootTimeMs(currentBootMs)
    }

    suspend fun loadDashboard(): DashboardUiState = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val settings = preferences.getSettings()
        val hasPerm = helper.hasUsageStatsPermission()
        val sims = helper.getActiveSims()

        val dayStart = Formatters.startOfDay(now)
        val prevDayStart = dayStart - 24L * 3600_000L
        val weekStart = now - 7L * 24L * 3600_000L
        val prevWeekStart = weekStart - 7L * 24L * 3600_000L
        val monthStart = now - 30L * 24L * 3600_000L
        val prevMonthStart = monthStart - 30L * 24L * 3600_000L

        val today = getTotals(dayStart, now)
        val prevDay = getTotals(prevDayStart, dayStart)
        val week = getTotals(weekStart, now)
        val prevWeek = getTotals(prevWeekStart, weekStart)
        val month = getTotals(monthStart, now)
        val prevMonth = getTotals(prevMonthStart, monthStart)

        val (cycleStart, cycleEnd) = Formatters.computeCycleBounds(settings, now)
        val usedMobileCycle = dao.getMobileTotal(cycleStart, now)
        val quota = settings.quotaBytes.coerceAtLeast(1L)
        val elapsedDays = ((now - cycleStart).coerceAtLeast(3600_000L)).toDouble() / (24.0 * 3600_000.0)
        val dailyAvg = (usedMobileCycle / elapsedDays).toLong()
        val remaining = (quota - usedMobileCycle).coerceAtLeast(0L)
        val exhaustionDate = if (dailyAvg > 0L && remaining > 0L) {
            val daysLeft = remaining.toDouble() / dailyAvg.toDouble()
            now + (daysLeft * 24.0 * 3600_000.0).toLong()
        } else null

        val topBg = loadApps(
            period = TimePeriod.WEEK,
            networkFilter = NetworkFilter.ALL,
            includeSystem = false,
            query = "",
            sortOption = SortOption.TOTAL,
            ascending = false,
            customStartMs = null,
            customEndMs = null
        ).sortedByDescending { it.bgBytes }.take(5)

        DashboardUiState(
            hasUsagePermission = hasPerm,
            isRefreshing = false,
            today = today,
            week = week,
            month = month,
            todayTrendPercent = Formatters.computeTrendPercent(today.total, prevDay.total),
            weekTrendPercent = Formatters.computeTrendPercent(week.total, prevWeek.total),
            monthTrendPercent = Formatters.computeTrendPercent(month.total, prevMonth.total),
            forecast = PlanForecast(
                usedMobileBytes = usedMobileCycle,
                quotaBytes = quota,
                remainingBytes = remaining,
                usageFraction = (usedMobileCycle.toFloat() / quota.toFloat()).coerceIn(0f, 1f),
                cycleStartMs = cycleStart,
                cycleEndMs = cycleEnd,
                estimatedExhaustionDateMs = exhaustionDate,
                dailyAverageBytes = dailyAvg
            ),
            topBackgroundApps = topBg,
            lastSyncMs = preferences.getLastCollectionMs(),
            simCount = sims.size,
            simLabels = sims.map { it.label }
        )
    }

    suspend fun loadApps(
        period: TimePeriod,
        networkFilter: NetworkFilter,
        includeSystem: Boolean,
        query: String,
        sortOption: SortOption,
        ascending: Boolean,
        customStartMs: Long?,
        customEndMs: Long?
    ): List<AppUsageRow> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val settings = preferences.getSettings()
        val (start, end) = Formatters.computePeriodBounds(period, settings, customStartMs, customEndMs, now)
        val duration = (end - start).coerceAtLeast(3600_000L)
        val prevAggs = dao.getPerAppAggregates(start - duration, start).associateBy { it.packageName }
        val aggs = dao.getPerAppAggregates(start, end)
        val cached = dao.getAllCachedApps().associateBy { it.packageName }

        val mapped = aggs.mapNotNull { agg ->
            val info = cached[agg.packageName]
            val isSystem = info?.isSystem ?: (agg.uid < 10000)
            if (!includeSystem && isSystem) return@mapNotNull null

            val appName = info?.appName ?: agg.packageName
            if (query.isNotBlank() &&
                !appName.contains(query, ignoreCase = true) &&
                !agg.packageName.contains(query, ignoreCase = true)
            ) return@mapNotNull null

            val wifi = agg.wifiRx + agg.wifiTx
            val mobile = agg.mobileRx + agg.mobileTx
            val relevantTotal = when (networkFilter) {
                NetworkFilter.ALL -> wifi + mobile
                NetworkFilter.WIFI -> wifi
                NetworkFilter.MOBILE -> mobile
            }
            if (relevantTotal <= 0L) return@mapNotNull null

            val prev = prevAggs[agg.packageName]
            val prevTotal = if (prev != null) {
                when (networkFilter) {
                    NetworkFilter.ALL -> prev.wifiRx + prev.wifiTx + prev.mobileRx + prev.mobileTx
                    NetworkFilter.WIFI -> prev.wifiRx + prev.wifiTx
                    NetworkFilter.MOBILE -> prev.mobileRx + prev.mobileTx
                }
            } else 0L

            AppUsageRow(
                uid = agg.uid,
                packageName = agg.packageName,
                appName = appName,
                isSystem = isSystem,
                wifiBytes = wifi,
                mobileBytes = mobile,
                uploadBytes = agg.wifiTx + agg.mobileTx,
                downloadBytes = agg.wifiRx + agg.mobileRx,
                fgBytes = agg.fgBytes,
                bgBytes = agg.bgBytes,
                lastUsedMs = agg.lastUsedMs,
                sharePercent = 0f,
                trendPercent = Formatters.computeTrendPercent(relevantTotal, prevTotal)
            )
        }

        val grandTotal = mapped.sumOf {
            when (networkFilter) {
                NetworkFilter.ALL -> it.totalBytes
                NetworkFilter.WIFI -> it.wifiBytes
                NetworkFilter.MOBILE -> it.mobileBytes
            }
        }.coerceAtLeast(1L)

        val withShare = mapped.map { row ->
            val value = when (networkFilter) {
                NetworkFilter.ALL -> row.totalBytes
                NetworkFilter.WIFI -> row.wifiBytes
                NetworkFilter.MOBILE -> row.mobileBytes
            }
            row.copy(sharePercent = (value.toFloat() / grandTotal.toFloat()) * 100f)
        }

        val comparator: Comparator<AppUsageRow> = when (sortOption) {
            SortOption.TOTAL -> compareBy { it.totalBytes }
            SortOption.MOBILE -> compareBy { it.mobileBytes }
            SortOption.WIFI -> compareBy { it.wifiBytes }
            SortOption.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.appName }
            SortOption.LAST_USED -> compareBy { it.lastUsedMs }
            SortOption.TREND -> compareBy { it.trendPercent ?: -9999f }
        }
        if (ascending) withShare.sortedWith(comparator) else withShare.sortedWith(comparator.reversed())
    }

    suspend fun loadAppDetail(packageName: String, period: TimePeriod): AppDetailUiState =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val settings = preferences.getSettings()
            val (start, end) = Formatters.computePeriodBounds(period, settings, null, null, now)
            val snapshots = dao.getAppSnapshots(packageName, start, end)
            val cached = dao.getAllCachedApps().associateBy { it.packageName }
            val info = cached[packageName]

            var wifiRx = 0L; var wifiTx = 0L; var mobRx = 0L; var mobTx = 0L; var fg = 0L; var bg = 0L
            var lastUsed = 0L
            for (s in snapshots) {
                if (s.networkType == "WIFI") {
                    wifiRx += s.rxBytes; wifiTx += s.txBytes
                } else {
                    mobRx += s.rxBytes; mobTx += s.txBytes
                }
                fg += s.fgBytes
                bg += s.bgBytes
                if (s.timestampMs > lastUsed) lastUsed = s.timestampMs
            }

            val series = buildTimeSeries(snapshots, period, start, end)
            val peak = series.maxByOrNull { it.totalBytes }

            val row = AppUsageRow(
                uid = snapshots.firstOrNull()?.uid ?: info?.uid ?: 0,
                packageName = packageName,
                appName = info?.appName ?: packageName,
                isSystem = info?.isSystem ?: false,
                wifiBytes = wifiRx + wifiTx,
                mobileBytes = mobRx + mobTx,
                uploadBytes = wifiTx + mobTx,
                downloadBytes = wifiRx + mobRx,
                fgBytes = fg,
                bgBytes = bg,
                lastUsedMs = lastUsed,
                sharePercent = 100f,
                trendPercent = null
            )

            AppDetailUiState(
                app = row,
                series = series,
                peakBytes = peak?.totalBytes ?: 0L,
                peakLabel = peak?.label ?: "--",
                period = period
            )
        }

    suspend fun loadCharts(
        period: TimePeriod,
        customStartMs: Long?,
        customEndMs: Long?
    ): ChartsUiState = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val settings = preferences.getSettings()
        val (start, end) = Formatters.computePeriodBounds(period, settings, customStartMs, customEndMs, now)
        val totals = getTotals(start, end)
        val snapshots = dao.getSnapshotsInRange(start, end)
        val series = buildTimeSeries(snapshots, period, start, end)
        val heatmap = buildHeatmap(snapshots)

        ChartsUiState(
            period = period,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            totals = totals,
            series = series,
            heatmap = heatmap
        )
    }

    suspend fun exportCsv(): Result<String> = withContext(Dispatchers.IO) {
        csvExporter.exportHistoryAndShare().map { it.name }
    }

    private suspend fun getTotals(startMs: Long, endMs: Long): UsageTotals {
        val list = dao.getTotalsByNetwork(startMs, endMs)
        var wifiRx = 0L; var wifiTx = 0L; var mobRx = 0L; var mobTx = 0L; var fg = 0L; var bg = 0L
        for (row in list) {
            if (row.networkType == "WIFI") {
                wifiRx += row.rxBytes; wifiTx += row.txBytes
            } else {
                mobRx += row.rxBytes; mobTx += row.txBytes
            }
            fg += row.fgBytes
            bg += row.bgBytes
        }
        return UsageTotals(wifiRx, wifiTx, mobRx, mobTx, fg, bg)
    }

    private fun buildTimeSeries(
        snapshots: List<UsageSnapshotEntity>,
        period: TimePeriod,
        startMs: Long,
        endMs: Long
    ): List<TimePoint> {
        val hourly = period == TimePeriod.TODAY || (endMs - startMs) <= 2L * 24L * 3600_000L
        val bucketMs = if (hourly) 3600_000L else 24L * 3600_000L
        val grouped = sortedMapOf<Long, Pair<Long, Long>>()

        for (s in snapshots) {
            val key = (s.timestampMs / bucketMs) * bucketMs
            val cur = grouped[key] ?: (0L to 0L)
            val sum = s.rxBytes + s.txBytes
            grouped[key] = if (s.networkType == "WIFI") {
                (cur.first + sum) to cur.second
            } else {
                cur.first to (cur.second + sum)
            }
        }

        return grouped.map { (ts, pair) ->
            TimePoint(
                timestampMs = ts,
                label = if (hourly) Formatters.formatHour(ts) else Formatters.formatShortDate(ts),
                wifiBytes = pair.first,
                mobileBytes = pair.second
            )
        }
    }

    private fun buildHeatmap(snapshots: List<UsageSnapshotEntity>): List<HeatmapCell> {
        val matrix = Array(7) { LongArray(24) }
        val cal = Calendar.getInstance()
        for (s in snapshots) {
            cal.timeInMillis = s.timestampMs
            val dow = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                else -> 6
            }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            matrix[dow][hour] += s.rxBytes + s.txBytes
        }
        val out = mutableListOf<HeatmapCell>()
        for (d in 0 until 7) {
            for (h in 0 until 24) {
                out.add(HeatmapCell(d, h, matrix[d][h]))
            }
        }
        return out
    }
}
