package com.breakthrough.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.breakthrough.app.service.PermissionStatus

@Composable
fun PermissionsScreen(
    status: PermissionStatus,
    onOpenDndSettings: () -> Unit,
    onRequestCallScreeningRole: () -> Unit,
    onRequestPhoneAndCallLog: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRequestPostNotifications: () -> Unit,
    onOpenAppDetails: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Permissions & Battery Health",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Everything runs offline on your phone. Grant these once so Breakthrough works reliably.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            PermissionRowCard(
                title = "Do Not Disturb Access",
                description = "Lets Breakthrough turn Focus mode on/off and ring through for VIPs.",
                granted = status.dndAccessGranted,
                buttonLabel = "Open DND Settings",
                onClick = onOpenDndSettings
            )
        }

        item {
            PermissionRowCard(
                title = "Call Screening",
                description = "Detects VIP and repeat callers without needing a heavy background service.",
                granted = status.callScreeningGranted,
                buttonLabel = "Set Call Screener",
                onClick = onRequestCallScreeningRole
            )
        }

        item {
            PermissionRowCard(
                title = "Phone & Call Log (Repeat-Call Fallback)",
                description = "Ensures VIP and repeat-call detection works even on phones that bypass Call Screening.",
                granted = status.phoneStateAndCallLogGranted,
                buttonLabel = "Allow Phone & Call Log",
                onClick = onRequestPhoneAndCallLog
            )
        }

        item {
            PermissionRowCard(
                title = "Notification Listener (QuietHours)",
                description = "Catches urgent OTPs/keywords and groups non-urgent pings into your digest.",
                granted = status.notificationListenerGranted,
                buttonLabel = "Enable Listener",
                onClick = onOpenNotificationListenerSettings
            )
        }

        item {
            PermissionRowCard(
                title = "Unrestricted Battery",
                description = "Prevents Xiaomi, OnePlus, Vivo, and Samsung battery savers from killing rules.",
                granted = status.batteryOptimizationIgnored,
                buttonLabel = "Allow Unrestricted",
                onClick = onOpenBatterySettings
            )
        }

        item {
            PermissionRowCard(
                title = "Digest Notifications",
                description = "Allows Breakthrough to post your QuietHours summary when Focus ends.",
                granted = status.postNotificationsGranted,
                buttonLabel = "Allow Notifications",
                onClick = onRequestPostNotifications
            )
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Phone-Maker Tip (Xiaomi / OnePlus / Vivo)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "If Focus schedules stop firing overnight, open App Info -> Battery -> Unrestricted and enable Autostart if your phone has it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onOpenAppDetails) {
                        Text("Open App Info")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    title: String,
    description: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                AssistChip(
                    onClick = {},
                    label = { Text(if (granted) "Ready" else "Needed") }
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!granted) {
                Spacer(Modifier.height(10.dp))
                Button(onClick = onClick) {
                    Text(buttonLabel)
                }
            }
        }
    }
}
