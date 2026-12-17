package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ActivityLogEntity
import com.example.data.local.BotCredentialEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.BotTemplateEntity
import com.example.data.local.UserEntity
import com.example.data.model.ReXTerPresets
import com.example.runtime.BotRuntimeSnapshot
import com.example.runtime.RuntimeConnectionStatus
import com.example.ui.components.BotAvatarView
import com.example.ui.components.CodePill
import com.example.ui.components.RuntimeStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatMetricTile
import com.example.ui.components.StudioCard
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.StudioTheme

@Composable
fun DashboardScreen(
    user: UserEntity?,
    bots: List<BotProjectEntity>,
    activeBotId: Long?,
    credentialsByBot: Map<Long, BotCredentialEntity>,
    runtimeStates: Map<Long, BotRuntimeSnapshot>,
    totalServers: Int,
    totalCommandsExecuted: Int,
    recentLogs: List<ActivityLogEntity>,
    onQuickCreateBot: () -> Unit,
    onSelectBot: (Long) -> Unit,
    onOpenWizardForBot: (Long) -> Unit,
    onOpenBuilders: () -> Unit,
    onStartBot: (Long) -> Unit,
    onStopBot: (Long) -> Unit,
    onDeleteBot: (Long) -> Unit,
    onOpenCloudHosting: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onOpenVipPlans: () -> Unit = {},
    exploreTemplates: List<BotTemplateEntity> = emptyList(),
    onOpenAiBuilder: () -> Unit = {},
    onOpenExploreTemplates: () -> Unit = {},
    onUseExploreTemplate: (BotTemplateEntity) -> Unit = {}
) {
    var pendingDeleteBot by remember { mutableStateOf<BotProjectEntity?>(null) }
    val liveOnlineCount = runtimeStates.values.count { it.status == RuntimeConnectionStatus.ONLINE }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 190.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_rexter_hero_1797491900079),
                    contentDescription = "ReXTer Bot Studio banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xEE081018), Color(0xCC0A1624), Color(0x5500FFFF))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Hi, ${user?.displayName ?: "Builder"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF00FFFF)
                    )
                    Text(
                        text = "ReXTer Bot Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Build 90+ Discord commands with Gemini AI, Legal Music, Sapphire AutoMod & live Gateway v10.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD5DAE3),
                        maxLines = 2
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onQuickCreateBot,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_quick_create_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create Bot", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = onOpenAiBuilder,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_open_ai_builder_btn")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI Builder", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Real Collected Statistics Grid (Zero Fabricated Numbers)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatMetricTile(
                        label = "Bot Projects",
                        value = bots.size.toString(),
                        icon = Icons.Rounded.SmartToy,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricTile(
                        label = "Live Online",
                        value = liveOnlineCount.toString(),
                        icon = Icons.Rounded.PowerSettingsNew,
                        accentColor = StudioTheme.colors.online,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatMetricTile(
                        label = "Connected Servers",
                        value = totalServers.toString(),
                        icon = Icons.Rounded.Dns,
                        accentColor = StudioTheme.colors.idle,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricTile(
                        label = "Commands Executed",
                        value = totalCommandsExecuted.toString(),
                        icon = Icons.Rounded.Terminal,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenCloudHosting,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("home_open_cloud_btn")
                    ) {
                        Icon(Icons.Rounded.Cloud, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("24/7 Cloud", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenVipPlans,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("home_open_vip_btn")
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("VIP Plans", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenAnalytics,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("home_open_analytics_btn")
                    ) {
                        Icon(Icons.Rounded.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Analytics", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Explore Templates Strip
        if (exploreTemplates.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Explore Templates",
                        subtitle = "Clone ready Gaming, Music, Study & AI bots in 1 tap",
                        trailing = {
                            TextButton(
                                onClick = onOpenExploreTemplates,
                                modifier = Modifier.testTag("home_explore_all_btn")
                            ) {
                                Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Browse All")
                            }
                        }
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(exploreTemplates.take(6), key = { it.id }) { tpl ->
                            StudioCard(
                                modifier = Modifier.width(248.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    BotAvatarView(
                                        avatarUrl = "${ReXTerPresets.AVATAR_URI_PREFIX}${tpl.avatarPresetId}",
                                        botName = tpl.name,
                                        size = 40.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tpl.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${tpl.style} • ${tpl.usesCount} uses",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = tpl.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { onUseExploreTemplate(tpl) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Use Template")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Bots Section
        item {
            SectionHeader(
                title = "Your Bot Projects",
                subtitle = if (bots.isEmpty()) "Create your first bot with the 7-step setup wizard" else "${bots.size} configured project(s)"
            )
        }

        if (bots.isEmpty()) {
            item {
                StudioCard(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_empty_bot_1797239255475),
                        contentDescription = "Empty bot workspace illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "No Discord Bots Created Yet",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Launch the 7-step creation wizard to configure profile, connect your encrypted Discord bot token, customize 90+ built-in commands, and go live.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onQuickCreateBot,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("empty_state_create_bot_button")
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start 7-Step Bot Wizard")
                    }
                }
            }
        } else {
            items(bots, key = { it.id }) { bot ->
                val cred = credentialsByBot[bot.id]
                val rt = runtimeStates[bot.id] ?: BotRuntimeSnapshot(botId = bot.id)
                val isSelected = bot.id == activeBotId
                val isRunning = rt.status == RuntimeConnectionStatus.ONLINE || rt.status == RuntimeConnectionStatus.CONNECTING

                StudioCard(
                    onClick = { onSelectBot(bot.id) },
                    borderColor = if (isSelected) MaterialTheme.colorScheme.primary else StudioTheme.colors.cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bot_card_${bot.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BotAvatarView(
                            avatarUrl = bot.avatarUri ?: cred?.verifiedAvatarUrl,
                            botName = bot.name,
                            size = 48.dp,
                            statusDotColor = when (rt.status) {
                                RuntimeConnectionStatus.ONLINE -> StudioTheme.colors.online
                                RuntimeConnectionStatus.CONNECTING,
                                RuntimeConnectionStatus.RECONNECTING -> StudioTheme.colors.idle
                                RuntimeConnectionStatus.ERROR -> StudioTheme.colors.dnd
                                RuntimeConnectionStatus.OFFLINE -> StudioTheme.colors.offline
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = bot.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isSelected) {
                                    CodePill("ACTIVE")
                                }
                            }
                            Text(
                                text = cred?.verifiedUsername?.let { "@$it • App ${cred.applicationId}" }
                                    ?: "Discord token not connected yet (Step 3)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        RuntimeStatusBadge(status = rt.status)
                    }

                    if (!rt.lastError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = rt.lastError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isRunning) {
                            FilledTonalButton(
                                onClick = { onStopBot(bot.id) },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("stop_bot_button_${bot.id}")
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Stop")
                            }
                        } else {
                            Button(
                                onClick = {
                                    onSelectBot(bot.id)
                                    onStartBot(bot.id)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("start_bot_button_${bot.id}")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Start")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                onSelectBot(bot.id)
                                onOpenWizardForBot(bot.id)
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("wizard_bot_button_${bot.id}")
                        ) {
                            Text("Setup")
                        }

                        OutlinedButton(
                            onClick = {
                                onSelectBot(bot.id)
                                onOpenBuilders()
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("build_bot_button_${bot.id}")
                        ) {
                            Text("Build")
                        }

                        IconButton(
                            onClick = { pendingDeleteBot = bot },
                            modifier = Modifier.testTag("delete_bot_button_${bot.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete ${bot.name}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        // Recent Real Activity Feed
        item {
            SectionHeader(
                title = "Recent Activity & Audit Log",
                subtitle = "Live recorded events from your studio workspace"
            )
        }

        if (recentLogs.isEmpty()) {
            item {
                StudioCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No activity recorded yet. Create a bot or connect to Discord to stream real events.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(recentLogs.take(8), key = { it.id }) { log ->
                StudioCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CodePill(log.category)
                            Text(
                                text = log.level,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when (log.level) {
                                    "ERROR" -> StudioTheme.colors.dnd
                                    "WARN" -> StudioTheme.colors.idle
                                    "GATEWAY" -> StudioTheme.colors.online
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                        Text(
                            text = formatTimestampShort(log.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = log.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    // Destructive Delete Confirmation Dialog
    pendingDeleteBot?.let { botToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBot = null },
            title = { Text("Delete '${botToDelete.name}'?") },
            text = {
                Text("This permanently stops the live runtime, revokes its encrypted bot token, and deletes all associated commands, automations, and logs.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBot(botToDelete.id)
                        pendingDeleteBot = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete Bot")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBot = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
