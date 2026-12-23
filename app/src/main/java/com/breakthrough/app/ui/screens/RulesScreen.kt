package com.breakthrough.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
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
import androidx.compose.ui.unit.dp
import com.breakthrough.app.data.BreakthroughSettings
import com.breakthrough.app.data.UrgentKeywordEntity

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(
    settings: BreakthroughSettings,
    vipCount: Int,
    keywords: List<UrgentKeywordEntity>,
    onToggleVipRule: (Boolean) -> Unit,
    onToggleRepeatCall: (Boolean) -> Unit,
    onUpdateRepeatCallParams: (Int, Int) -> Unit,
    onToggleKeywordRule: (Boolean) -> Unit,
    onAddKeyword: (String) -> Unit,
    onRemoveKeyword: (UrgentKeywordEntity) -> Unit,
    onToggleDigest: (Boolean) -> Unit,
    onOpenVips: () -> Unit
) {
    var newKeyword by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Breakthrough Rules",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Decide what rings through and what waits for your digest.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1. VIP Breakthrough
        item {
            RuleCard(
                title = "VIP Breakthrough",
                subtitle = "Calls & messages from starred contacts always come through ($vipCount VIPs selected).",
                checked = settings.vipRuleEnabled,
                onCheckedChange = onToggleVipRule
            ) {
                OutlinedButton(onClick = onOpenVips) {
                    Text("Manage VIP Contacts")
                }
            }
        }

        // 2. Repeat-Call Breakthrough
        item {
            RuleCard(
                title = "Repeat-Call Breakthrough",
                subtitle = "If the same number calls ${settings.repeatCallCount} times within ${settings.repeatCallWindowMinutes} min, let it ring.",
                checked = settings.repeatCallEnabled,
                onCheckedChange = onToggleRepeatCall
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            onUpdateRepeatCallParams(
                                settings.repeatCallCount,
                                (settings.repeatCallWindowMinutes - 1).coerceAtLeast(1)
                            )
                        }
                    ) { Text("-1m") }
                    Text("${settings.repeatCallWindowMinutes} min window", style = MaterialTheme.typography.labelLarge)
                    OutlinedButton(
                        onClick = {
                            onUpdateRepeatCallParams(
                                settings.repeatCallCount,
                                (settings.repeatCallWindowMinutes + 1).coerceAtMost(15)
                            )
                        }
                    ) { Text("+1m") }
                }
            }
        }

        // 3. Urgent Keyword Breakthrough
        item {
            RuleCard(
                title = "Urgent Keyword Breakthrough",
                subtitle = "Notifications containing these words break through Focus mode immediately.",
                checked = settings.keywordRuleEnabled,
                onCheckedChange = onToggleKeywordRule
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    keywords.forEach { kw ->
                        InputChip(
                            selected = true,
                            onClick = { onRemoveKeyword(kw) },
                            label = { Text(kw.keyword) },
                            trailingIcon = {
                                Icon(Icons.Default.Close, contentDescription = "Remove")
                            }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newKeyword,
                        onValueChange = { newKeyword = it },
                        label = { Text("Add keyword (e.g. delivery)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onAddKeyword(newKeyword)
                            newKeyword = ""
                        }
                    ) {
                        Text("Add")
                    }
                }
            }
        }

        // 4. QuietHours Digest
        item {
            RuleCard(
                title = "QuietHours Notification Digest",
                subtitle = "Silences non-urgent pings during Focus and delivers a grouped summary when Focus ends.",
                checked = settings.digestEnabled,
                onCheckedChange = onToggleDigest
            )
        }
    }
}

@Composable
private fun RuleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    extraContent: (@Composable () -> Unit)? = null
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = checked, onCheckedChange = onCheckedChange)
            }
            if (extraContent != null) {
                Spacer(Modifier.height(12.dp))
                extraContent()
            }
        }
    }
}
