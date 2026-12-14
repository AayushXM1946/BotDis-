package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ActivityLogEntity
import com.example.data.local.BotCredentialEntity
import com.example.data.local.BotProjectEntity
import com.example.runtime.BotRuntimeSnapshot
import com.example.runtime.RuntimeConnectionStatus
import com.example.ui.components.CodePill
import com.example.ui.components.RuntimeStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudioTheme
import kotlinx.coroutines.delay

private val LOG_FILTERS = listOf("ALL", "GATEWAY", "COMMAND", "AUTOMATION", "MODERATION", "ERROR")

@Composable
fun RuntimeConsoleScreen(
    bot: BotProjectEntity?,
    credential: BotCredentialEntity?,
    runtime: BotRuntimeSnapshot?,
    logs: List<ActivityLogEntity>,
    isBusy: Boolean,
    onStartBot: () -> Unit,
    onStopBot: () -> Unit,
    onRestartBot: () -> Unit,
    onSyncSlashCommands: () -> Unit,
    onExportNodeJs: () -> Unit,
    onClearLogs: () -> Unit,
    onOpenWizard: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf("ALL") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(runtime?.status) {
        while (runtime?.status == RuntimeConnectionStatus.ONLINE) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val filteredLogs = remember(logs, selectedFilter) {
        when (selectedFilter) {
            "ALL" -> logs
            "ERROR" -> logs.filter { it.level == "ERROR" || it.level == "WARN" }
            else -> logs.filter { it.category == selectedFilter || it.level == selectedFilter }
        }
    }

    val uptimeText = remember(runtime?.startedAtMs, nowMs, runtime?.status) {
        val start = runtime?.startedAtMs
        if (runtime?.status == RuntimeConnectionStatus.ONLINE && start != null) {
            val sec = ((nowMs - start) / 1000L).coerceAtLeast(0L)
            "%02d:%02d:%02d".format(sec / 3600, (sec % 3600) / 60, sec % 60)
        } else "00:00:00"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Live Bot Runtime & Deploy",
                subtitle = "On-device Discord Gateway v10 engine + Node.js exporter"
            )
        }

        if (bot == null) {
            item {
                StudioCard {
                    Text("No Bot Project Selected", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Create a bot project first to manage its live runtime and console logs.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onOpenWizard, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Create Bot Project")
                    }
                }
            }
            return@LazyColumn
        }

        // Runtime Control Panel
        item {
            val status = runtime?.status ?: RuntimeConnectionStatus.OFFLINE
            val isRunning = status == RuntimeConnectionStatus.ONLINE || status == RuntimeConnectionStatus.CONNECTING

            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(bot.name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = runtime?.connectedAsTag?.let { "Gateway Identity: @$it" }
                                ?: credential?.verifiedUsername?.let { "Verified App: @$it" }
                                ?: "Discord token not configured",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    RuntimeStatusBadge(status = status)
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CodePill("UPTIME $uptimeText")
                    CodePill("PING ${if ((runtime?.latencyMs ?: 0L) > 0L) "${runtime?.latencyMs}ms" else "--"}")
                    CodePill("GUILDS ${runtime?.liveGuildCount ?: 0}")
                }

                if (!runtime?.lastError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = runtime?.lastError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onStartBot,
                        enabled = !isRunning && credential != null,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("runtime_start_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Start")
                    }
                    OutlinedButton(
                        onClick = onStopBot,
                        enabled = isRunning,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("runtime_stop_button")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Stop")
                    }
                    OutlinedButton(
                        onClick = onRestartBot,
                        enabled = credential != null,
                        modifier = Modifier.height(48.dp).testTag("runtime_restart_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Restart bot", modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSyncSlashCommands,
                    enabled = !isBusy && credential != null,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sync Slash Commands with Discord")
                }
            }
        }

        // Node.js / discord.js Deployment Export Card
        item {
            StudioCard {
                Text("24/7 Cloud Deployment Export", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Export a complete, secret-free Node.js (discord.js v14) + Docker deployment ZIP bundle containing package.json, index.js, config.json, Dockerfile, .env.example, and README.md.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onExportNodeJs,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("runtime_export_bundle_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export Node.js Deployment ZIP")
                }
            }
        }

        // Real-Time Console Logs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Real-Time Console (${filteredLogs.size})", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onClearLogs) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear")
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LOG_FILTERS) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter) }
                    )
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            item {
                StudioCard(containerColor = StudioTheme.colors.codeSurface) {
                    Text(
                        text = "$ waiting for real Gateway & Discord API events...",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredLogs.take(60), key = { it.id }) { log ->
                Surface(
                    color = StudioTheme.colors.codeSurface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "[${log.level}/${log.category}]",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when (log.level) {
                                    "ERROR" -> StudioTheme.colors.dnd
                                    "WARN" -> StudioTheme.colors.idle
                                    "GATEWAY" -> StudioTheme.colors.online
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                            Text(
                                text = formatTimestampShort(log.timestamp),
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = log.message,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
