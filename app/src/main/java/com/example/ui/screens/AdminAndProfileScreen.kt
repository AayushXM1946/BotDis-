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
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Report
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BlockedTargetEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.BotTemplateEntity
import com.example.data.local.ModReportEntity
import com.example.data.local.StickyMessageEntity
import com.example.data.local.UserEntity
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.theme.StudioTheme

@Composable
fun AdminAndProfileScreen(
    user: UserEntity?,
    activeBot: BotProjectEntity?,
    isDarkTheme: Boolean,
    stickyMessages: List<StickyMessageEntity>,
    blockedTargets: List<BlockedTargetEntity>,
    modReports: List<ModReportEntity>,
    templates: List<BotTemplateEntity>,
    onToggleDarkTheme: () -> Unit,
    onDeleteAccount: () -> Unit,
    onSaveSticky: (botId: Long, guildId: String, channelId: String, title: String, content: String) -> Unit,
    onDeleteSticky: (botId: Long, channelId: String) -> Unit,
    onBlockTarget: (targetType: String, targetId: String, reason: String) -> Unit,
    onUnblockTarget: (Long) -> Unit,
    onSubmitReport: (subject: String, details: String) -> Unit,
    onResolveReport: (Long) -> Unit,
    onToggleTemplateFeatured: (Long, Boolean) -> Unit,
    onDeleteTemplate: (Long) -> Unit
) {
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    var stickyGuildId by remember { mutableStateOf("") }
    var stickyChannelId by remember { mutableStateOf("") }
    var stickyTitle by remember { mutableStateOf("Server Info") }
    var stickyContent by remember { mutableStateOf("") }

    var blockType by remember { mutableStateOf("USER") }
    var blockId by remember { mutableStateOf("") }
    var blockReason by remember { mutableStateOf("") }

    var reportSubject by remember { mutableStateOf("") }
    var reportDetails by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Safety, Admin & Workspace Profile",
                subtitle = "Manage your local account, sticky channel notes, blocked IDs, moderation reports, and featured templates."
            )
        }

        // Workspace Profile & Permanent Delete
        item {
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = user?.displayName ?: "ReXTer Builder",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (user?.isGuest == true) {
                                CodePill("GUEST DEMO")
                            }
                        }
                        Text(
                            text = user?.email ?: "Local workspace",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = { onToggleDarkTheme() }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showDeleteAccountDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("delete_workspace_account_btn")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Account & All Bot Data", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // Sticky Messages Manager
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Sticky Channel Messages", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (activeBot != null) "Auto-reposts pinned notices at the bottom of active channels for ${activeBot.name}." else "Select or create a bot project to add sticky channel notes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (activeBot != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = stickyGuildId,
                            onValueChange = { stickyGuildId = it.filter(Char::isDigit) },
                            label = { Text("Server ID") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = stickyChannelId,
                            onValueChange = { stickyChannelId = it.filter(Char::isDigit) },
                            label = { Text("Channel ID *") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = stickyTitle,
                        onValueChange = { stickyTitle = it },
                        label = { Text("Sticky Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = stickyContent,
                        onValueChange = { stickyContent = it },
                        label = { Text("Sticky Notice Content *") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (stickyChannelId.isNotBlank() && stickyContent.isNotBlank()) {
                                onSaveSticky(activeBot.id, stickyGuildId.trim(), stickyChannelId.trim(), stickyTitle.trim(), stickyContent.trim())
                                stickyChannelId = ""
                                stickyContent = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Save Sticky Message")
                    }

                    if (stickyMessages.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        stickyMessages.forEach { st ->
                            HorizontalDivider(color = StudioTheme.colors.cardBorder)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${st.title} • #${st.channelId}", style = MaterialTheme.typography.titleSmall)
                                    Text(st.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeleteSticky(st.botId, st.channelId) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete sticky message", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Blocked Servers / Users Safety Shield
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text("Blocked Users & Servers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = blockType == "USER", onClick = { blockType = "USER" }, label = { Text("User ID") })
                    FilterChip(selected = blockType == "SERVER", onClick = { blockType = "SERVER" }, label = { Text("Server ID") })
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = blockId,
                    onValueChange = { blockId = it.filter(Char::isDigit) },
                    label = { Text("Discord $blockType Snowflake ID *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = blockReason,
                    onValueChange = { blockReason = it },
                    label = { Text("Reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        if (blockId.isNotBlank()) {
                            onBlockTarget(blockType, blockId.trim(), blockReason.ifBlank { "Blocked by workspace admin" })
                            blockId = ""
                            blockReason = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Block $blockType ID")
                }

                if (blockedTargets.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    blockedTargets.forEach { blk ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${blk.targetType}: ${blk.targetId}", style = MaterialTheme.typography.titleSmall)
                                Text(blk.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { onUnblockTarget(blk.id) }) {
                                Text("Unblock")
                            }
                        }
                    }
                }
            }
        }

        // Moderation / Support Reports
        item {
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Report, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Moderation & Support Reports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = reportSubject,
                    onValueChange = { reportSubject = it },
                    label = { Text("Report Subject *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = reportDetails,
                    onValueChange = { reportDetails = it },
                    label = { Text("Incident Details *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        if (reportSubject.isNotBlank() && reportDetails.isNotBlank()) {
                            onSubmitReport(reportSubject.trim(), reportDetails.trim())
                            reportSubject = ""
                            reportDetails = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Log Report")
                }
            }
        }

        if (modReports.isNotEmpty()) {
            items(modReports, key = { it.id }) { rep ->
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(rep.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        CodePill(rep.status)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(rep.details, style = MaterialTheme.typography.bodySmall)
                    if (rep.status != "RESOLVED") {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = { onResolveReport(rep.id) }, modifier = Modifier.height(48.dp)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mark Resolved")
                        }
                    }
                }
            }
        }

        // Featured Template Manager
        item {
            StudioCard {
                Text("Featured Marketplace Templates (${templates.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                templates.forEach { tpl ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tpl.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("${tpl.style} • by ${tpl.makerName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                                checked = tpl.isFeatured,
                                onCheckedChange = { onToggleTemplateFeatured(tpl.id, it) }
                            )
                            if (!tpl.isBuiltIn) {
                                IconButton(onClick = { onDeleteTemplate(tpl.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete template", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text("Delete Workspace Account?") },
            text = {
                Text("This permanently stops all running bots and deletes your account, encrypted tokens, custom commands, logs, and local workspace data.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete Forever")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) { Text("Cancel") }
            }
        )
    }
}
