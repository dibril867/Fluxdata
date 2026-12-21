package com.fluxdata.tracker.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fluxdata.tracker.domain.ChartsUiState
import com.fluxdata.tracker.domain.DataUnit
import com.fluxdata.tracker.domain.Formatters
import com.fluxdata.tracker.domain.TimePeriod
import com.fluxdata.tracker.ui.components.NetworkDonutChart
import com.fluxdata.tracker.ui.components.StackedWifiMobileBarChart
import com.fluxdata.tracker.ui.components.UsageHeatmap
import com.fluxdata.tracker.ui.components.UsageLineChart
import com.fluxdata.tracker.ui.theme.MobileBlue
import com.fluxdata.tracker.ui.theme.WifiGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartsScreen(
    state: ChartsUiState,
    unit: DataUnit,
    onPeriodChange: (TimePeriod, Long?, Long?) -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val pickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val start = pickerState.selectedStartDateMillis
                    val end = pickerState.selectedEndDateMillis
                    if (start != null && end != null) {
                        onPeriodChange(TimePeriod.CUSTOM, start, end + 86_399_000L)
                    }
                    showDatePicker = false
                }) {
                    Text("Appliquer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Annuler")
                }
            }
        ) {
            DateRangePicker(state = pickerState, modifier = Modifier.weight(1f))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Graphiques",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimePeriod.entries.forEach { p ->
                    FilterChip(
                        selected = state.period == p,
                        onClick = {
                            if (p == TimePeriod.CUSTOM) {
                                showDatePicker = true
                            } else {
                                onPeriodChange(p, null, null)
                            }
                        },
                        label = { Text(p.label) }
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Courbe de consommation", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    UsageLineChart(series = state.series)
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Barres empilées (Mobile + Wi-Fi)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    StackedWifiMobileBarChart(series = state.series)
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Camembert / Donut", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    NetworkDonutChart(
                        entries = listOf(
                            "Mobile" to state.totals.mobileTotal.toFloat(),
                            "Wi-Fi" to state.totals.wifiTotal.toFloat()
                        ),
                        colors = listOf(MobileBlue, WifiGreen),
                        centerText = Formatters.formatBytes(state.totals.total, unit)
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Carte de chaleur (heure × jour)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    UsageHeatmap(cells = state.heatmap)
                }
            }
        }
    }
}
