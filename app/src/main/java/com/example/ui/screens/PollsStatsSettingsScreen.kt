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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BotCredentialEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.DiscordServerEntity
import com.example.data.local.PermissionProfileEntity
import com.example.data.local.PollEntity
import com.example.data.local.ServerModuleConfigEntity
import com.example.data.local.SuggestionEntity
import com.example.data.model.StudioDashboardSection
import com.example.data.model.StudioJson
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard

/**
 * Dedicated screen for Section 14 (Polls, Custom Announcements & Community Suggestions).
 */
@Composable
fun PollsEngagementScreen(
    bot: BotProjectEntity,
    polls: List<PollEntity>,
    suggestions: List<SuggestionEntity>,
    isBusy: Boolean,
    onCreatePoll: (PollEntity) -> Unit,
    onDeletePoll: (Long) -> Unit,
    onPublishAnnouncement: (String, String, String, String) -> Unit,
    onUpdateSuggestionStatus: (SuggestionEntity, String) -> Unit,
    onDeleteSuggestion: (Long) -> Unit
) {
    var pollChannelId by remember { mutableStateOf("") }
    var pollQuestion by remember { mutableStateOf("") }
    var pollOptionsText by remember { mutableStateOf("Yes,No,Need More Details") }

    var annChannelId by remember { mutableStateOf("") }
    var annTitle by remember { mutableStateOf("") }
    var annBody by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Polls, Announcements & Suggestions",
                subtitle = "Run interactive reaction polls, broadcast styled server announcements, and triage community suggestions."
            )
        }
        item {
            StudioCard {
                Text("Create Live Poll", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = pollQuestion,
                    onValueChange = { pollQuestion = it },
                    label = { Text("Poll Question") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("poll_question_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = pollOptionsText,
                    onValueChange = { pollOptionsText = it },
                    label = { Text("Options (comma-separated, 2–6 choices)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = pollChannelId,
                    onValueChange = { pollChannelId = it },
                    label = { Text("Discord Channel ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        val opts = pollOptionsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        if (pollQuestion.isNotBlank() && opts.size >= 2) {
                            onCreatePoll(
                                PollEntity(
                                    botId = bot.id,
                                    channelId = pollChannelId.trim(),
                                    question = pollQuestion.trim(),
                                    optionsJson = StudioJson.encodeStringList(opts)
                                )
                            )
                            pollQuestion = ""
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("publish_poll_btn")
                ) {
                    Icon(Icons.Rounded.Poll, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Publish Live Poll")
                }
            }
        }

        item {
            StudioCard {
                Text("Custom Announcement Broadcast", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = annChannelId,
                    onValueChange = { annChannelId = it },
                    label = { Text("Announcement Channel ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = annTitle,
                    onValueChange = { annTitle = it },
                    label = { Text("Announcement Headline") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = annBody,
                    onValueChange = { annBody = it },
                    label = { Text("Message Body") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        if (annBody.isNotBlank()) {
                            onPublishAnnouncement(annChannelId.trim(), annTitle.trim(), annBody.trim(), "#5865F2")
                            annTitle = ""
                            annBody = ""
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.Campaign, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Broadcast Announcement Live")
                }
            }
        }

        if (polls.isNotEmpty()) {
            item { Text("Published Polls (${polls.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
            items(polls, key = { it.id }) { p ->
                val opts = remember(p.optionsJson) { StudioJson.decodeStringList(p.optionsJson) }
                StudioCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.question, fontWeight = FontWeight.SemiBold)
                            Text(opts.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeletePoll(p.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete poll", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        item { Text("Community Suggestions (/suggest) (${suggestions.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        if (suggestions.isEmpty()) {
            item {
                StudioCard {
                    Text("Suggestions submitted via /suggest appear here for staff approval.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(suggestions, key = { it.id }) { s ->
                StudioCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.authorUsername, fontWeight = FontWeight.SemiBold)
                        CodePill(s.status)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(s.content, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onUpdateSuggestionStatus(s, "APPROVED") }) { Text("Approve") }
                        OutlinedButton(onClick = { onUpdateSuggestionStatus(s, "DENIED") }) { Text("Deny") }
                        IconButton(onClick = { onDeleteSuggestion(s.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete suggestion", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

/**
 * Dedicated screen for Section 15 (Server Statistics, Member Counters & Per-Server Module Toggles).
 */
@Composable
fun ServerStatsAndModulesScreen(
    bot: BotProjectEntity,
    servers: List<DiscordServerEntity>,
    moduleConfigs: List<ServerModuleConfigEntity>,
    isBusy: Boolean,
    onSyncServers: () -> Unit,
    onToggleModule: (String, StudioDashboardSection, Boolean) -> Unit
) {
    val toggleableModules = remember { StudioDashboardSection.entries.filter { it.toggleablePerServer } }
    val configByGuild = remember(moduleConfigs) { moduleConfigs.associateBy { it.guildId } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Server Statistics & Per-Server Modules",
                subtitle = "Inspect real Discord member counts, channels, and independently enable or disable every module per server.",
                trailing = {
                    OutlinedButton(onClick = onSyncServers, enabled = !isBusy) {
                        Icon(Icons.Rounded.Sync, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync")
                    }
                }
            )
        }
        if (servers.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        "No authorized Discord servers synced yet. Connect your bot token in Setup and tap Sync to pull real member counts, channels, and per-server module controls.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(servers, key = { it.guildId }) { srv ->
                val channels = remember(srv.channelsJson) { StudioJson.decodeChannels(srv.channelsJson) }
                val roles = remember(srv.rolesJson) { StudioJson.decodeRoles(srv.rolesJson) }
                val enabledMap = remember(configByGuild[srv.guildId]) {
                    configByGuild[srv.guildId]?.let { StudioJson.decodeModuleMap(it.enabledModulesJson) }.orEmpty()
                }
                StudioCard {
                    Text(srv.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CodePill("Members: ${srv.memberCount}")
                        CodePill("Channels: ${channels.size}")
                        CodePill("Roles: ${roles.size}")
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Independent Module Controls for ${srv.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    toggleableModules.forEach { mod ->
                        val isOn = enabledMap[mod.key] ?: true
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(mod.title, style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = isOn,
                                onCheckedChange = { onToggleModule(srv.guildId, mod, it) }
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

/**
 * Dedicated screen for Section 18 (Bot Settings & Advanced Permission System).
 */
@Composable
fun BotSettingsPermissionsScreen(
    bot: BotProjectEntity,
    credential: BotCredentialEntity?,
    permissionProfile: PermissionProfileEntity?,
    isBusy: Boolean,
    onUpdateBot: (BotProjectEntity) -> Unit,
    onSavePermissions: (PermissionProfileEntity) -> Unit,
    onOpenWizard: () -> Unit,
    onSyncSlashCommands: () -> Unit,
    onExportNodeJs: () -> Unit
) {
    val perm = permissionProfile ?: PermissionProfileEntity(botId = bot.id)
    var prefix by remember(bot) { mutableStateOf(bot.commandPrefix) }
    var activityText by remember(bot) { mutableStateOf(bot.activityText) }
    var presenceStatus by remember(bot) { mutableStateOf(bot.presenceStatus) }

    var adminRoles by remember(perm) { mutableStateOf(perm.adminRoleIdsCsv) }
    var modRoles by remember(perm) { mutableStateOf(perm.moderatorRoleIdsCsv) }
    var djRoles by remember(perm) { mutableStateOf(perm.djRoleIdsCsv) }
    var supportRoles by remember(perm) { mutableStateOf(perm.supportRoleIdsCsv) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Bot Settings & Permissions",
                subtitle = "Configure presence, prefix, Keystore credentials, role-based access hierarchy, slash command sync, and Node.js export."
            )
        }
        item {
            StudioCard {
                Text("Bot Presence & Prefix", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = prefix,
                        onValueChange = { prefix = it.take(5) },
                        label = { Text("Prefix") },
                        singleLine = true,
                        modifier = Modifier.weight(0.5f)
                    )
                    OutlinedTextField(
                        value = presenceStatus,
                        onValueChange = { presenceStatus = it },
                        label = { Text("Status (online/idle/dnd)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = activityText,
                    onValueChange = { activityText = it },
                    label = { Text("Activity Status Text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onUpdateBot(
                            bot.copy(
                                commandPrefix = prefix.trim().ifBlank { "!" },
                                activityText = activityText.trim(),
                                presenceStatus = presenceStatus.trim().ifBlank { "online" }
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Bot Profile")
                }
            }
        }

        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Advanced Permission Hierarchy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Actual Discord member permission bitfields are always verified before executing protected commands.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = adminRoles,
                    onValueChange = { adminRoles = it },
                    label = { Text("Administrator Role IDs (CSV)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = modRoles,
                    onValueChange = { modRoles = it },
                    label = { Text("Moderator Role IDs (CSV)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = djRoles,
                    onValueChange = { djRoles = it },
                    label = { Text("Music DJ Role IDs (CSV)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = supportRoles,
                    onValueChange = { supportRoles = it },
                    label = { Text("Ticket Support Staff Role IDs (CSV)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onSavePermissions(
                            perm.copy(
                                botId = bot.id,
                                adminRoleIdsCsv = adminRoles.trim(),
                                moderatorRoleIdsCsv = modRoles.trim(),
                                djRoleIdsCsv = djRoles.trim(),
                                supportRoleIdsCsv = supportRoles.trim()
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_permissions_btn")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Permission Hierarchy")
                }
            }
        }

        item {
            StudioCard {
                Text("Credentials & Deployment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    if (credential != null) "Verified Discord Bot: @${credential.verifiedUsername} (AES-256-GCM Keystore Sealed)"
                    else "No Discord bot token connected yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onOpenWizard, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Bot Wizard")
                    }
                    OutlinedButton(onClick = onSyncSlashCommands, enabled = !isBusy, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync Slash")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onExportNodeJs, enabled = !isBusy, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export Production Node.js / discord.js Bundle")
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

/**
 * Primary Tab 5 ("Settings") Hub: Theme, Account/Vault, VIP Plans, API Keys & Backups,
 * 24/7 Cloud Hosting, Live Console, Connected Servers, and Bot Role Hierarchy.
 */
@Composable
fun StudioSettingsHubScreen(
    activeBot: BotProjectEntity?,
    credential: BotCredentialEntity?,
    isDarkTheme: Boolean,
    activePlanTier: String,
    isBusy: Boolean,
    onToggleDarkTheme: () -> Unit,
    onOpenSection: (StudioDashboardSection) -> Unit,
    onOpenRuntimeConsole: () -> Unit,
    onOpenServers: () -> Unit,
    onOpenWizard: () -> Unit,
    onExportNodeJs: () -> Unit,
    onSignOut: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Studio Settings & Account",
                subtitle = "Manage appearance, VIP hosting plans, scoped SHA-256 API keys, encrypted credentials, and Docker exports."
            )
        }

        item {
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text("Dark Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (isDarkTheme) "Discord Midnight Palette Active" else "Clean Light Studio Palette Active",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = { onToggleDarkTheme() },
                        modifier = Modifier.testTag("settings_dark_theme_switch")
                    )
                }
            }
        }

        item {
            StudioCard {
                Text("Cloud, Account & Developer Access", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onOpenSection(StudioDashboardSection.VIP_MEMBERSHIP) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_vip_btn")
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("VIP ($activePlanTier)")
                    }
                    OutlinedButton(
                        onClick = { onOpenSection(StudioDashboardSection.API_ACCESS) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_api_btn")
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("API & Backups")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onOpenSection(StudioDashboardSection.CLOUD_HOSTING) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_cloud_btn")
                    ) {
                        Icon(Icons.Rounded.Cloud, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("24/7 Cloud")
                    }
                    OutlinedButton(
                        onClick = onOpenRuntimeConsole,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_console_btn")
                    ) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Console")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenServers,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_servers_btn")
                    ) {
                        Icon(Icons.Rounded.Dns, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Servers")
                    }
                    OutlinedButton(
                        onClick = { onOpenSection(StudioDashboardSection.ANALYTICS) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_analytics_btn")
                    ) {
                        Icon(Icons.Rounded.Analytics, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Analytics")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onOpenSection(StudioDashboardSection.AI_BUILDER) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_ai_builder_btn")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("AI Builder")
                    }
                    OutlinedButton(
                        onClick = { onOpenSection(StudioDashboardSection.EXPLORE_TEMPLATES) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_explore_btn")
                    ) {
                        Icon(Icons.Rounded.Explore, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Explore")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onOpenSection(StudioDashboardSection.ADMIN_PANEL) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_admin_panel_btn")
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Safety, Sticky Notes, Admin & Account Deletion")
                }
            }
        }

        item {
            StudioCard {
                Text("Active Bot Security & Deployment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    if (activeBot == null) "No active bot selected yet."
                    else if (credential != null) "${activeBot.name} • @${credential.verifiedUsername} (AES-256-GCM Keystore Sealed)"
                    else "${activeBot.name} • Discord bot token not connected yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenWizard,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Bot Setup Wizard") }
                    OutlinedButton(
                        onClick = { onOpenSection(StudioDashboardSection.BOT_SETTINGS) },
                        enabled = activeBot != null,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Permissions")
                    }
                }
                if (activeBot != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onExportNodeJs,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_export_bundle_btn")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export Docker + Node.js Package (ZIP)")
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_sign_out_btn")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sign Out of Studio Workspace")
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
