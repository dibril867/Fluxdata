package com.fluxdata.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fluxdata.tracker.domain.AppDetailUiState
import com.fluxdata.tracker.domain.DataUnit
import com.fluxdata.tracker.domain.Formatters
import com.fluxdata.tracker.domain.TimePeriod
import com.fluxdata.tracker.ui.components.AppIconImage
import com.fluxdata.tracker.ui.components.NetworkDonutChart
import com.fluxdata.tracker.ui.components.UsageLineChart
import com.fluxdata.tracker.ui.theme.BackgroundColor
import com.fluxdata.tracker.ui.theme.DownloadIndigo
import com.fluxdata.tracker.ui.theme.ForegroundColor
import com.fluxdata.tracker.ui.theme.MobileBlue
import com.fluxdata.tracker.ui.theme.UploadOrange
import com.fluxdata.tracker.ui.theme.WifiGreen

@Composable
fun AppDetailScreen(
    state: AppDetailUiState,
    unit: DataUnit,
    onBack: () -> Unit,
    onPeriodChange: (TimePeriod) -> Unit
) {
    val app = state.app

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                }
                if (app != null) {
                    AppIconImage(app.packageName, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(TimePeriod.TODAY, TimePeriod.WEEK, TimePeriod.MONTH).forEach { p ->
                    FilterChip(
                        selected = state.period == p,
                        onClick = { onPeriodChange(p) },
                        label = { Text(p.label) }
                    )
                }
            }
        }

        if (app != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Évolution dans le temps", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        UsageLineChart(series = state.series)
                        Text(
                            text = "Pic de consommation : ${Formatters.formatBytes(state.peakBytes, unit)} (${state.peakLabel})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Répartition Wi-Fi / Mobile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        NetworkDonutChart(
                            entries = listOf(
                                "Mobile" to app.mobileBytes.toFloat(),
                                "Wi-Fi" to app.wifiBytes.toFloat()
                            ),
                            colors = listOf(MobileBlue, WifiGreen),
                            centerText = Formatters.formatBytes(app.totalBytes, unit)
                        )
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricBox(
                        title = "Réception (↓)",
                        value = Formatters.formatBytes(app.downloadBytes, unit),
                        color = DownloadIndigo,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        title = "Envoi (↑)",
                        value = Formatters.formatBytes(app.uploadBytes, unit),
                        color = UploadOrange,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricBox(
                        title = "Premier plan",
                        value = Formatters.formatBytes(app.fgBytes, unit),
                        color = ForegroundColor,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        title = "Arrière-plan",
                        value = Formatters.formatBytes(app.bgBytes, unit),
                        color = BackgroundColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricBox(
    title: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = color)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
