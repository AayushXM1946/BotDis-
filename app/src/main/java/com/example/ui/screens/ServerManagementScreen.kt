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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.data.local.BotCredentialEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.DiscordServerEntity
import com.example.data.model.StudioJson
import com.example.ui.components.BotAvatarView
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.theme.StudioTheme

@Composable
fun ServerManagementScreen(
    bot: BotProjectEntity?,
    credential: BotCredentialEntity?,
    servers: List<DiscordServerEntity>,
    isBusy: Boolean,
    onSyncServers: () -> Unit,
    onUpdateServer: (DiscordServerEntity) -> Unit,
    onOpenWizard: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Connected Discord Servers",
                subtitle = "Only guilds authorized for your connected bot token appear here",
                trailing = {
                    Button(
                        onClick = onSyncServers,
                        enabled = !isBusy && bot != null && credential != null,
                        modifier = Modifier.height(48.dp).testTag("sync_servers_button")
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync")
                    }
                }
            )
        }

        if (bot == null || credential == null) {
            item {
                StudioCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Connect a Discord Bot Token First", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Discord Bot Studio fetches real guilds, channels, and roles directly from Discord API v10. Complete Step 3 and Step 6 in the setup wizard to invite your bot to a server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onOpenWizard, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Open Bot Setup Wizard")
                    }
                }
            }
        } else if (servers.isEmpty()) {
            item {
                StudioCard {
                    Text("No Servers Found Yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Your verified bot @${credential.verifiedUsername ?: bot.name} hasn't joined any Discord servers yet, or hasn't been synced. Use Step 6 of the wizard to generate an OAuth2 invite link, then tap Sync.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(servers, key = { it.guildId }) { srv ->
                ServerConfigCard(
                    server = srv,
                    defaultPrefix = bot.commandPrefix,
                    onUpdateServer = onUpdateServer
                )
            }
        }
    }
}

@Composable
private fun ServerConfigCard(
    server: DiscordServerEntity,
    defaultPrefix: String,
    onUpdateServer: (DiscordServerEntity) -> Unit
) {
    val channels = remember(server.channelsJson) { StudioJson.decodeChannels(server.channelsJson) }
    val roles = remember(server.rolesJson) { StudioJson.decodeRoles(server.rolesJson) }
    var prefixInput by remember(server.prefixOverride) { mutableStateOf(server.prefixOverride ?: "") }

    StudioCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BotAvatarView(avatarUrl = server.iconUrl, botName = server.name, size = 46.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(server.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "ID: ${server.guildId} • ${server.memberCount} members • ${channels.size} channels • ${roles.size} roles",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (channels.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text("Synced Text & Voice Channels", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(channels.take(12)) { ch ->
                    val prefix = if (ch.type == 2 || ch.type == 13) "🔊 " else "#"
                    CodePill("$prefix${ch.name}")
                }
            }
        }

        if (roles.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("Synced Roles", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(roles.take(10)) { role -> CodePill("@${role.name}") }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = StudioTheme.colors.cardBorder)
        Text("Per-Server Modules", style = MaterialTheme.typography.titleSmall)
        ServerModuleRow("Welcome & Auto-Role", server.welcomeModuleEnabled) {
            onUpdateServer(server.copy(welcomeModuleEnabled = it))
        }
        ServerModuleRow("Moderation Shield", server.moderationModuleEnabled) {
            onUpdateServer(server.copy(moderationModuleEnabled = it))
        }
        ServerModuleRow("Automation Workflows", server.automationsModuleEnabled) {
            onUpdateServer(server.copy(automationsModuleEnabled = it))
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = prefixInput,
                onValueChange = { prefixInput = it.take(4) },
                label = { Text("Prefix Override (default: $defaultPrefix)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { onUpdateServer(server.copy(prefixOverride = prefixInput.trim().ifBlank { null })) },
                modifier = Modifier.height(52.dp)
            ) { Text("Save") }
        }
    }
}

@Composable
private fun ServerModuleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
