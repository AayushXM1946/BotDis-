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
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.example.data.local.BotProjectEntity
import com.example.data.local.GiveawayEntity
import com.example.data.local.TicketConfigEntity
import com.example.data.local.TicketEntity
import com.example.data.model.StudioJson
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard

/**
 * Dedicated screen for Section 12 (Advanced Support Ticket System).
 */
@Composable
fun TicketsScreen(
    bot: BotProjectEntity,
    config: TicketConfigEntity?,
    tickets: List<TicketEntity>,
    isBusy: Boolean,
    onSaveConfig: (TicketConfigEntity) -> Unit,
    onPublishPanelLive: (TicketConfigEntity) -> Unit,
    onAssignStaff: (TicketEntity, String) -> Unit,
    onCloseOrReopen: (TicketEntity, Boolean) -> Unit,
    onDeleteTicket: (Long) -> Unit
) {
    val cfg = config ?: TicketConfigEntity(botId = bot.id)
    var enabled by remember(cfg) { mutableStateOf(cfg.enabled) }
    var panelChannelId by remember(cfg) { mutableStateOf(cfg.panelChannelId) }
    var categoryChannelId by remember(cfg) { mutableStateOf(cfg.categoryChannelId) }
    var logChannelId by remember(cfg) { mutableStateOf(cfg.logChannelId) }
    var supportRolesCsv by remember(cfg) { mutableStateOf(cfg.supportRoleIdsCsv) }
    var categoriesCsv by remember(cfg) { mutableStateOf(StudioJson.decodeStringList(cfg.categoriesJson).joinToString(", ")) }
    var panelTitle by remember(cfg) { mutableStateOf(cfg.panelTitle) }
    var panelDesc by remember(cfg) { mutableStateOf(cfg.panelDescription) }
    var viewingTranscriptTicket by remember { mutableStateOf<TicketEntity?>(null) }

    fun currentConfig(): TicketConfigEntity {
        val cats = categoriesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        return cfg.copy(
            botId = bot.id,
            enabled = enabled,
            panelChannelId = panelChannelId.trim(),
            categoryChannelId = categoryChannelId.trim(),
            logChannelId = logChannelId.trim(),
            supportRoleIdsCsv = supportRolesCsv.trim(),
            categoriesJson = StudioJson.encodeStringList(cats.ifEmpty { listOf("General Support") }),
            panelTitle = panelTitle.trim(),
            panelDescription = panelDesc.trim()
        )
    }

    viewingTranscriptTicket?.let { t ->
        AlertDialog(
            onDismissRequest = { viewingTranscriptTicket = null },
            title = { Text("Ticket #${t.id} Transcript") },
            text = { Text(t.transcriptText.ifBlank { "No transcript messages archived yet." }) },
            confirmButton = { TextButton(onClick = { viewingTranscriptTicket = null }) { Text("Close") } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Support Ticket System",
                subtitle = "Publish button-driven ticket panels with multiple categories, private Discord channels, staff claims, and archived transcripts."
            )
        }
        item {
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ticket Module Active", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = panelTitle,
                    onValueChange = { panelTitle = it },
                    label = { Text("Ticket Panel Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = panelDesc,
                    onValueChange = { panelDesc = it },
                    label = { Text("Panel Description") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = categoriesCsv,
                    onValueChange = { categoriesCsv = it },
                    label = { Text("Ticket Categories (comma-separated, up to 5 buttons)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = panelChannelId,
                        onValueChange = { panelChannelId = it },
                        label = { Text("Panel Channel ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("ticket_panel_channel")
                    )
                    OutlinedTextField(
                        value = logChannelId,
                        onValueChange = { logChannelId = it },
                        label = { Text("Ticket Log Channel ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = categoryChannelId,
                        onValueChange = { categoryChannelId = it },
                        label = { Text("Discord Category ID (opt)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = supportRolesCsv,
                        onValueChange = { supportRolesCsv = it },
                        label = { Text("Support Role IDs (CSV)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onSaveConfig(currentConfig()) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save")
                    }
                    Button(
                        onClick = { onPublishPanelLive(currentConfig()) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1.3f).height(48.dp).testTag("publish_ticket_panel_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Publish Panel Live")
                    }
                }
            }
        }

        item {
            Text("Ticket Queue (${tickets.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        if (tickets.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        "No support tickets opened yet. Members can open tickets by clicking your live Discord Ticket Panel buttons or running /ticket.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(tickets, key = { it.id }) { ticket ->
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.ConfirmationNumber, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Ticket #${ticket.id} • ${ticket.category}", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "By ${ticket.openerUsername} • Staff: ${ticket.assignedStaffName.ifBlank { "Unassigned" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        CodePill(ticket.status)
                    }
                    if (ticket.reason.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Reason: ${ticket.reason}", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onAssignStaff(ticket, "Support Staff") }) { Text("Claim") }
                        OutlinedButton(onClick = { onCloseOrReopen(ticket, ticket.status == "OPEN") }) {
                            Text(if (ticket.status == "OPEN") "Close & Log" else "Reopen")
                        }
                        if (ticket.transcriptText.isNotBlank()) {
                            OutlinedButton(onClick = { viewingTranscriptTicket = ticket }) { Text("Transcript") }
                        }
                        IconButton(onClick = { onDeleteTicket(ticket.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete ticket", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

/**
 * Dedicated screen for Section 13 (Giveaway System with SecureRandom auditable winner selection).
 */
@Composable
fun GiveawaysScreen(
    bot: BotProjectEntity,
    giveaways: List<GiveawayEntity>,
    isBusy: Boolean,
    onCreateAndPublish: (GiveawayEntity) -> Unit,
    onFinishOrReroll: (GiveawayEntity, Boolean) -> Unit,
    onDeleteGiveaway: (Long) -> Unit
) {
    var prize by remember { mutableStateOf("") }
    var channelId by remember { mutableStateOf("") }
    var winnerCount by remember { mutableStateOf("1") }
    var durationMinutes by remember { mutableStateOf("60") }
    var requiredRoleId by remember { mutableStateOf("") }
    var minAccountAgeDays by remember { mutableStateOf("7") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Giveaway System",
                subtitle = "Publish interactive Discord giveaways with Enter/Leave buttons, eligibility checks, and cryptographically auditable SecureRandom draws."
            )
        }
        item {
            StudioCard {
                Text("Launch New Giveaway", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = prize,
                    onValueChange = { prize = it },
                    label = { Text("Giveaway Prize") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("gw_prize_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = channelId,
                    onValueChange = { channelId = it },
                    label = { Text("Target Discord Channel ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("gw_channel_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = winnerCount,
                        onValueChange = { winnerCount = it.filter(Char::isDigit) },
                        label = { Text("Winners") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationMinutes,
                        onValueChange = { durationMinutes = it.filter(Char::isDigit) },
                        label = { Text("Duration (mins)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minAccountAgeDays,
                        onValueChange = { minAccountAgeDays = it.filter(Char::isDigit) },
                        label = { Text("Min Age (days)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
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
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (prize.isNotBlank()) {
                            val mins = durationMinutes.toLongOrNull()?.coerceAtLeast(1L) ?: 60L
                            onCreateAndPublish(
                                GiveawayEntity(
                                    botId = bot.id,
                                    channelId = channelId.trim(),
                                    prize = prize.trim(),
                                    winnerCount = winnerCount.toIntOrNull()?.coerceIn(1, 20) ?: 1,
                                    requiredRoleId = requiredRoleId.trim(),
                                    minAccountAgeDays = minAccountAgeDays.toIntOrNull() ?: 0,
                                    endsAt = System.currentTimeMillis() + (mins * 60_000L),
                                    status = "ACTIVE"
                                )
                            )
                            prize = ""
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("publish_giveaway_btn")
                ) {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Publish Live Giveaway")
                }
            }
        }

        item {
            Text("Active & Past Giveaways (${giveaways.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(giveaways, key = { it.id }) { gw ->
            val entrants = remember(gw.entrantsJson) { StudioJson.decodeStringList(gw.entrantsJson) }
            val winners = remember(gw.winnersJson) { StudioJson.decodeStringList(gw.winnersJson) }
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(gw.prize, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${entrants.size} entrant(s) • ${gw.winnerCount} winner(s) • Min age ${gw.minAccountAgeDays}d",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    CodePill(gw.status)
                }
                if (winners.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Winners: ${winners.joinToString(", ") { "<@$it>" }}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                }
                if (gw.auditSeedHex.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    CodePill("Audit Proof: ${gw.auditSeedHex.take(16)}...")
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onFinishOrReroll(gw, gw.status == "ENDED") },
                        enabled = !isBusy
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (gw.status == "ENDED") "Reroll Winner" else "End & Draw Now")
                    }
                    IconButton(onClick = { onDeleteGiveaway(gw.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete giveaway", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
