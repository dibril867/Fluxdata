package com.fluxdata.tracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fluxdata.tracker.domain.DashboardUiState
import com.fluxdata.tracker.domain.DataUnit
import com.fluxdata.tracker.domain.Formatters
import com.fluxdata.tracker.domain.UsageTotals
import com.fluxdata.tracker.ui.components.AppIconImage
import com.fluxdata.tracker.ui.components.CircularPlanGauge
import com.fluxdata.tracker.ui.components.LegendDot
import com.fluxdata.tracker.ui.components.TrendBadge
import com.fluxdata.tracker.ui.theme.MobileBlue
import com.fluxdata.tracker.ui.theme.UploadOrange
import com.fluxdata.tracker.ui.theme.WifiGreen

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    unit: DataUnit,
    onRefresh: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onAppClick: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Tableau de bord",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (state.lastSyncMs > 0L)
                            "Mis à jour : ${Formatters.formatDateTime(state.lastSyncMs)}"
                        else "Aucune collecte enregistrée",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Actualiser")
                }
            }
        }

        if (!state.hasUsagePermission) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = UploadOrange.copy(alpha = 0.14f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = UploadOrange)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Autorisation requise",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Activez l'accès aux statistiques d'utilisation pour mesurer la consommation Wi-Fi et mobile.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(onClick = onOpenUsageSettings) {
                            Text("Activer maintenant")
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Forfait mobile du cycle",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(10.dp))
                    CircularPlanGauge(
                        progress = state.forecast.usageFraction,
                        centerTitle = Formatters.formatBytes(state.forecast.remainingBytes, unit),
                        centerSubtitle = "restant"
                    )
                    Text(
                        text = "${Formatters.formatBytes(state.forecast.usedMobileBytes, unit)} / ${Formatters.formatBytes(state.forecast.quotaBytes, unit)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(6.dp))
                    val forecastText = state.forecast.estimatedExhaustionDateMs?.let {
                        "Épuisement estimé : ${Formatters.formatFullDate(it)}"
                    } ?: "Rythme actuel insuffisant pour estimer une date d'épuisement"
                    Text(
                        text = forecastText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.simLabels.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "SIM détectées (${state.simCount}) : ${state.simLabels.joinToString(" • ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            PeriodSummaryCard("Aujourd'hui", state.today, state.todayTrendPercent, unit)
        }
        item {
            PeriodSummaryCard("7 derniers jours", state.week, state.weekTrendPercent, unit)
        }
        item {
            PeriodSummaryCard("30 derniers jours", state.month, state.monthTrendPercent, unit)
        }

        if (state.topBackgroundApps.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Conseils : apps gourmandes en arrière-plan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            items(state.topBackgroundApps, key = { "bg_${it.packageName}" }) { app ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onAppClick(app.packageName) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconImage(app.packageName, size = 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.appName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Arrière-plan : ${Formatters.formatBytes(app.bgBytes, unit)} (${Formatters.formatPercent(app.backgroundRatio * 100f)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodSummaryCard(
    title: String,
    totals: UsageTotals,
    trendPercent: Float?,
    unit: DataUnit
) {
    val ratioMobile = if (totals.total > 0L) totals.mobileTotal.toFloat() / totals.total.toFloat() else 0f
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                TrendBadge(trendPercent)
            }
            Text(
                text = Formatters.formatBytes(totals.total, unit),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            LinearProgressIndicator(
                progress = { ratioMobile },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = MobileBlue,
                trackColor = WifiGreen
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LegendDot(MobileBlue, "Mobile : ${Formatters.formatBytes(totals.mobileTotal, unit)}")
                LegendDot(WifiGreen, "Wi-Fi : ${Formatters.formatBytes(totals.wifiTotal, unit)}")
            }
        }
    }
}
