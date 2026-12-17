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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BotProjectEntity
import com.example.data.local.DiscordServerEntity
import com.example.data.local.ModerationConfigEntity
import com.example.data.local.ModerationWarningEntity
import com.example.data.local.WelcomeConfigEntity
import com.example.data.model.StudioJson
import com.example.ui.components.CodePill
import com.example.ui.components.StudioCard
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.StudioTheme

@Composable
fun WelcomeModerationScreen(
    bot: BotProjectEntity,
    servers: List<DiscordServerEntity>,
    welcomeConfig: WelcomeConfigEntity?,
    moderationConfig: ModerationConfigEntity?,
    warnings: List<ModerationWarningEntity>,
    onUpdateBot: (BotProjectEntity) -> Unit,
    onSaveWelcome: (WelcomeConfigEntity) -> Unit,
    onSaveModeration: (ModerationConfigEntity) -> Unit,
    onExecuteManualAction: (guildId: String, targetUserId: String, action: String, reason: String, timeoutMinutes: Int) -> Unit,
    onSetSlowmode: (channelId: String, seconds: Int) -> Unit = { _, _ -> },
    onSetChannelLocked: (guildId: String, channelId: String, locked: Boolean) -> Unit = { _, _, _ -> },
    onAddWarning: (guildId: String, targetUserId: String, username: String, reason: String) -> Unit,
    onRemoveWarning: (Long) -> Unit,
    initialMode: Int = 0 // 0 = Welcome, 1 = Auto Moderation, 2 = Moderation Desk
) {
    var activeTab by rememberSaveable(initialMode) { mutableIntStateOf(initialMode.coerceIn(0, 2)) }
    val channels = remember(servers) {
        servers.flatMap { StudioJson.decodeChannels(it.channelsJson) }
            .filter { it.type == 0 || it.type == 5 }
    }
    val roles = remember(servers) { servers.flatMap { StudioJson.decodeRoles(it.rolesJson) } }

    // Welcome form state
    var welcomeChannelId by remember(welcomeConfig) { mutableStateOf(welcomeConfig?.channelId ?: "") }
    var welcomeMsg by remember(welcomeConfig) { mutableStateOf(welcomeConfig?.messageTemplate ?: "Welcome {user} to **{server}**!") }
    var welcomeUseEmbed by remember(welcomeConfig) { mutableStateOf(welcomeConfig?.useEmbed ?: true) }
    var welcomeEmbedTitle by remember(welcomeConfig) { mutableStateOf(welcomeConfig?.embedTitle ?: "Welcome Aboard!") }
    var welcomeImageUrl by remember(welcomeConfig) { mutableStateOf(welcomeConfig?.welcomeImageUrl ?: "") }
    var autoRoleId by remember(welcomeConfig) { mutableStateOf(welcomeConfig?.autoRoleId ?: "") }
    var goodbyeEnabled by remember(welcomeConfig) { mutableStateOf(welcomeConfig?.goodbyeEnabled ?: false) }
    var goodbyeMsg by remember(welcomeConfig) { mutableStateOf(welcomeConfig?.goodbyeMessage ?: "{user} has left {server}.") }

    // Moderation form state
    var modLogChannelId by remember(moderationConfig) { mutableStateOf(moderationConfig?.logChannelId ?: "") }
    var antiSpam by remember(moderationConfig) { mutableStateOf(moderationConfig?.antiSpamEnabled ?: false) }
    var maxSpamCount by remember(moderationConfig) { mutableIntStateOf(moderationConfig?.maxMessagesPerFiveSeconds ?: 5) }
    var antiLink by remember(moderationConfig) { mutableStateOf(moderationConfig?.antiLinkEnabled ?: false) }
    var antiInvite by remember(moderationConfig) { mutableStateOf(moderationConfig?.antiInviteEnabled ?: false) }
    var antiRaid by remember(moderationConfig) { mutableStateOf(moderationConfig?.antiRaidEnabled ?: false) }
    var raidThreshold by remember(moderationConfig) { mutableIntStateOf(moderationConfig?.raidJoinThresholdPerMinute ?: 10) }
    var wordFilter by remember(moderationConfig) { mutableStateOf(moderationConfig?.wordFilterEnabled ?: false) }
    var bannedWords by remember(moderationConfig) { mutableStateOf(moderationConfig?.filteredWordsCsv ?: "") }
    var maxMentions by remember(moderationConfig) { mutableIntStateOf(moderationConfig?.maxMentionsPerMessage ?: 0) }
    var antiDuplicate by remember(moderationConfig) { mutableStateOf(moderationConfig?.antiDuplicateEnabled ?: false) }
    var antiCaps by remember(moderationConfig) { mutableStateOf(moderationConfig?.antiCapsEnabled ?: false) }
    var antiEmojiSpam by remember(moderationConfig) { mutableStateOf(moderationConfig?.antiEmojiSpamEnabled ?: false) }
    var minAccountAge by remember(moderationConfig) { mutableIntStateOf(moderationConfig?.minAccountAgeDays ?: 0) }
    var punishmentAction by remember(moderationConfig) { mutableStateOf(moderationConfig?.punishmentAction ?: "DELETE_WARN") }
    var modRoleIds by remember(moderationConfig) { mutableStateOf(moderationConfig?.moderatorRoleIdsCsv ?: "") }
    var warnThreshold by remember(moderationConfig) { mutableIntStateOf(moderationConfig?.warnThresholdForTimeout ?: 3) }

    // Manual destructive & channel moderation state
    var selectedGuildId by remember(servers) { mutableStateOf(servers.firstOrNull()?.guildId ?: "") }
    var channelControlId by remember { mutableStateOf("") }
    var slowmodeSeconds by remember { mutableStateOf("5") }
    var targetUserId by remember { mutableStateOf("") }
    var targetUsername by remember { mutableStateOf("") }
    var actionReason by remember { mutableStateOf("") }
    var timeoutMins by remember { mutableIntStateOf(10) }
    var pendingDestructiveAction by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 3)
                ) {
                    Text("Welcome")
                }
                SegmentedButton(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 3)
                ) {
                    Text("Auto-Mod")
                }
                SegmentedButton(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    shape = SegmentedButtonDefaults.itemShape(2, 3)
                ) {
                    Text("Moderation")
                }
            }
        }

        if (activeTab == 0) {
            item {
                StudioCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Welcome Module", style = MaterialTheme.typography.titleMedium)
                            Text("Runs automatically on GUILD_MEMBER_ADD", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = bot.welcomeEnabled, onCheckedChange = { onUpdateBot(bot.copy(welcomeEnabled = it)) })
                    }
                }
            }

            item {
                StudioCard {
                    Text("Welcome Channel & Auto-Role", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (channels.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(channels.take(12)) { ch ->
                                FilterChip(
                                    selected = welcomeChannelId == ch.id,
                                    onClick = { welcomeChannelId = ch.id },
                                    label = { Text("#${ch.name}") }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    OutlinedTextField(
                        value = welcomeChannelId,
                        onValueChange = { welcomeChannelId = it.filter(Char::isDigit) },
                        label = { Text("Welcome Channel ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (roles.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(roles.take(12)) { role ->
                                FilterChip(
                                    selected = autoRoleId == role.id,
                                    onClick = { autoRoleId = if (autoRoleId == role.id) "" else role.id },
                                    label = { Text("@${role.name}") }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    OutlinedTextField(
                        value = autoRoleId,
                        onValueChange = { autoRoleId = it.filter(Char::isDigit) },
                        label = { Text("Auto-Assign Role ID (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                StudioCard {
                    Text("Welcome Message, Embed & Banner", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Send as Rich Embed", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = welcomeUseEmbed, onCheckedChange = { welcomeUseEmbed = it })
                    }
                    if (welcomeUseEmbed) {
                        OutlinedTextField(
                            value = welcomeEmbedTitle,
                            onValueChange = { welcomeEmbedTitle = it },
                            label = { Text("Welcome Embed Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = welcomeImageUrl,
                            onValueChange = { welcomeImageUrl = it },
                            label = { Text("Welcome Banner Image HTTPS URL (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = welcomeMsg,
                        onValueChange = { welcomeMsg = it },
                        label = { Text("Message Template ({user}, {username}, {server}, {memberCount})") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Send Goodbye Message on Leave", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = goodbyeEnabled, onCheckedChange = { goodbyeEnabled = it })
                    }
                    if (goodbyeEnabled) {
                        OutlinedTextField(
                            value = goodbyeMsg,
                            onValueChange = { goodbyeMsg = it },
                            label = { Text("Goodbye Template") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            onSaveWelcome(
                                WelcomeConfigEntity(
                                    botId = bot.id,
                                    channelId = welcomeChannelId.trim(),
                                    channelName = channels.firstOrNull { it.id == welcomeChannelId }?.name.orEmpty(),
                                    messageTemplate = welcomeMsg,
                                    useEmbed = welcomeUseEmbed,
                                    embedTitle = welcomeEmbedTitle,
                                    welcomeImageUrl = welcomeImageUrl.trim(),
                                    autoRoleId = autoRoleId.trim(),
                                    autoRoleName = roles.firstOrNull { it.id == autoRoleId }?.name.orEmpty(),
                                    goodbyeEnabled = goodbyeEnabled,
                                    goodbyeMessage = goodbyeMsg
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_welcome_button")
                    ) {
                        Text("Save Welcome Settings")
                    }
                }
            }
        } else if (activeTab == 1) {
            item {
                StudioCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Moderation Shield", style = MaterialTheme.typography.titleMedium)
                            Text("Auto-moderation filters + warning escalation", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = bot.moderationEnabled, onCheckedChange = { onUpdateBot(bot.copy(moderationEnabled = it)) })
                    }
                }
            }

            item {
                StudioCard {
                    Text("Automated Protections & Logs", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = modLogChannelId,
                        onValueChange = { modLogChannelId = it.filter(Char::isDigit) },
                        label = { Text("Moderation Log Channel ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ModToggle("Anti-Spam Flood Protection", "Delete & warn rapid message bursts", antiSpam) { antiSpam = it }
                    if (antiSpam) {
                        OutlinedTextField(
                            value = maxSpamCount.toString(),
                            onValueChange = { maxSpamCount = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(2, 20) ?: 5 },
                            label = { Text("Max messages per 5 seconds") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    ModToggle("Anti-Link Filter", "Block unauthorized URLs", antiLink) { antiLink = it }
                    ModToggle("Anti-Invite Filter", "Block external Discord server invites", antiInvite) { antiInvite = it }
                    ModToggle("Duplicate Message Filter", "Block repeated identical messages", antiDuplicate) { antiDuplicate = it }
                    ModToggle("Caps-Lock Spam Filter", "Flag messages with >=75% uppercase letters", antiCaps) { antiCaps = it }
                    ModToggle("Emoji Spam Filter", "Limit excessive emoji floods", antiEmojiSpam) { antiEmojiSpam = it }
                    ModToggle("Anti-Raid Join Monitor", "Alert mod log channel on sudden join spikes", antiRaid) { antiRaid = it }
                    if (antiRaid) {
                        OutlinedTextField(
                            value = raidThreshold.toString(),
                            onValueChange = { raidThreshold = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(3, 100) ?: 10 },
                            label = { Text("Alert threshold (joins per minute)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    ModToggle("Banned Word Filter", "Delete messages matching blocked keywords", wordFilter) { wordFilter = it }
                    if (wordFilter) {
                        OutlinedTextField(
                            value = bannedWords,
                            onValueChange = { bannedWords = it },
                            label = { Text("Filtered words (comma-separated)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = maxMentions.toString(),
                            onValueChange = { maxMentions = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 50) ?: 0 },
                            label = { Text("Max Mentions (0=off)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minAccountAge.toString(),
                            onValueChange = { minAccountAge = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 365) ?: 0 },
                            label = { Text("Min Acct Age (days)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Configured Punishment", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("DELETE_WARN", "TIMEOUT", "KICK", "BAN")) { p ->
                            FilterChip(selected = punishmentAction == p, onClick = { punishmentAction = p }, label = { Text(p) })
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = modRoleIds,
                        onValueChange = { modRoleIds = it },
                        label = { Text("Moderator Role IDs (comma-separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = warnThreshold.toString(),
                        onValueChange = { warnThreshold = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(1, 20) ?: 3 },
                        label = { Text("Auto-timeout warning threshold") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            onSaveModeration(
                                ModerationConfigEntity(
                                    botId = bot.id,
                                    logChannelId = modLogChannelId.trim(),
                                    logChannelName = channels.firstOrNull { it.id == modLogChannelId }?.name.orEmpty(),
                                    antiSpamEnabled = antiSpam,
                                    maxMessagesPerFiveSeconds = maxSpamCount,
                                    antiLinkEnabled = antiLink,
                                    antiInviteEnabled = antiInvite,
                                    antiRaidEnabled = antiRaid,
                                    raidJoinThresholdPerMinute = raidThreshold,
                                    wordFilterEnabled = wordFilter,
                                    filteredWordsCsv = bannedWords.trim(),
                                    maxMentionsPerMessage = maxMentions,
                                    antiDuplicateEnabled = antiDuplicate,
                                    antiCapsEnabled = antiCaps,
                                    antiEmojiSpamEnabled = antiEmojiSpam,
                                    minAccountAgeDays = minAccountAge,
                                    punishmentAction = punishmentAction,
                                    moderatorRoleIdsCsv = modRoleIds.trim(),
                                    warnThresholdForTimeout = warnThreshold
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_moderation_button")
                    ) {
                        Text("Save Moderation Configuration")
                    }
                }
            }

        } else {
            // Live Destructive Moderation Console (with confirmation dialog)
            item {
                StudioCard {
                    Text("Live Moderation Action Desk", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Destructive actions require confirmation and bot Discord permissions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (servers.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(servers) { srv ->
                                FilterChip(
                                    selected = selectedGuildId == srv.guildId,
                                    onClick = { selectedGuildId = srv.guildId },
                                    label = { Text(srv.name) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = targetUserId,
                        onValueChange = { targetUserId = it.filter(Char::isDigit) },
                        label = { Text("Target Discord User ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = targetUsername,
                        onValueChange = { targetUsername = it },
                        label = { Text("Member Display Name (for warning ledger)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = actionReason,
                        onValueChange = { actionReason = it },
                        label = { Text("Audit Log Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = timeoutMins.toString(),
                        onValueChange = { timeoutMins = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(1, 40320) ?: 10 },
                        label = { Text("Timeout Duration (minutes)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (targetUserId.isNotBlank()) {
                                    onAddWarning(selectedGuildId, targetUserId, targetUsername, actionReason)
                                }
                            },
                            enabled = targetUserId.isNotBlank(),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Warn") }
                        OutlinedButton(
                            onClick = { pendingDestructiveAction = "TIMEOUT" },
                            enabled = targetUserId.isNotBlank() && selectedGuildId.isNotBlank(),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Timeout") }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { pendingDestructiveAction = "KICK" },
                            enabled = targetUserId.isNotBlank() && selectedGuildId.isNotBlank(),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Kick") }
                        Button(
                            onClick = { pendingDestructiveAction = "BAN" },
                            enabled = targetUserId.isNotBlank() && selectedGuildId.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Ban") }
                    }
                }
            }

            // Channel Slowmode & Lock / Unlock Controls (#7, #8)
            item {
                StudioCard {
                    Text("Channel Slowmode & Lockdown", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = channelControlId,
                        onValueChange = { channelControlId = it.filter(Char::isDigit) },
                        label = { Text("Discord Channel ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = slowmodeSeconds,
                            onValueChange = { slowmodeSeconds = it.filter(Char::isDigit) },
                            label = { Text("Slowmode (sec)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onSetSlowmode(channelControlId, slowmodeSeconds.toIntOrNull()?.coerceIn(0, 21600) ?: 5)
                            },
                            enabled = channelControlId.isNotBlank(),
                            modifier = Modifier.height(48.dp)
                        ) { Text("Apply") }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSetChannelLocked(selectedGuildId, channelControlId, true) },
                            enabled = selectedGuildId.isNotBlank() && channelControlId.isNotBlank(),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Lock Channel") }
                        OutlinedButton(
                            onClick = { onSetChannelLocked(selectedGuildId, channelControlId, false) },
                            enabled = selectedGuildId.isNotBlank() && channelControlId.isNotBlank(),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Unlock Channel") }
                    }
                }
            }

            // Warning Ledger
            item {
                StudioCard {
                    Text("Warning Ledger (${warnings.size})", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (warnings.isEmpty()) {
                        Text("No warnings recorded for this bot.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        warnings.forEachIndexed { idx, w ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(w.targetUsername, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        CodePill(formatTimestampShort(w.createdAt))
                                    }
                                    Text("${w.reason} — by ${w.moderatorName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onRemoveWarning(w.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove warning")
                                }
                            }
                            if (idx < warnings.lastIndex) HorizontalDivider(color = StudioTheme.colors.cardBorder)
                        }
                    }
                }
            }
        }
    }

    pendingDestructiveAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingDestructiveAction = null },
            title = { Text("Confirm $action Action") },
            text = {
                Text("Are you sure you want to $action Discord user $targetUserId in server $selectedGuildId? Reason: ${actionReason.ifBlank { "No reason provided" }}")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onExecuteManualAction(selectedGuildId, targetUserId, action, actionReason, timeoutMins)
                        pendingDestructiveAction = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Confirm $action") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDestructiveAction = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ModToggle(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
