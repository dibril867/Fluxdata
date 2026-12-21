package com.fluxdata.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fluxdata.tracker.domain.CycleType
import com.fluxdata.tracker.domain.DataUnit
import com.fluxdata.tracker.domain.PlanSettings
import com.fluxdata.tracker.domain.ThemeMode

@Composable
fun SettingsScreen(
    settings: PlanSettings,
    hasUsagePermission: Boolean,
    onUpdateSettings: ((PlanSettings) -> PlanSettings) -> Unit,
    onOpenUsageSettings: () -> Unit,
    onExportCsv: () -> Unit
) {
    var quotaText by remember(settings.quotaMb) { mutableStateOf(settings.quotaMb.toString()) }
    var renewalDayText by remember(settings.renewalDay) { mutableStateOf(settings.renewalDay.toString()) }
    var appAlertText by remember(settings.perAppDailyAlertMb) { mutableStateOf(settings.perAppDailyAlertMb.toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Paramètres",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Forfait et cycle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                    OutlinedTextField(
                        value = quotaText,
                        onValueChange = { quotaText = it.filter(Char::isDigit) },
                        label = { Text("Taille du forfait (Mo)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = renewalDayText,
                        onValueChange = { renewalDayText = it.filter(Char::isDigit) },
                        label = { Text("Jour de renouvellement (1–28)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CycleType.entries.forEach { cycle ->
                            FilterChip(
                                selected = settings.cycleType == cycle,
                                onClick = { onUpdateSettings { it.copy(cycleType = cycle) } },
                                label = { Text(cycle.label) }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val quota = quotaText.toLongOrNull()?.coerceAtLeast(1L) ?: settings.quotaMb
                            val day = renewalDayText.toIntOrNull()?.coerceIn(1, 28) ?: settings.renewalDay
                            onUpdateSettings { it.copy(quotaMb = quota, renewalDay = day) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Enregistrer le forfait")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Alertes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    SwitchRow("Alerte à 50 % du forfait", settings.alert50Enabled) { v ->
                        onUpdateSettings { it.copy(alert50Enabled = v) }
                    }
                    SwitchRow("Alerte à 80 % du forfait", settings.alert80Enabled) { v ->
                        onUpdateSettings { it.copy(alert80Enabled = v) }
                    }
                    SwitchRow("Alerte à 100 % du forfait", settings.alert100Enabled) { v ->
                        onUpdateSettings { it.copy(alert100Enabled = v) }
                    }
                    OutlinedTextField(
                        value = appAlertText,
                        onValueChange = { appAlertText = it.filter(Char::isDigit) },
                        label = { Text("Seuil quotidien par application (Mo)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedButton(
                        onClick = {
                            val mb = appAlertText.toLongOrNull()?.coerceAtLeast(10L) ?: settings.perAppDailyAlertMb
                            onUpdateSettings { it.copy(perAppDailyAlertMb = mb) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Valider le seuil par app")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Affichage & notification", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    SwitchRow("Vitesse en temps réel (notification)", settings.speedNotificationEnabled) { v ->
                        onUpdateSettings { it.copy(speedNotificationEnabled = v) }
                    }

                    Text("Unités", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DataUnit.entries.forEach { u ->
                            FilterChip(
                                selected = settings.unit == u,
                                onClick = { onUpdateSettings { it.copy(unit = u) } },
                                label = { Text(u.label) }
                            )
                        }
                    }

                    Text("Thème", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.label) }
                            )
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Données & permissions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (hasUsagePermission) "Statistiques d'utilisation : autorisé" else "Statistiques d'utilisation : non autorisé",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = onOpenUsageSettings, modifier = Modifier.fillMaxWidth()) {
                        Text("Gérer l'accès aux statistiques")
                    }
                    Button(onClick = onExportCsv, modifier = Modifier.fillMaxWidth()) {
                        Text("Exporter l'historique en CSV")
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
