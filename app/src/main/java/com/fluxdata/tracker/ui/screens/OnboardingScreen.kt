package com.fluxdata.tracker.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fluxdata.tracker.ui.theme.WifiGreen

@Composable
fun OnboardingScreen(
    hasUsagePermission: Boolean,
    onOpenUsageSettings: () -> Unit,
    onRefreshPermission: () -> Unit,
    onContinue: () -> Unit
) {
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }
    val phoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermission() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Icon(
            imageVector = Icons.Default.DataUsage,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Text(
            text = "Bienvenue sur FluxData",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Suivez votre consommation Wi-Fi et mobile par application, sans jamais envoyer aucune donnée à l'extérieur.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        PermissionExplainCard(
            icon = Icons.Default.Security,
            title = "100 % hors ligne & privé",
            description = "FluxData ne déclare aucune permission INTERNET. Tout votre historique reste stocké localement dans votre téléphone (base Room).",
            actionLabel = null,
            isGranted = true,
            onAction = {}
        )

        PermissionExplainCard(
            icon = Icons.Default.DataUsage,
            title = "Accès aux statistiques d'utilisation",
            description = "Indispensable pour lire la consommation Wi-Fi et mobile de chaque application via NetworkStatsManager.",
            actionLabel = if (hasUsagePermission) "Autorisé" else "Ouvrir les paramètres",
            isGranted = hasUsagePermission,
            onAction = onOpenUsageSettings
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PermissionExplainCard(
                icon = Icons.Default.Notifications,
                title = "Notifications (optionnel)",
                description = "Permet de recevoir les alertes à 50 %, 80 %, 100 % du forfait et d'afficher la vitesse en temps réel.",
                actionLabel = "Autoriser",
                isGranted = false,
                onAction = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            )
        }

        PermissionExplainCard(
            icon = Icons.Default.SimCard,
            title = "État du téléphone (optionnel)",
            description = "Utilisé uniquement pour identifier vos cartes SIM (double SIM) sur les téléphones compatibles.",
            actionLabel = "Autoriser",
            isGranted = false,
            onAction = { phoneLauncher.launch(Manifest.permission.READ_PHONE_STATE) }
        )

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                onRefreshPermission()
                onContinue()
            },
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text(
                text = if (hasUsagePermission) "Commencer" else "Continuer plus tard",
                style = MaterialTheme.typography.titleMedium
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PermissionExplainCard(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String?,
    isGranted: Boolean,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isGranted) Icons.Default.CheckCircle else icon,
                    contentDescription = null,
                    tint = if (isGranted) WifiGreen else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && !isGranted) {
                OutlinedButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}
