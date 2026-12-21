package com.fluxdata.tracker.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fluxdata.tracker.data.collector.SpeedMonitorService
import com.fluxdata.tracker.data.repository.UsageRepository
import com.fluxdata.tracker.domain.AppDetailUiState
import com.fluxdata.tracker.domain.AppsListUiState
import com.fluxdata.tracker.domain.ChartsUiState
import com.fluxdata.tracker.domain.DashboardUiState
import com.fluxdata.tracker.domain.NetworkFilter
import com.fluxdata.tracker.domain.PlanSettings
import com.fluxdata.tracker.domain.SortOption
import com.fluxdata.tracker.domain.TimePeriod
import com.fluxdata.tracker.widget.DataUsageWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = UsageRepository(application)

    val settings: StateFlow<PlanSettings> = repo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlanSettings()
    )

    private val _dashboard = MutableStateFlow(DashboardUiState())
    val dashboard: StateFlow<DashboardUiState> = _dashboard.asStateFlow()

    private val _appsState = MutableStateFlow(AppsListUiState())
    val appsState: StateFlow<AppsListUiState> = _appsState.asStateFlow()

    private val _chartsState = MutableStateFlow(ChartsUiState())
    val chartsState: StateFlow<ChartsUiState> = _chartsState.asStateFlow()

    private val _appDetail = MutableStateFlow(AppDetailUiState())
    val appDetail: StateFlow<AppDetailUiState> = _appDetail.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        refreshAll(collectFirst = true)
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun refreshPermissionState() {
        val granted = repo.hasUsagePermission()
        _dashboard.update { it.copy(hasUsagePermission = granted) }
        if (granted) {
            refreshAll(collectFirst = true)
        }
    }

    fun openUsageAccessSettings() {
        repo.helper.openUsageAccessSettings()
    }

    fun refreshAll(collectFirst: Boolean = false) {
        viewModelScope.launch {
            _dashboard.update { it.copy(isRefreshing = true) }
            if (collectFirst && repo.hasUsagePermission()) {
                repo.collectNow()
            }
            _dashboard.value = repo.loadDashboard()
            reloadApps()
            reloadCharts()
            DataUsageWidgetProvider.updateAllWidgets(getApplication())
        }
    }

    fun reloadApps() {
        viewModelScope.launch {
            val s = _appsState.value
            val rows = repo.loadApps(
                period = s.period,
                networkFilter = s.networkFilter,
                includeSystem = s.includeSystemApps,
                query = s.searchQuery,
                sortOption = s.sortOption,
                ascending = s.sortAscending,
                customStartMs = s.customStartMs,
                customEndMs = s.customEndMs
            )
            _appsState.update { it.copy(items = rows) }
        }
    }

    fun updateSearch(query: String) {
        _appsState.update { it.copy(searchQuery = query) }
        reloadApps()
    }

    fun updateNetworkFilter(filter: NetworkFilter) {
        _appsState.update { it.copy(networkFilter = filter) }
        reloadApps()
    }

    fun toggleSystemApps(include: Boolean) {
        _appsState.update { it.copy(includeSystemApps = include) }
        reloadApps()
    }

    fun updateAppsPeriod(period: TimePeriod) {
        _appsState.update { it.copy(period = period) }
        reloadApps()
    }

    fun updateSort(option: SortOption) {
        _appsState.update { current ->
            if (current.sortOption == option) {
                current.copy(sortAscending = !current.sortAscending)
            } else {
                current.copy(sortOption = option, sortAscending = option == SortOption.NAME)
            }
        }
        reloadApps()
    }

    fun updateChartsPeriod(period: TimePeriod, customStart: Long? = null, customEnd: Long? = null) {
        _chartsState.update {
            it.copy(
                period = period,
                customStartMs = customStart ?: it.customStartMs,
                customEndMs = customEnd ?: it.customEndMs
            )
        }
        reloadCharts()
    }

    fun reloadCharts() {
        viewModelScope.launch {
            val c = _chartsState.value
            _chartsState.value = repo.loadCharts(c.period, c.customStartMs, c.customEndMs)
        }
    }

    fun loadAppDetail(packageName: String, period: TimePeriod = TimePeriod.WEEK) {
        viewModelScope.launch {
            _appDetail.value = repo.loadAppDetail(packageName, period)
        }
    }

    fun updateSettings(transform: (PlanSettings) -> PlanSettings) {
        viewModelScope.launch {
            val before = settings.value
            repo.preferences.updateSettings(transform)
            val after = repo.preferences.getSettings()
            if (before.speedNotificationEnabled != after.speedNotificationEnabled) {
                if (after.speedNotificationEnabled) {
                    SpeedMonitorService.start(getApplication())
                } else {
                    SpeedMonitorService.stop(getApplication())
                }
            }
            _dashboard.value = repo.loadDashboard()
            DataUsageWidgetProvider.updateAllWidgets(getApplication())
        }
    }

    fun completeOnboarding() {
        updateSettings { it.copy(onboardingCompleted = true) }
        refreshAll(collectFirst = true)
    }

    fun exportCsv() {
        viewModelScope.launch {
            val res = repo.exportCsv()
            _snackbarMessage.value = res.fold(
                onSuccess = { "Export CSV prêt : $it" },
                onFailure = { "Erreur d'export CSV : ${it.localizedMessage}" }
            )
        }
    }
}
