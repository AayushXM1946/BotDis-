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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import com.example.data.local.AutoresponderEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.LoggingConfigEntity
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard

/**
 * Dedicated screen for Section 9 (Custom Autoresponder — Sapphire & nQN style).
 */
@Composable
fun AutoresponderScreen(
    bot: BotProjectEntity,
    autoresponders: List<AutoresponderEntity>,
    onSave: (AutoresponderEntity) -> Unit,
    onDelete: (Long) -> Unit
) {
    var triggerText by remember { mutableStateOf("") }
    var matchMode by remember { mutableStateOf("CONTAINS") }
    var responseText by remember { mutableStateOf("") }
    var useEmbed by remember { mutableStateOf(false) }
    var reactionEmoji by remember { mutableStateOf("") }
    var requiredRoleId by remember { mutableStateOf("") }
    var cooldownSec by remember { mutableStateOf("5") }

    val modes = listOf("CONTAINS", "EXACT", "STARTS_WITH", "REGEX")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Custom Autoresponder",
                subtitle = "Match custom keywords, phrases, or regex patterns and respond automatically with text, embeds, or reactions."
            )
        }
        item {
            StudioCard {
                Text("New Autoresponder Trigger", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = triggerText,
                    onValueChange = { triggerText = it },
                    label = { Text("Trigger Phrase or Regex") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ar_trigger_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    modes.forEach { m ->
                        FilterChip(
                            selected = matchMode == m,
                            onClick = { matchMode = m },
                            label = { Text(m.replace("_", " ")) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = responseText,
                    onValueChange = { responseText = it },
                    label = { Text("Bot Response ({user}, {username})") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("ar_response_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reactionEmoji,
                        onValueChange = { reactionEmoji = it },
                        label = { Text("Auto-React Emoji") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = cooldownSec,
                        onValueChange = { cooldownSec = it.filter(Char::isDigit) },
                        label = { Text("Cooldown (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = requiredRoleId,
                    onValueChange = { requiredRoleId = it },
                    label = { Text("Required Role ID (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Send Reply as Styled Embed", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = useEmbed, onCheckedChange = { useEmbed = it })
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (triggerText.isNotBlank() && responseText.isNotBlank()) {
                            onSave(
                                AutoresponderEntity(
                                    botId = bot.id,
                                    triggerText = triggerText.trim(),
                                    matchMode = matchMode,
                                    responseText = responseText.trim(),
                                    useEmbed = useEmbed,
                                    reactionEmoji = reactionEmoji.trim(),
                                    requiredRoleId = requiredRoleId.trim(),
                                    cooldownSeconds = cooldownSec.toIntOrNull() ?: 5
                                )
                            )
                            triggerText = ""
                            responseText = ""
                            reactionEmoji = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_autoresponder_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Autoresponder")
                }
            }
        }
        item {
            Text("Active Autoresponders (${autoresponders.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(autoresponders, key = { it.id }) { ar ->
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            CodePill(ar.matchMode)
                            Text(ar.triggerText, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(ar.responseText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Triggered ${ar.triggerCount} time(s) • Cooldown ${ar.cooldownSeconds}s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = ar.enabled, onCheckedChange = { onSave(ar.copy(enabled = it)) })
                    IconButton(onClick = { onDelete(ar.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete autoresponder", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

/**
 * Dedicated screen for Section 10 (Granular Server Event Logging & Custom Server Rules).
 */
@Composable
fun LoggingScreen(
    bot: BotProjectEntity,
    config: LoggingConfigEntity?,
    isBusy: Boolean,
    onSaveConfig: (LoggingConfigEntity) -> Unit,
    onPublishRulesLive: (String, String) -> Unit
) {
    val cfg = config ?: LoggingConfigEntity(botId = bot.id)
    var defaultChannel by remember(cfg) { mutableStateOf(cfg.defaultLogChannelId) }
    var logEdits by remember(cfg) { mutableStateOf(cfg.logMessageEdits) }
    var logDeletes by remember(cfg) { mutableStateOf(cfg.logMessageDeletes) }
    var logJoins by remember(cfg) { mutableStateOf(cfg.logMemberJoins) }
    var logLeaves by remember(cfg) { mutableStateOf(cfg.logMemberLeaves) }
    var logRoles by remember(cfg) { mutableStateOf(cfg.logRoleChanges) }
    var logNicks by remember(cfg) { mutableStateOf(cfg.logNicknameChanges) }
    var logChannels by remember(cfg) { mutableStateOf(cfg.logChannelChanges) }
    var logVoice by remember(cfg) { mutableStateOf(cfg.logVoiceActivity) }
    var logModeration by remember(cfg) { mutableStateOf(cfg.logModerationActions) }
    var rulesChannel by remember { mutableStateOf("") }
    var rulesText by remember(cfg) { mutableStateOf(cfg.serverRulesText) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Event Logging & Server Rules",
                subtitle = "Stream real Discord message, member, role, nickname, channel, voice, and moderation events to your audit log channel."
            )
        }
        item {
            StudioCard {
                OutlinedTextField(
                    value = defaultChannel,
                    onValueChange = { defaultChannel = it },
                    label = { Text("Audit Log Discord Channel ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("logging_channel_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                LogToggleRow("Message Edits (MESSAGE_UPDATE)", logEdits) { logEdits = it }
                LogToggleRow("Message Deletions (MESSAGE_DELETE)", logDeletes) { logDeletes = it }
                LogToggleRow("Member Joins (GUILD_MEMBER_ADD)", logJoins) { logJoins = it }
                LogToggleRow("Member Leaves (GUILD_MEMBER_REMOVE)", logLeaves) { logLeaves = it }
                LogToggleRow("Role Changes (GUILD_MEMBER_UPDATE)", logRoles) { logRoles = it }
                LogToggleRow("Nickname Changes", logNicks) { logNicks = it }
                LogToggleRow("Channel Create / Update / Delete", logChannels) { logChannels = it }
                LogToggleRow("Voice Channel Activity (VOICE_STATE_UPDATE)", logVoice) { logVoice = it }
                LogToggleRow("Moderation Actions", logModeration) { logModeration = it }

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        onSaveConfig(
                            LoggingConfigEntity(
                                botId = bot.id,
                                defaultLogChannelId = defaultChannel.trim(),
                                logMessageEdits = logEdits,
                                logMessageDeletes = logDeletes,
                                logMemberJoins = logJoins,
                                logMemberLeaves = logLeaves,
                                logRoleChanges = logRoles,
                                logNicknameChanges = logNicks,
                                logChannelChanges = logChannels,
                                logVoiceActivity = logVoice,
                                logModerationActions = logModeration,
                                serverRulesText = rulesText.trim()
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_logging_btn")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Logging Settings")
                }
            }
        }
        item {
            StudioCard {
                Text("Custom Server Rules (/rules)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = rulesText,
                    onValueChange = { rulesText = it },
                    label = { Text("Server Rules Markdown") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = rulesChannel,
                        onValueChange = { rulesChannel = it },
                        label = { Text("Rules Channel ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onPublishRulesLive(rulesChannel.trim().ifBlank { defaultChannel.trim() }, rulesText.trim()) },
                        enabled = !isBusy,
                        modifier = Modifier.height(48.dp).testTag("publish_rules_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Post")
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun LogToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
