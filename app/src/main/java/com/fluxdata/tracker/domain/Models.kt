package com.fluxdata.tracker.domain

enum class TimePeriod(val label: String) {
    TODAY("Aujourd'hui"),
    WEEK("7 j"),
    MONTH("30 j"),
    BILLING_CYCLE("Cycle"),
    CUSTOM("Perso")
}

enum class NetworkFilter(val label: String) {
    ALL("Tous"),
    MOBILE("Mobile"),
    WIFI("Wi-Fi")
}

enum class SortOption(val label: String) {
    TOTAL("Total"),
    MOBILE("Mobile"),
    WIFI("Wi-Fi"),
    NAME("Nom"),
    LAST_USED("Dernière utilisation"),
    TREND("Évolution")
}

enum class DataUnit(val label: String) {
    AUTO("Auto"),
    MB("Mo"),
    GB("Go")
}

enum class CycleType(val label: String) {
    MONTHLY("Mensuel"),
    WEEKLY("Hebdomadaire"),
    DAILY("Journalier")
}

enum class ThemeMode(val label: String) {
    SYSTEM("Système"),
    LIGHT("Clair"),
    DARK("Sombre")
}

data class UsageTotals(
    val wifiRx: Long = 0L,
    val wifiTx: Long = 0L,
    val mobileRx: Long = 0L,
    val mobileTx: Long = 0L,
    val fgBytes: Long = 0L,
    val bgBytes: Long = 0L
) {
    val wifiTotal: Long get() = wifiRx + wifiTx
    val mobileTotal: Long get() = mobileRx + mobileTx
    val total: Long get() = wifiTotal + mobileTotal
    val rxTotal: Long get() = wifiRx + mobileRx
    val txTotal: Long get() = wifiTx + mobileTx
}

data class PlanSettings(
    val quotaMb: Long = 10_240L, // 10 Go par défaut
    val renewalDay: Int = 1,
    val cycleType: CycleType = CycleType.MONTHLY,
    val alert50Enabled: Boolean = true,
    val alert80Enabled: Boolean = true,
    val alert100Enabled: Boolean = true,
    val perAppDailyAlertMb: Long = 500L,
    val unit: DataUnit = DataUnit.AUTO,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val speedNotificationEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false
) {
    val quotaBytes: Long get() = quotaMb * 1024L * 1024L
}

data class PlanForecast(
    val usedMobileBytes: Long = 0L,
    val quotaBytes: Long = 0L,
    val remainingBytes: Long = 0L,
    val usageFraction: Float = 0f,
    val cycleStartMs: Long = 0L,
    val cycleEndMs: Long = 0L,
    val estimatedExhaustionDateMs: Long? = null,
    val dailyAverageBytes: Long = 0L
)

data class AppUsageRow(
    val uid: Int,
    val packageName: String,
    val appName: String,
    val isSystem: Boolean,
    val wifiBytes: Long,
    val mobileBytes: Long,
    val uploadBytes: Long,
    val downloadBytes: Long,
    val fgBytes: Long,
    val bgBytes: Long,
    val lastUsedMs: Long,
    val sharePercent: Float,
    val trendPercent: Float?
) {
    val totalBytes: Long get() = wifiBytes + mobileBytes
    val backgroundRatio: Float get() = if (totalBytes > 0) bgBytes.toFloat() / totalBytes else 0f
}

data class TimePoint(
    val timestampMs: Long,
    val label: String,
    val wifiBytes: Long,
    val mobileBytes: Long
) {
    val totalBytes: Long get() = wifiBytes + mobileBytes
}

data class HeatmapCell(
    val dayOfWeek: Int, // 0 = Lun .. 6 = Dim
    val hour: Int,      // 0 .. 23
    val bytes: Long
)

data class DashboardUiState(
    val hasUsagePermission: Boolean = false,
    val isRefreshing: Boolean = false,
    val today: UsageTotals = UsageTotals(),
    val week: UsageTotals = UsageTotals(),
    val month: UsageTotals = UsageTotals(),
    val todayTrendPercent: Float? = null,
    val weekTrendPercent: Float? = null,
    val monthTrendPercent: Float? = null,
    val forecast: PlanForecast = PlanForecast(),
    val topBackgroundApps: List<AppUsageRow> = emptyList(),
    val lastSyncMs: Long = 0L,
    val simCount: Int = 1,
    val simLabels: List<String> = emptyList()
)

data class AppsListUiState(
    val items: List<AppUsageRow> = emptyList(),
    val searchQuery: String = "",
    val networkFilter: NetworkFilter = NetworkFilter.ALL,
    val includeSystemApps: Boolean = false,
    val period: TimePeriod = TimePeriod.MONTH,
    val sortOption: SortOption = SortOption.TOTAL,
    val sortAscending: Boolean = false,
    val customStartMs: Long? = null,
    val customEndMs: Long? = null
)

data class AppDetailUiState(
    val app: AppUsageRow? = null,
    val series: List<TimePoint> = emptyList(),
    val peakBytes: Long = 0L,
    val peakLabel: String = "--",
    val period: TimePeriod = TimePeriod.WEEK
)

data class ChartsUiState(
    val period: TimePeriod = TimePeriod.WEEK,
    val customStartMs: Long? = null,
    val customEndMs: Long? = null,
    val totals: UsageTotals = UsageTotals(),
    val series: List<TimePoint> = emptyList(),
    val heatmap: List<HeatmapCell> = emptyList()
)
