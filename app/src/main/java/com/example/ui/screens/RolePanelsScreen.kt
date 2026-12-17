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
import androidx.compose.material3.Text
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
import com.example.data.local.DiscordServerEntity
import com.example.data.local.RolePanelEntity
import com.example.data.model.RolePanelItemSpec
import com.example.data.model.StudioJson
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard

/**
 * Dedicated screen for Section 5 (Reaction Roles) and Section 6 (Button & Select-Menu Roles).
 */
@Composable
fun RolePanelsScreen(
    bot: BotProjectEntity,
    servers: List<DiscordServerEntity>,
    panels: List<RolePanelEntity>,
    isReactionMode: Boolean,
    isBusy: Boolean,
    onSavePanel: (RolePanelEntity) -> Unit,
    onDeletePanel: (Long) -> Unit,
    onPublishLive: (RolePanelEntity) -> Unit
) {
    val filteredPanels = remember(panels, isReactionMode) {
        if (isReactionMode) panels.filter { it.panelType == "REACTION" }
        else panels.filter { it.panelType == "BUTTON" || it.panelType == "SELECT" }
    }

    var editingId by remember(isReactionMode) { mutableStateOf(0L) }
    var panelType by remember(isReactionMode) { mutableStateOf(if (isReactionMode) "REACTION" else "BUTTON") }
    var title by remember(isReactionMode) { mutableStateOf(if (isReactionMode) "Choose Your Roles" else "Interactive Role Menu") }
    var description by remember(isReactionMode) { mutableStateOf("Tap an option below to assign or remove your server roles automatically.") }
    var channelId by remember { mutableStateOf("") }
    var colorHex by remember { mutableStateOf("#5865F2") }
    val itemsList = remember(isReactionMode) { mutableStateListOf<RolePanelItemSpec>() }

    var newEmoji by remember { mutableStateOf("🎮") }
    var newLabel by remember { mutableStateOf("") }
    var newRoleId by remember { mutableStateOf("") }
    var newRoleName by remember { mutableStateOf("") }

    val availableChannels = remember(servers) {
        servers.flatMap { srv ->
            StudioJson.decodeChannels(srv.channelsJson)
                .filter { it.type == 0 || it.type == 5 }
                .map { srv.guildId to it }
        }
    }
    val availableRoles = remember(servers) {
        servers.flatMap { srv -> StudioJson.decodeRoles(srv.rolesJson) }
    }

    fun buildEntity(): RolePanelEntity {
        val guildId = availableChannels.firstOrNull { it.second.id == channelId.trim() }?.first.orEmpty()
        return RolePanelEntity(
            id = editingId,
            botId = bot.id,
            guildId = guildId,
            channelId = channelId.trim(),
            panelType = panelType,
            title = title.trim().ifBlank { "Role Panel" },
            description = description.trim(),
            colorHex = colorHex.trim().ifBlank { "#5865F2" },
            itemsJson = StudioJson.encodeRolePanelItems(itemsList.toList())
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = if (isReactionMode) "Reaction Roles" else "Button & Select-Menu Roles",
                subtitle = if (isReactionMode) {
                    "Members react with emojis on a Discord embed to receive or remove roles automatically."
                } else {
                    "Create interactive Discord button panels or dropdown select menus for self-assignable roles."
                }
            )
        }

        item {
            StudioCard {
                Text(
                    if (editingId == 0L) "Create Role Panel" else "Edit Role Panel #$editingId",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (!isReactionMode) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = panelType == "BUTTON",
                            onClick = { panelType = "BUTTON" },
                            label = { Text("Button Roles") }
                        )
                        FilterChip(
                            selected = panelType == "SELECT",
                            onClick = { panelType = "SELECT" },
                            label = { Text("Select-Menu Roles") }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Panel Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("role_panel_title")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Embed Instructions") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = channelId,
                        onValueChange = { channelId = it },
                        label = { Text("Target Channel ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f).testTag("role_panel_channel")
                    )
                    OutlinedTextField(
                        value = colorHex,
                        onValueChange = { colorHex = it },
                        label = { Text("Color Hex") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }

                if (availableChannels.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Quick-pick synced channel:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableChannels.take(3).forEach { (_, ch) ->
                            FilterChip(
                                selected = channelId == ch.id,
                                onClick = { channelId = ch.id },
                                label = { Text("#${ch.name}") }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Role Mappings (${itemsList.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))

                itemsList.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${item.emoji} ${item.label.ifBlank { item.roleName }}", fontWeight = FontWeight.Medium)
                            CodePill("Role ID: ${item.roleId}")
                        }
                        IconButton(onClick = { itemsList.removeAt(idx) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove role item", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newEmoji,
                        onValueChange = { newEmoji = it },
                        label = { Text("Emoji") },
                        singleLine = true,
                        modifier = Modifier.width(80.dp)
                    )
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        label = { Text("Button/Option Label") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newRoleId,
                        onValueChange = { newRoleId = it },
                        label = { Text("Discord Role ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            if (newRoleId.isNotBlank()) {
                                itemsList.add(
                                    RolePanelItemSpec(
                                        emoji = newEmoji.trim().ifBlank { "✨" },
                                        label = newLabel.trim().ifBlank { newRoleName.ifBlank { "Role" } },
                                        roleId = newRoleId.trim(),
                                        roleName = newRoleName.ifBlank { newLabel.trim() }
                                    )
                                )
                                newLabel = ""
                                newRoleId = ""
                                newRoleName = ""
                            }
                        },
                        modifier = Modifier.height(48.dp).testTag("add_role_mapping_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Text("Add")
                    }
                }

                if (availableRoles.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableRoles.take(3).forEach { r ->
                            FilterChip(
                                selected = newRoleId == r.id,
                                onClick = {
                                    newRoleId = r.id
                                    newRoleName = r.name
                                    if (newLabel.isBlank()) newLabel = r.name
                                },
                                label = { Text("@${r.name}") }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            onSavePanel(buildEntity())
                            editingId = 0L
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("save_role_panel_btn")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Draft")
                    }
                    Button(
                        onClick = { onPublishLive(buildEntity()) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1.2f).height(48.dp).testTag("publish_role_panel_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Publish Live")
                    }
                }
            }
        }

        item {
            Text("Saved Panels (${filteredPanels.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }

        if (filteredPanels.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        "No ${if (isReactionMode) "reaction" else "button/select"} role panels saved yet. Configure role mappings above and tap Publish Live.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredPanels, key = { it.id }) { panel ->
                val count = remember(panel.itemsJson) { StudioJson.decodeRolePanelItems(panel.itemsJson).size }
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(panel.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${panel.panelType} • $count roles • Channel #${panel.channelId.ifBlank { "unassigned" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!panel.publishedMessageId.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                CodePill("Live Msg: ${panel.publishedMessageId}")
                            }
                        }
                        IconButton(onClick = { onPublishLive(panel) }) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Republish panel", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onDeletePanel(panel.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete panel", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
