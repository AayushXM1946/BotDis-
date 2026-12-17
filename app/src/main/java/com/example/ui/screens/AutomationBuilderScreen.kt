package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AutomationWorkflowEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.DiscordServerEntity
import com.example.data.model.AutomationActionStep
import com.example.data.model.AutomationActionType
import com.example.data.model.AutomationTriggerType
import com.example.data.model.StudioJson
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard

@Composable
fun AutomationBuilderScreen(
    bot: BotProjectEntity,
    servers: List<DiscordServerEntity>,
    workflows: List<AutomationWorkflowEntity>,
    onSaveWorkflow: (AutomationWorkflowEntity) -> Unit,
    onDeleteWorkflow: (Long, String) -> Unit
) {
    var editing by remember { mutableStateOf<AutomationWorkflowEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    if (showEditor) {
        BackHandler { showEditor = false; editing = null }
        AutomationEditorView(
            bot = bot,
            servers = servers,
            initial = editing,
            onCancel = { showEditor = false; editing = null },
            onSave = { wf ->
                onSaveWorkflow(wf)
                showEditor = false
                editing = null
            }
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Automation Workflows",
                subtitle = "Chain multi-step actions on 8 live Discord triggers",
                trailing = {
                    Button(
                        onClick = { editing = null; showEditor = true },
                        modifier = Modifier.height(48.dp).testTag("new_automation_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Flow")
                    }
                }
            )
        }

        if (workflows.isEmpty()) {
            item {
                StudioCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("No automations configured yet", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Create workflows triggered by Member Joins, Member Leaves, Messages, Deletions, Role Updates, Nicknames, Reactions, or Scheduled Intervals.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(onClick = { editing = null; showEditor = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Create First Automation Workflow")
                    }
                }
            }
        } else {
            items(workflows, key = { it.id }) { wf ->
                val steps = remember(wf.actionsJson) { StudioJson.decodeActions(wf.actionsJson) }
                val triggerLabel = runCatching { AutomationTriggerType.valueOf(wf.triggerType).label }.getOrDefault(wf.triggerType)
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(wf.name, style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CodePill("WHEN: $triggerLabel")
                                CodePill("${steps.size} STEP(S)")
                            }
                        }
                        Switch(
                            checked = wf.enabled,
                            onCheckedChange = { onSaveWorkflow(wf.copy(enabled = it)) }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = steps.joinToString(" → ") { step ->
                            runCatching { AutomationActionType.valueOf(step.actionType).label }.getOrDefault(step.actionType)
                        }.ifBlank { "No steps added" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Executed ${wf.executionCount} time(s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row {
                            IconButton(onClick = { editing = wf; showEditor = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit automation")
                            }
                            IconButton(onClick = { onDeleteWorkflow(wf.id, wf.name) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete automation", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutomationEditorView(
    bot: BotProjectEntity,
    servers: List<DiscordServerEntity>,
    initial: AutomationWorkflowEntity?,
    onCancel: () -> Unit,
    onSave: (AutomationWorkflowEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var trigger by remember {
        mutableStateOf(
            runCatching { AutomationTriggerType.valueOf(initial?.triggerType ?: "") }
                .getOrDefault(AutomationTriggerType.MEMBER_JOIN)
        )
    }
    var filterText by remember { mutableStateOf(initial?.triggerFilterText ?: "") }
    var intervalMins by remember { mutableIntStateOf(initial?.intervalMinutes ?: 60) }
    val steps = remember {
        mutableStateListOf<AutomationActionStep>().apply {
            addAll(initial?.let { StudioJson.decodeActions(it.actionsJson) }.orEmpty())
        }
    }

    // New action step draft
    var draftAction by remember { mutableStateOf(AutomationActionType.SEND_MESSAGE) }
    var draftChannelId by remember { mutableStateOf("") }
    var draftRoleId by remember { mutableStateOf("") }
    var draftMessage by remember { mutableStateOf("Welcome {user}!") }
    var draftEmbedTitle by remember { mutableStateOf("Event Notification") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val availableChannels = remember(servers) {
        servers.flatMap { StudioJson.decodeChannels(it.channelsJson) }
            .filter { it.type == 0 || it.type == 5 }
    }
    val availableRoles = remember(servers) {
        servers.flatMap { StudioJson.decodeRoles(it.rolesJson) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (initial == null) "New Automation Flow" else "Edit Automation", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onCancel) { Text("Back") }
            }
        }

        item {
            StudioCard {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Workflow Name *") },
                    placeholder = { Text("e.g., Auto-Greet & Assign Member Role") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("auto_name_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text("1. Choose Trigger Event", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AutomationTriggerType.entries) { t ->
                        FilterChip(selected = trigger == t, onClick = { trigger = t }, label = { Text(t.label) })
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (trigger == AutomationTriggerType.SCHEDULED_EVENT) {
                    OutlinedTextField(
                        value = intervalMins.toString(),
                        onValueChange = { intervalMins = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(1, 1440) ?: 60 },
                        label = { Text("Run Interval (minutes)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = filterText,
                        onValueChange = { filterText = it },
                        label = { Text("Optional Keyword / Emoji Filter") },
                        placeholder = { Text("Leave blank to fire on all matching events") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            StudioCard {
                Text("2. Action Pipeline (${steps.size} step(s))", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                steps.forEachIndexed { idx, step ->
                    val label = runCatching { AutomationActionType.valueOf(step.actionType).label }.getOrDefault(step.actionType)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Step ${idx + 1}: $label", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = step.messageTemplate.ifBlank { step.roleId.ifBlank { step.channelId } }.ifBlank { "Uses event context" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { steps.removeAt(idx) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove step")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Add Action Step", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AutomationActionType.entries) { act ->
                        FilterChip(selected = draftAction == act, onClick = { draftAction = act }, label = { Text(act.label) })
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (draftAction in listOf(
                        AutomationActionType.SEND_MESSAGE,
                        AutomationActionType.SEND_EMBED,
                        AutomationActionType.SEND_WELCOME,
                        AutomationActionType.SEND_GOODBYE
                    )
                ) {
                    if (availableChannels.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(availableChannels.take(10)) { ch ->
                                FilterChip(
                                    selected = draftChannelId == ch.id,
                                    onClick = { draftChannelId = ch.id },
                                    label = { Text("#${ch.name}") }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    OutlinedTextField(
                        value = draftChannelId,
                        onValueChange = { draftChannelId = it.filter(Char::isDigit) },
                        label = { Text("Target Channel ID (optional for message events)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (draftAction == AutomationActionType.SEND_EMBED) {
                        OutlinedTextField(
                            value = draftEmbedTitle,
                            onValueChange = { draftEmbedTitle = it },
                            label = { Text("Embed Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = draftMessage,
                        onValueChange = { draftMessage = it },
                        label = { Text("Message Template ({user}, {username}, {bot})") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (draftAction == AutomationActionType.ASSIGN_ROLE || draftAction == AutomationActionType.REMOVE_ROLE) {
                    if (availableRoles.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(availableRoles.take(10)) { r ->
                                FilterChip(
                                    selected = draftRoleId == r.id,
                                    onClick = { draftRoleId = r.id },
                                    label = { Text("@${r.name}") }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    OutlinedTextField(
                        value = draftRoleId,
                        onValueChange = { draftRoleId = it.filter(Char::isDigit) },
                        label = { Text("Discord Role ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (draftAction == AutomationActionType.LOG_EVENT) {
                    OutlinedTextField(
                        value = draftMessage,
                        onValueChange = { draftMessage = it },
                        label = { Text("Audit Log Message") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        steps.add(
                            AutomationActionStep(
                                actionType = draftAction.name,
                                channelId = draftChannelId.trim(),
                                roleId = draftRoleId.trim(),
                                messageTemplate = draftMessage.trim(),
                                embedTitle = draftEmbedTitle.trim()
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_automation_step_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Append Step to Workflow")
                }
            }
        }

        if (errorMsg != null) {
            item { Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }

        item {
            Button(
                onClick = {
                    if (name.trim().length < 2) {
                        errorMsg = "Enter a name for this workflow."
                        return@Button
                    }
                    if (steps.isEmpty()) {
                        errorMsg = "Append at least one action step."
                        return@Button
                    }
                    onSave(
                        AutomationWorkflowEntity(
                            id = initial?.id ?: 0,
                            botId = bot.id,
                            name = name.trim(),
                            triggerType = trigger.name,
                            triggerFilterText = filterText.trim(),
                            intervalMinutes = intervalMins,
                            actionsJson = StudioJson.encodeActions(steps.toList()),
                            enabled = initial?.enabled ?: true,
                            executionCount = initial?.executionCount ?: 0,
                            lastExecutedAt = initial?.lastExecutedAt
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_automation_button")
            ) {
                Text("Save Automation Workflow")
            }
        }
    }
}
