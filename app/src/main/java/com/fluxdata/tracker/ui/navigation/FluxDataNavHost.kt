package com.fluxdata.tracker.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fluxdata.tracker.ui.screens.AppDetailScreen
import com.fluxdata.tracker.ui.screens.AppsListScreen
import com.fluxdata.tracker.ui.screens.ChartsScreen
import com.fluxdata.tracker.ui.screens.DashboardScreen
import com.fluxdata.tracker.ui.screens.SettingsScreen
import com.fluxdata.tracker.ui.viewmodel.MainViewModel

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

private val bottomTabs = listOf(
    BottomTab("dashboard", "Accueil", Icons.Default.Dashboard),
    BottomTab("apps", "Apps", Icons.Default.Apps),
    BottomTab("charts", "Graphiques", Icons.Default.InsertChart),
    BottomTab("settings", "Paramètres", Icons.Default.Settings)
)

@Composable
fun FluxDataNavHost(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val dashboard by viewModel.dashboard.collectAsStateWithLifecycle()
    val appsState by viewModel.appsState.collectAsStateWithLifecycle()
    val chartsState by viewModel.chartsState.collectAsStateWithLifecycle()
    val appDetail by viewModel.appDetail.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMsg) {
        if (snackbarMsg != null) {
            snackbarHostState.showSnackbar(snackbarMsg!!)
            viewModel.clearSnackbar()
        }
    }

    val showBottomBar = bottomTabs.any { it.route == currentRoute }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                if (currentRoute != tab.route) {
                                    navController.navigate(tab.route) {
                                        popUpTo("dashboard") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("dashboard") {
                DashboardScreen(
                    state = dashboard,
                    unit = settings.unit,
                    onRefresh = { viewModel.refreshAll(collectFirst = true) },
                    onOpenUsageSettings = { viewModel.openUsageAccessSettings() },
                    onAppClick = { pkg ->
                        navController.navigate("detail/${Uri.encode(pkg)}")
                    }
                )
            }
            composable("apps") {
                AppsListScreen(
                    state = appsState,
                    unit = settings.unit,
                    onSearchChange = viewModel::updateSearch,
                    onNetworkFilterChange = viewModel::updateNetworkFilter,
                    onToggleSystemApps = viewModel::toggleSystemApps,
                    onPeriodChange = viewModel::updateAppsPeriod,
                    onSortSelect = viewModel::updateSort,
                    onAppClick = { pkg ->
                        navController.navigate("detail/${Uri.encode(pkg)}")
                    }
                )
            }
            composable("charts") {
                ChartsScreen(
                    state = chartsState,
                    unit = settings.unit,
                    onPeriodChange = viewModel::updateChartsPeriod
                )
            }
            composable("settings") {
                SettingsScreen(
                    settings = settings,
                    hasUsagePermission = dashboard.hasUsagePermission,
                    onUpdateSettings = viewModel::updateSettings,
                    onOpenUsageSettings = { viewModel.openUsageAccessSettings() },
                    onExportCsv = viewModel::exportCsv
                )
            }
            composable(
                route = "detail/{pkg}",
                arguments = listOf(navArgument("pkg") { type = NavType.StringType })
            ) { entry ->
                val pkg = Uri.decode(entry.arguments?.getString("pkg").orEmpty())
                LaunchedEffect(pkg) {
                    viewModel.loadAppDetail(pkg)
                }
                AppDetailScreen(
                    state = appDetail,
                    unit = settings.unit,
                    onBack = { navController.popBackStack() },
                    onPeriodChange = { p -> viewModel.loadAppDetail(pkg, p) }
                )
            }
        }
    }
}
