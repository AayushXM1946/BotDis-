package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BotProjectEntity
import com.example.data.local.ConfigBackupEntity
import com.example.data.local.HostingPlanEntity
import com.example.data.local.StudioApiKeyEntity
import com.example.data.local.VipSubscriptionEntity
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.formatTimestampShort

/**
 * VIP Membership Plans (#98, Owner-Configurable Prices & Quotas),
 * Scoped SHA-256 API Keys (#99), and Configuration Backups (#90).
 */
@Composable
fun VipMembershipScreen(
    plans: List<HostingPlanEntity>,
    subscription: VipSubscriptionEntity?,
    onSelectPlan: (String) -> Unit,
    onSavePlanConfig: (HostingPlanEntity) -> Unit
) {
    val activeTier = subscription?.planTier ?: "FREE"
    var editingPlan by remember { mutableStateOf<HostingPlanEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "VIP Membership & Hosting Plans",
                subtitle = "Active plan: $activeTier. Every tier uses explicit resource quotas—customize any plan's pricing and CPU/RAM limits below."
            )
        }

        items(plans, key = { it.tierCode }) { plan ->
            val isCurrent = plan.tierCode == activeTier
            StudioCard(
                borderColor = if (isCurrent) MaterialTheme.colorScheme.primary else com.example.ui.theme.StudioTheme.colors.cardBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(plan.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                if (plan.monthlyPriceUsd <= 0.0) "Free Tier" else "$${"%.2f".format(plan.monthlyPriceUsd)} / month",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isCurrent) CodePill("ACTIVE")
                        IconButton(onClick = { editingPlan = plan }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Configure ${plan.displayName}")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "• Bots: up to ${plan.maxBots}\n" +
                        "• Compute: ${plan.cpuMillis / 1000f} vCPU • ${plan.ramMb} MB RAM\n" +
                        "• Storage: ${plan.storageMb} MB • Network: ${plan.networkBandwidthMb} MB/mo\n" +
                        "• API Rate Limit: ${plan.apiDailyLimit} req/day\n" +
                        "• 24/7 Cloud Hosting: ${if (plan.cloud24x7Included) "Included" else "Self-Hosted Agent"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (isCurrent) {
                    OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Current Plan")
                    }
                } else {
                    Button(
                        onClick = { onSelectPlan(plan.tierCode) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("select_plan_${plan.tierCode}")
                    ) {
                        Text("Activate ${plan.displayName}")
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    editingPlan?.let { p ->
        var price by remember(p) { mutableStateOf(p.monthlyPriceUsd.toString()) }
        var ram by remember(p) { mutableStateOf(p.ramMb.toString()) }
        var cpu by remember(p) { mutableStateOf(p.cpuMillis.toString()) }
        var storage by remember(p) { mutableStateOf(p.storageMb.toString()) }
        var botsLimit by remember(p) { mutableStateOf(p.maxBots.toString()) }
        var cloud24x7 by remember(p) { mutableStateOf(p.cloud24x7Included) }

        AlertDialog(
            onDismissRequest = { editingPlan = null },
            title = { Text("Configure ${p.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Monthly Price USD") }, singleLine = true)
                    OutlinedTextField(value = botsLimit, onValueChange = { botsLimit = it.filter(Char::isDigit) }, label = { Text("Max Bots") }, singleLine = true)
                    OutlinedTextField(value = cpu, onValueChange = { cpu = it.filter(Char::isDigit) }, label = { Text("CPU Millis (e.g. 1000 = 1 vCPU)") }, singleLine = true)
                    OutlinedTextField(value = ram, onValueChange = { ram = it.filter(Char::isDigit) }, label = { Text("RAM Limit (MB)") }, singleLine = true)
                    OutlinedTextField(value = storage, onValueChange = { storage = it.filter(Char::isDigit) }, label = { Text("Storage Limit (MB)") }, singleLine = true)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("24/7 Cloud Hosting Included")
                        Switch(checked = cloud24x7, onCheckedChange = { cloud24x7 = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSavePlanConfig(
                        p.copy(
                            monthlyPriceUsd = price.toDoubleOrNull()?.coerceAtLeast(0.0) ?: p.monthlyPriceUsd,
                            maxBots = botsLimit.toIntOrNull()?.coerceIn(1, 500) ?: p.maxBots,
                            cpuMillis = cpu.toIntOrNull()?.coerceIn(100, 16000) ?: p.cpuMillis,
                            ramMb = ram.toIntOrNull()?.coerceIn(128, 65536) ?: p.ramMb,
                            storageMb = storage.toIntOrNull()?.coerceIn(256, 512000) ?: p.storageMb,
                            cloud24x7Included = cloud24x7
                        )
                    )
                    editingPlan = null
                }) { Text("Save Plan") }
            },
            dismissButton = {
                TextButton(onClick = { editingPlan = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ApiAccessAndBackupsScreen(
    bot: BotProjectEntity?,
    apiKeys: List<StudioApiKeyEntity>,
    newlyGeneratedApiKey: String?,
    backups: List<ConfigBackupEntity>,
    onGenerateKey: (label: String, scopesCsv: String, hourlyLimit: Int) -> Unit,
    onDismissGeneratedKey: () -> Unit,
    onRevokeKey: (Long) -> Unit,
    onCreateBackup: (botId: Long, reason: String) -> Unit,
    onDeleteBackup: (Long) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var keyLabel by remember { mutableStateOf("") }
    var keyScopes by remember { mutableStateOf("bots:read,logs:read,hosting:control") }
    var hourlyLimit by remember { mutableStateOf("120") }
    var backupNote by remember { mutableStateOf("") }

    if (newlyGeneratedApiKey != null) {
        AlertDialog(
            onDismissRequest = onDismissGeneratedKey,
            title = { Text("Copy Your API Key Now") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "For security, Discord Bot Studio stores only a SHA-256 hash of this key and will never display the full secret again.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    StudioCard {
                        Text(newlyGeneratedApiKey, style = MaterialTheme.typography.labelLarge)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(newlyGeneratedApiKey))
                    onDismissGeneratedKey()
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy & Close")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "API Access & Config Backups",
                subtitle = "Issue scoped SHA-256 hashed API keys with hourly rate limits and create configuration snapshots."
            )
        }

        item {
            StudioCard {
                Text("Generate Scoped API Key", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = keyLabel,
                    onValueChange = { keyLabel = it },
                    label = { Text("Key Label (e.g. CI Deployer)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("api_key_label_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = keyScopes,
                    onValueChange = { keyScopes = it },
                    label = { Text("Scopes (CSV)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = hourlyLimit,
                    onValueChange = { hourlyLimit = it.filter(Char::isDigit) },
                    label = { Text("Rate Limit (Requests / Hour)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onGenerateKey(
                            keyLabel,
                            keyScopes,
                            hourlyLimit.toIntOrNull()?.coerceIn(10, 50_000) ?: 120
                        )
                        keyLabel = ""
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_api_key_btn")
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create Hashed API Key")
                }
            }
        }

        if (apiKeys.isNotEmpty()) {
            item { Text("Issued API Keys (${apiKeys.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
            items(apiKeys, key = { it.id }) { k ->
                StudioCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(k.label, fontWeight = FontWeight.SemiBold)
                            Text("${k.keyPrefix} • ${k.scopesCsv}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (k.revoked) {
                            CodePill("REVOKED")
                        } else {
                            OutlinedButton(onClick = { onRevokeKey(k.id) }) { Text("Revoke") }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Hourly usage: ${k.usedThisHour} / ${k.hourlyLimit}", style = MaterialTheme.typography.labelSmall)
                    LinearProgressIndicator(
                        progress = { (k.usedThisHour.toFloat() / k.hourlyLimit.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (bot != null) {
            item {
                StudioCard {
                    Text("Bot Configuration Backups (${backups.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = backupNote,
                        onValueChange = { backupNote = it },
                        label = { Text("Backup Snapshot Reason (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onCreateBackup(bot.id, backupNote.ifBlank { "Manual Studio Snapshot" })
                            backupNote = ""
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_backup_snapshot_btn")
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create Config Backup Snapshot")
                    }
                }
            }
            items(backups, key = { it.id }) { b ->
                StudioCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Snapshot #${b.id} — ${b.reason}", fontWeight = FontWeight.SemiBold)
                            Text(formatTimestampShort(b.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteBackup(b.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete backup", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(b.snapshotJson.take(240) + if (b.snapshotJson.length > 240) "…" else "", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
