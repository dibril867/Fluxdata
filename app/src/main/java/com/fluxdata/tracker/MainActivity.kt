package com.fluxdata.tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fluxdata.tracker.ui.navigation.FluxDataNavHost
import com.fluxdata.tracker.ui.screens.OnboardingScreen
import com.fluxdata.tracker.ui.theme.FluxDataTheme
import com.fluxdata.tracker.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val dashboard by viewModel.dashboard.collectAsStateWithLifecycle()

            FluxDataTheme(themeMode = settings.themeMode) {
                if (!settings.onboardingCompleted) {
                    OnboardingScreen(
                        hasUsagePermission = dashboard.hasUsagePermission,
                        onOpenUsageSettings = { viewModel.openUsageAccessSettings() },
                        onRefreshPermission = { viewModel.refreshPermissionState() },
                        onContinue = { viewModel.completeOnboarding() }
                    )
                } else {
                    FluxDataNavHost(viewModel = viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissionState()
    }
}
