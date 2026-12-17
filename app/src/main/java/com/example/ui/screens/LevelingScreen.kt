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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BotProjectEntity
import com.example.data.local.LevelingConfigEntity
import com.example.data.local.MemberXpEntity
import com.example.data.local.RewardProgressEntity
import com.example.data.model.LevelRewardSpec
import com.example.data.model.StudioJson
import com.example.data.repository.AdvancedModulesRepository
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard

/**
 * Dedicated screen for Leveling & XP System, Role Rewards, Exclusions, Daily/Weekly Streaks, Badges & Leaderboard.
 */
@Composable
fun LevelingScreen(
    bot: BotProjectEntity,
    config: LevelingConfigEntity?,
    leaderboard: List<MemberXpEntity>,
    rewardProgress: List<RewardProgressEntity> = emptyList(),
    onSaveConfig: (LevelingConfigEntity) -> Unit,
    onResetLeaderboard: () -> Unit
) {
    val cfg = config ?: LevelingConfigEntity(botId = bot.id)
    var enabled by remember(cfg) { mutableStateOf(cfg.enabled) }
    var xpMin by remember(cfg) { mutableStateOf(cfg.xpPerMessageMin.toString()) }
    var xpMax by remember(cfg) { mutableStateOf(cfg.xpPerMessageMax.toString()) }
    var cooldown by remember(cfg) { mutableStateOf(cfg.xpCooldownSeconds.toString()) }
    var multiplier by remember(cfg) { mutableStateOf(cfg.xpMultiplier.toString()) }
    var announceLevelUp by remember(cfg) { mutableStateOf(cfg.announceLevelUp) }
    var levelUpChannelId by remember(cfg) { mutableStateOf(cfg.levelUpChannelId) }
    var levelUpMessage by remember(cfg) { mutableStateOf(cfg.levelUpMessage) }
    var excludedChannels by remember(cfg) { mutableStateOf(cfg.excludedChannelIdsCsv) }
    var excludedRoles by remember(cfg) { mutableStateOf(cfg.excludedRoleIdsCsv) }

    val rewards = remember(cfg.levelRewardsJson) {
        mutableStateListOf<LevelRewardSpec>().apply {
            addAll(StudioJson.decodeLevelRewards(cfg.levelRewardsJson))
        }
    }
    var newRewardLevel by remember { mutableStateOf("5") }
    var newRewardRoleId by remember { mutableStateOf("") }
    var newRewardRoleName by remember { mutableStateOf("") }
    var showResetConfirm by remember { mutableStateOf(false) }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Server XP Leaderboard?") },
            text = { Text("This clears all tracked member XP and levels for ${bot.name}. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        onResetLeaderboard()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Reset XP") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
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
                title = "Leveling & XP System",
                subtitle = "Grant XP per Discord message, configure rate multipliers, exclusions, role rewards, and rank cards."
            )
        }

        item {
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable XP Leveling", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Members earn XP automatically while chatting; use /rank and /leaderboard.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it }, modifier = Modifier.testTag("leveling_enabled_switch"))
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = xpMin,
                        onValueChange = { xpMin = it.filter(Char::isDigit) },
                        label = { Text("Min XP") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = xpMax,
                        onValueChange = { xpMax = it.filter(Char::isDigit) },
                        label = { Text("Max XP") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = cooldown,
                        onValueChange = { cooldown = it.filter(Char::isDigit) },
                        label = { Text("Cooldown (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = multiplier,
                        onValueChange = { multiplier = it },
                        label = { Text("XP Multiplier (e.g. 1.5)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = levelUpChannelId,
                        onValueChange = { levelUpChannelId = it },
                        label = { Text("Level-Up Channel ID (opt)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Send Level-Up Notifications", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = announceLevelUp, onCheckedChange = { announceLevelUp = it })
                }
                OutlinedTextField(
                    value = levelUpMessage,
                    onValueChange = { levelUpMessage = it },
                    label = { Text("Level-Up Message ({user}, {level}, {xp})") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = excludedChannels,
                    onValueChange = { excludedChannels = it },
                    label = { Text("Excluded Channel IDs (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = excludedRoles,
                    onValueChange = { excludedRoles = it },
                    label = { Text("Excluded Role IDs (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))
                Text("Level Role Rewards (${rewards.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                rewards.forEachIndexed { index, r ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Level ${r.level} → ${r.roleName.ifBlank { r.roleId }}", style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { rewards.removeAt(index) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove reward", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newRewardLevel,
                        onValueChange = { newRewardLevel = it.filter(Char::isDigit) },
                        label = { Text("Lvl") },
                        singleLine = true,
                        modifier = Modifier.width(68.dp)
                    )
                    OutlinedTextField(
                        value = newRewardRoleId,
                        onValueChange = { newRewardRoleId = it },
                        label = { Text("Role ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newRewardRoleName,
                        onValueChange = { newRewardRoleName = it },
                        label = { Text("Label") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    IconButton(
                        onClick = {
                            val lvl = newRewardLevel.toIntOrNull() ?: 1
                            if (newRewardRoleId.isNotBlank()) {
                                rewards.add(LevelRewardSpec(lvl, newRewardRoleId.trim(), newRewardRoleName.trim()))
                                newRewardRoleId = ""
                                newRewardRoleName = ""
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add level reward", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        onSaveConfig(
                            LevelingConfigEntity(
                                botId = bot.id,
                                enabled = enabled,
                                xpPerMessageMin = xpMin.toIntOrNull()?.coerceAtLeast(1) ?: 15,
                                xpPerMessageMax = xpMax.toIntOrNull()?.coerceAtLeast(1) ?: 25,
                                xpCooldownSeconds = cooldown.toIntOrNull()?.coerceAtLeast(5) ?: 60,
                                xpMultiplier = multiplier.toFloatOrNull()?.coerceIn(0.1f, 10f) ?: 1.0f,
                                announceLevelUp = announceLevelUp,
                                levelUpChannelId = levelUpChannelId.trim(),
                                levelUpMessage = levelUpMessage.trim(),
                                excludedChannelIdsCsv = excludedChannels.trim(),
                                excludedRoleIdsCsv = excludedRoles.trim(),
                                levelRewardsJson = StudioJson.encodeLevelRewards(rewards.toList())
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_leveling_btn")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Leveling Configuration")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Live XP Leaderboard (${leaderboard.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (leaderboard.isNotEmpty()) {
                    OutlinedButton(onClick = { showResetConfirm = true }) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            }
        }

        if (leaderboard.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        "No live XP recorded yet. Once your bot is online in a Discord server with Message Content Intent active, member ranks appear here automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            itemsIndexed(leaderboard, key = { _, m -> "${m.guildId}:${m.userId}" }) { idx, member ->
                val nextXp = AdvancedModulesRepository.xpRequiredForLevel(member.level + 1)
                val progress = (member.xp.toFloat() / nextXp.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("#${idx + 1}  ${member.username}", fontWeight = FontWeight.SemiBold)
                                Text("${member.messageCount} messages tracked", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        CodePill("LVL ${member.level} • ${member.xp} XP")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (rewardProgress.isNotEmpty()) {
            item {
                Text(
                    "Daily/Weekly Streaks & Achievement Badges (${rewardProgress.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(rewardProgress.size, key = { idx -> "rp_${rewardProgress[idx].userId}_${rewardProgress[idx].guildId}" }) { idx ->
                val rp = rewardProgress[idx]
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rp.username, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${rp.coins} coins • Streak: ${rp.streakDays}d • Badges: ${rp.badgesCsv.ifBlank { "None yet" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        CodePill("${rp.streakDays}d")
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
