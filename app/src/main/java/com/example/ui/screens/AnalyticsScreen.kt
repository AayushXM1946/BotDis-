package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AnalyticsEventEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.CommandUsageCount
import com.example.runtime.BotRuntimeSnapshot
import com.example.runtime.RuntimeConnectionStatus
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatMetricTile
import com.example.ui.components.StudioCard
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.StudioTheme

@Composable
fun AnalyticsScreen(
    bot: BotProjectEntity?,
    runtime: BotRuntimeSnapshot?,
    commandsExecuted: Int,
    activeServersCount: Int,
    activeUsersCount: Int,
    errorCount: Int,
    topCommands: List<CommandUsageCount>,
    recentEvents: List<AnalyticsEventEntity>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Real-Time Bot Analytics",
                subtitle = bot?.let { "Live collected telemetry for ${it.name} — zero fabricated numbers" }
                    ?: "Create or select a bot to view collected analytics"
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatMetricTile(
                        label = "Commands Executed",
                        value = commandsExecuted.toString(),
                        icon = Icons.Rounded.Terminal,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricTile(
                        label = "Active Servers",
                        value = activeServersCount.toString(),
                        icon = Icons.Rounded.Dns,
                        accentColor = StudioTheme.colors.online,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatMetricTile(
                        label = "Active Users Seen",
                        value = activeUsersCount.toString(),
                        icon = Icons.Rounded.Group,
                        accentColor = StudioTheme.colors.idle,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricTile(
                        label = "Recorded Errors",
                        value = errorCount.toString(),
                        icon = Icons.Rounded.ErrorOutline,
                        accentColor = StudioTheme.colors.dnd,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            val uptimeStatus = if (runtime?.status == RuntimeConnectionStatus.ONLINE && runtime.startedAtMs != null) {
                val mins = ((System.currentTimeMillis() - runtime.startedAtMs) / 60_000L).coerceAtLeast(0L)
                "Online (${mins}m active session • ${runtime.latencyMs}ms ping)"
            } else {
                "Offline — Start live runtime to measure real Gateway uptime"
            }
            StudioCard {
                Text("Runtime Health & Uptime", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(uptimeStatus, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Command Usage Bar Chart (Compose Canvas)
        item {
            val barColor = MaterialTheme.colorScheme.primary
            val trackColor = MaterialTheme.colorScheme.surfaceVariant
            StudioCard {
                Text("Command Usage Distribution", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                if (topCommands.isEmpty()) {
                    Text(
                        "No commands executed yet. Connect your bot and invoke /ping or /help in Discord to populate real usage charts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val maxCount = topCommands.maxOf { it.count }.coerceAtLeast(1)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        topCommands.forEach { entry ->
                            val fraction = entry.count.toFloat() / maxCount.toFloat()
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("/${entry.commandName}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    Text("${entry.count} runs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                ) {
                                    drawRoundRect(
                                        color = trackColor,
                                        size = size,
                                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = barColor,
                                        size = Size(size.width * fraction.coerceIn(0.05f, 1f), size.height),
                                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Recent Telemetry Events",
                subtitle = "Exact execution latency & outcomes recorded by the runtime"
            )
        }

        if (recentEvents.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        "No live events recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(recentEvents.take(25), key = { it.id }) { ev ->
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CodePill(ev.eventType)
                            ev.commandName?.let { Text("/$it", style = MaterialTheme.typography.titleSmall) }
                        }
                        Text(formatTimestampShort(ev.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${if (ev.success) "Success" else "Failed"} • Latency: ${ev.latencyMs}ms",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ev.success) StudioTheme.colors.online else StudioTheme.colors.dnd
                    )
                }
            }
        }
    }
}
