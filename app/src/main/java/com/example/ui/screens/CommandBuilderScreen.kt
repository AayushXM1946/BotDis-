package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BotCommandEntity
import com.example.data.local.BotProjectEntity
import com.example.data.model.CommandActionSpec
import com.example.data.model.CommandArgType
import com.example.data.model.CommandArgument
import com.example.data.model.CommandComponentsSpec
import com.example.data.model.CommandConditionSpec
import com.example.data.model.CommandPipelineSpec
import com.example.data.model.CommandResponseType
import com.example.data.model.CommandTriggerType
import com.example.data.model.InteractiveButtonSpec
import com.example.data.model.ReXTerPresets
import com.example.data.model.SelectMenuOptionSpec
import com.example.data.model.StudioJson
import com.example.security.EncryptedTokenVault
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.parseComposeColor
import com.example.ui.theme.StudioTheme

private val PERMISSION_OPTIONS = listOf(
    "EVERYONE", "MANAGE_MESSAGES", "KICK_MEMBERS", "BAN_MEMBERS", "MODERATE_MEMBERS", "MANAGE_ROLES"
)

@Composable
fun CommandBuilderScreen(
    bot: BotProjectEntity,
    commands: List<BotCommandEntity>,
    isBusy: Boolean,
    onSaveCommand: (BotCommandEntity) -> Unit,
    onDeleteCommand: (Long, String) -> Unit,
    onSyncSlashCommands: () -> Unit
) {
    var editingCommand by remember { mutableStateOf<BotCommandEntity?>(null) }
    var isEditorOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var settingsTargetCmd by remember { mutableStateOf<BotCommandEntity?>(null) }

    val filteredCommands = remember(commands, searchQuery, selectedCategory) {
        val q = searchQuery.trim()
        commands.filter { cmd ->
            val catOk = selectedCategory == "All" || cmd.category.equals(selectedCategory, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                cmd.name.contains(q, ignoreCase = true) ||
                cmd.description.contains(q, ignoreCase = true) ||
                cmd.category.contains(q, ignoreCase = true)
            catOk && queryOk
        }
    }

    if (isEditorOpen) {
        BackHandler { isEditorOpen = false; editingCommand = null }
        CommandEditorView(
            bot = bot,
            initial = editingCommand,
            onCancel = { isEditorOpen = false; editingCommand = null },
            onSave = { cmd ->
                onSaveCommand(cmd)
                isEditorOpen = false
                editingCommand = null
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
                title = "Command Builder",
                subtitle = "${commands.count { it.enabled }}/${commands.size} enabled • Slash (/) & Prefix (${bot.commandPrefix})",
                trailing = {
                    Button(
                        onClick = {
                            editingCommand = null
                            isEditorOpen = true
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("new_command_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New")
                    }
                }
            )
        }

        item {
            OutlinedButton(
                onClick = onSyncSlashCommands,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sync_slash_commands_button")
            ) {
                Icon(Icons.Rounded.Sync, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Push Slash Commands Live to Discord API v10")
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search ${commands.size} commands (e.g. ai, meme, play, warn)") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("commands_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReXTerPresets.commandCategories) { cat ->
                    val count = if (cat == "All") commands.size else commands.count { it.category.equals(cat, ignoreCase = true) }
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text("$cat ($count)") }
                    )
                }
            }
        }

        items(filteredCommands, key = { it.id }) { cmd ->
            val args = remember(cmd.argumentsJson) { StudioJson.decodeArgs(cmd.argumentsJson) }
            val comps = remember(cmd.componentsJson) { StudioJson.decodeComponents(cmd.componentsJson) }
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item { CodePill("/${cmd.name}") }
                        item { CodePill(cmd.category) }
                        item { CodePill("${cmd.cooldownSeconds}s") }
                        if (cmd.autoDeleteSeconds > 0) {
                            item { CodePill("Del ${cmd.autoDeleteSeconds}s") }
                        }
                    }
                    Switch(
                        checked = cmd.enabled,
                        onCheckedChange = { onSaveCommand(cmd.copy(enabled = it)) }
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = cmd.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${cmd.requiredPermission} • ${args.size} arg(s) • ${comps.buttons.size} btn(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Row {
                        IconButton(
                            onClick = { settingsTargetCmd = cmd },
                            modifier = Modifier.testTag("cmd_settings_${cmd.name}")
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings for /${cmd.name}")
                        }
                        IconButton(onClick = { editingCommand = cmd; isEditorOpen = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit /${cmd.name}")
                        }
                        if (!cmd.isBuiltIn) {
                            IconButton(onClick = { onDeleteCommand(cmd.id, cmd.name) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete /${cmd.name}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    settingsTargetCmd?.let { target ->
        CommandQuickSettingsDialog(
            command = target,
            onDismiss = { settingsTargetCmd = null },
            onSave = { updated ->
                onSaveCommand(updated)
                settingsTargetCmd = null
            }
        )
    }
}

@Composable
private fun CommandQuickSettingsDialog(
    command: BotCommandEntity,
    onDismiss: () -> Unit,
    onSave: (BotCommandEntity) -> Unit
) {
    var cooldown by remember(command.id) { mutableStateOf(command.cooldownSeconds.toString()) }
    var permission by remember(command.id) { mutableStateOf(command.requiredPermission) }
    var allowedChannels by remember(command.id) { mutableStateOf(command.allowedChannelIdsCsv) }
    var allowedRoles by remember(command.id) { mutableStateOf(command.allowedRoleIdsCsv) }
    var autoDeleteSec by remember(command.id) { mutableStateOf(command.autoDeleteSeconds.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("/${command.name} Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Who can use & where it runs", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PERMISSION_OPTIONS + "ADMINISTRATOR") { perm ->
                        FilterChip(
                            selected = permission == perm,
                            onClick = { permission = perm },
                            label = { Text(perm) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cooldown,
                        onValueChange = { cooldown = it.filter(Char::isDigit) },
                        label = { Text("Cooldown (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = autoDeleteSec,
                        onValueChange = { autoDeleteSec = it.filter(Char::isDigit) },
                        label = { Text("Auto-delete (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = allowedChannels,
                    onValueChange = { allowedChannels = it },
                    label = { Text("Allowed Channel IDs (CSV, blank = all)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = allowedRoles,
                    onValueChange = { allowedRoles = it },
                    label = { Text("Allowed Role IDs (CSV, blank = all)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        command.copy(
                            cooldownSeconds = cooldown.toIntOrNull()?.coerceIn(0, 3600) ?: 3,
                            requiredPermission = permission,
                            allowedChannelIdsCsv = allowedChannels.trim(),
                            allowedRoleIdsCsv = allowedRoles.trim(),
                            autoDeleteSeconds = autoDeleteSec.toIntOrNull()?.coerceIn(0, 300) ?: 0
                        )
                    )
                }
            ) {
                Text("Save Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CommandEditorView(
    bot: BotProjectEntity,
    initial: BotCommandEntity?,
    onCancel: () -> Unit,
    onSave: (BotCommandEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var triggerType by remember { mutableStateOf(initial?.triggerType ?: CommandTriggerType.SLASH.name) }
    var requiredPerm by remember { mutableStateOf(initial?.requiredPermission ?: "EVERYONE") }
    var cooldownSec by remember { mutableIntStateOf(initial?.cooldownSeconds ?: 3) }
    var responseType by remember { mutableStateOf(initial?.responseType ?: CommandResponseType.TEXT.name) }
    var responseBody by remember { mutableStateOf(initial?.responseBody ?: "Hello {user}! Executed successfully.") }
    var embedTitle by remember { mutableStateOf(initial?.embedTitle ?: "") }
    var embedColor by remember { mutableStateOf(initial?.embedColorHex ?: "#00FFFF") }

    val args = remember { mutableStateListOf<CommandArgument>().apply { addAll(initial?.let { StudioJson.decodeArgs(it.argumentsJson) }.orEmpty()) } }
    val initComps = remember { initial?.let { StudioJson.decodeComponents(it.componentsJson) } ?: CommandComponentsSpec() }
    val buttons = remember { mutableStateListOf<InteractiveButtonSpec>().apply { addAll(initComps.buttons) } }
    val selectOptions = remember { mutableStateListOf<SelectMenuOptionSpec>().apply { addAll(initComps.selectOptions) } }
    var selectPlaceholder by remember { mutableStateOf(initComps.selectPlaceholder) }
    var errorText by remember { mutableStateOf<String?>(null) }

    // Draft inputs for adding an argument or button
    var newArgName by remember { mutableStateOf("") }
    var newArgDesc by remember { mutableStateOf("") }
    var newArgType by remember { mutableStateOf(CommandArgType.STRING) }
    var newArgRequired by remember { mutableStateOf(false) }

    val initPipeline = remember { initial?.let { StudioJson.decodePipeline(it.pipelineJson) } ?: CommandPipelineSpec() }
    var aliasesCsv by remember { mutableStateOf(initPipeline.aliases.joinToString(", ")) }
    val pipelineConditions = remember { mutableStateListOf<CommandConditionSpec>().apply { addAll(initPipeline.conditions) } }
    val pipelineActions = remember { mutableStateListOf<CommandActionSpec>().apply { addAll(initPipeline.actions) } }

    var newCondType by remember { mutableStateOf("HAS_ROLE") }
    var newCondVal by remember { mutableStateOf("") }
    var newActType by remember { mutableStateOf("ASSIGN_ROLE") }
    var newActTarget by remember { mutableStateOf("") }
    var newActMsg by remember { mutableStateOf("") }

    var newBtnLabel by remember { mutableStateOf("") }
    var newBtnReply by remember { mutableStateOf("") }
    var newOptLabel by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initial == null) "New Custom Command" else "Edit /${initial.name}",
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(onClick = onCancel) { Text("Back to List") }
            }
        }

        // Live Discord-Style Preview Card
        item {
            StudioCard(
                containerColor = StudioTheme.colors.codeSurface,
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            ) {
                Text("LIVE DISCORD PREVIEW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "You used /${EncryptedTokenVault.sanitizeDiscordCommandName(name).ifBlank { "command" }} ${args.joinToString(" ") { if (it.required) "<${it.name}>" else "[${it.name}]" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(bot.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(4.dp)) {
                        Text("APP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (responseType == CommandResponseType.EMBED.name || (responseType == CommandResponseType.INTERACTIVE.name && embedTitle.isNotBlank())) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(72.dp)
                                .background(parseComposeColor(embedColor))
                        )
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(embedTitle.ifBlank { "/${name.ifBlank { "command" }}" }, style = MaterialTheme.typography.titleSmall)
                            Text(responseBody.ifBlank { description }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    Text(responseBody.ifBlank { "Reply text preview" }, style = MaterialTheme.typography.bodyMedium)
                }

                if (buttons.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(buttons) { b ->
                            Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(6.dp)) {
                                Text(b.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
                if (selectOptions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, StudioTheme.colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${selectPlaceholder.ifBlank { "Choose an option..." }} (${selectOptions.size} choices) ▾",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // Core Settings
        item {
            StudioCard {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = EncryptedTokenVault.sanitizeDiscordCommandName(it); errorText = null },
                    label = { Text("Command Name (lowercase, no spaces) *") },
                    prefix = { Text("/") },
                    enabled = initial?.isBuiltIn != true,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("cmd_name_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; errorText = null },
                    label = { Text("Description (shown in Discord slash picker) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("cmd_desc_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text("Trigger Mode", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CommandTriggerType.entries) { mode ->
                        FilterChip(
                            selected = triggerType == mode.name,
                            onClick = { triggerType = mode.name },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("Permission Restriction", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PERMISSION_OPTIONS) { perm ->
                        FilterChip(
                            selected = requiredPerm == perm,
                            onClick = { requiredPerm = perm },
                            label = { Text(perm) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = cooldownSec.toString(),
                    onValueChange = { cooldownSec = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 3600) ?: 0 },
                    label = { Text("Cooldown (seconds)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = aliasesCsv,
                    onValueChange = { aliasesCsv = it },
                    label = { Text("Command Aliases (comma-separated, e.g. p, latency)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("cmd_aliases_input")
                )
            }
        }

        // Visual Pipeline Builder: TRIGGER -> CONDITIONS -> ACTIONS -> RESPONSE
        item {
            StudioCard {
                Text("Visual Pipeline: TRIGGER → CONDITIONS → ACTIONS → RESPONSE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Conditions (${pipelineConditions.size})", style = MaterialTheme.typography.titleSmall)
                pipelineConditions.forEachIndexed { idx, c ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("IF ${c.conditionType} == ${c.targetValue}", style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { pipelineConditions.removeAt(idx) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove condition") }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("HAS_ROLE", "IN_CHANNEL", "MESSAGE_CONTAINS")) { ct ->
                        FilterChip(selected = newCondType == ct, onClick = { newCondType = ct }, label = { Text(ct) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newCondVal,
                        onValueChange = { newCondVal = it },
                        label = { Text("Role ID / Channel ID / Keyword") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            if (newCondVal.isNotBlank()) {
                                pipelineConditions.add(CommandConditionSpec(newCondType, newCondVal.trim()))
                                newCondVal = ""
                            }
                        }
                    ) { Text("+ Cond") }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Pre-Response Actions (${pipelineActions.size})", style = MaterialTheme.typography.titleSmall)
                pipelineActions.forEachIndexed { idx, a ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("DO ${a.actionType} → ${a.targetValue}", style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { pipelineActions.removeAt(idx) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove action") }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("ASSIGN_ROLE", "REMOVE_ROLE", "LOG_EVENT")) { at ->
                        FilterChip(selected = newActType == at, onClick = { newActType = at }, label = { Text(at) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = if (newActType == "LOG_EVENT") newActMsg else newActTarget,
                        onValueChange = { if (newActType == "LOG_EVENT") newActMsg = it else newActTarget = it },
                        label = { Text(if (newActType == "LOG_EVENT") "Log Event Note" else "Target Role ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val target = if (newActType == "LOG_EVENT") newActMsg.trim() else newActTarget.trim()
                            if (target.isNotBlank()) {
                                pipelineActions.add(CommandActionSpec(newActType, target))
                                newActTarget = ""
                                newActMsg = ""
                            }
                        }
                    ) { Text("+ Action") }
                }
            }
        }

        // Arguments Builder
        item {
            StudioCard {
                Text("Command Arguments (${args.size})", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                args.forEachIndexed { idx, arg ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${arg.name} (${arg.type}${if (arg.required) ", required" else ""})", style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { args.removeAt(idx) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove argument")
                        }
                    }
                }
                OutlinedTextField(
                    value = newArgName,
                    onValueChange = { newArgName = EncryptedTokenVault.sanitizeDiscordCommandName(it) },
                    label = { Text("Argument name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = newArgDesc,
                    onValueChange = { newArgDesc = it },
                    label = { Text("Argument description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CommandArgType.entries) { t ->
                        FilterChip(selected = newArgType == t, onClick = { newArgType = t }, label = { Text(t.label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = newArgRequired, onCheckedChange = { newArgRequired = it })
                    Text("Required parameter", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            if (newArgName.isNotBlank()) {
                                args.add(CommandArgument(newArgName, newArgDesc.ifBlank { "Value for $newArgName" }, newArgType.name, newArgRequired))
                                newArgName = ""
                                newArgDesc = ""
                            }
                        }
                    ) { Text("+ Add Argument") }
                }
            }
        }

        // Response & Interactive Components Builder
        item {
            StudioCard {
                Text("Response & Interactive Components", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CommandResponseType.entries) { rt ->
                        FilterChip(selected = responseType == rt.name, onClick = { responseType = rt.name }, label = { Text(rt.label) })
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (responseType != CommandResponseType.TEXT.name) {
                    OutlinedTextField(
                        value = embedTitle,
                        onValueChange = { embedTitle = it },
                        label = { Text("Embed Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = embedColor,
                        onValueChange = { embedColor = it },
                        label = { Text("Embed Accent Color Hex") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = responseBody,
                    onValueChange = { responseBody = it },
                    label = { Text("Response Template (supports {user}, {username}, {latency}, {arg})") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("cmd_response_input")
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text("Interactive Buttons (${buttons.size}/5)", style = MaterialTheme.typography.titleSmall)
                buttons.forEachIndexed { idx, b ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${b.label} → ${b.replyText.ifBlank { "Confirm" }}", style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { buttons.removeAt(idx) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove button") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newBtnLabel, onValueChange = { newBtnLabel = it }, label = { Text("Button label") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = newBtnReply, onValueChange = { newBtnReply = it }, label = { Text("Click reply") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                TextButton(
                    onClick = {
                        if (newBtnLabel.isNotBlank() && buttons.size < 5) {
                            buttons.add(InteractiveButtonSpec("b_${System.currentTimeMillis() % 10000}", newBtnLabel.trim(), 1, newBtnReply.trim()))
                            newBtnLabel = ""
                            newBtnReply = ""
                        }
                    }
                ) { Text("+ Add Button") }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Dropdown Select Menu Options (${selectOptions.size})", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = selectPlaceholder,
                    onValueChange = { selectPlaceholder = it },
                    label = { Text("Dropdown Placeholder") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newOptLabel, onValueChange = { newOptLabel = it }, label = { Text("Option label") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = {
                            if (newOptLabel.isNotBlank()) {
                                selectOptions.add(SelectMenuOptionSpec(newOptLabel.trim(), newOptLabel.trim().lowercase()))
                                newOptLabel = ""
                            }
                        }
                    ) { Text("Add") }
                }
                selectOptions.forEachIndexed { idx, opt ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("• ${opt.label}", style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { selectOptions.removeAt(idx) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove option") }
                    }
                }
            }
        }

        if (errorText != null) {
            item { Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }

        item {
            Button(
                onClick = {
                    val cleanName = EncryptedTokenVault.sanitizeDiscordCommandName(name)
                    if (cleanName.isBlank()) {
                        errorText = "Enter a valid lowercase command name."
                        return@Button
                    }
                    if (description.trim().length < 3) {
                        errorText = "Enter a short command description."
                        return@Button
                    }
                    val comps = CommandComponentsSpec(
                        buttons = buttons.toList(),
                        selectPlaceholder = selectPlaceholder.trim(),
                        selectOptions = selectOptions.toList()
                    )
                    val aliasesList = aliasesCsv.split(",")
                        .map { EncryptedTokenVault.sanitizeDiscordCommandName(it) }
                        .filter { it.isNotBlank() }
                        .distinct()
                    val pipelineSpec = CommandPipelineSpec(
                        aliases = aliasesList,
                        conditions = pipelineConditions.toList(),
                        actions = pipelineActions.toList()
                    )
                    onSave(
                        BotCommandEntity(
                            id = initial?.id ?: 0,
                            botId = bot.id,
                            name = cleanName,
                            description = description.trim(),
                            category = initial?.category ?: "Custom",
                            triggerType = triggerType,
                            argumentsJson = StudioJson.encodeArgs(args.toList()),
                            requiredPermission = requiredPerm,
                            allowedChannelIdsCsv = initial?.allowedChannelIdsCsv.orEmpty(),
                            allowedRoleIdsCsv = initial?.allowedRoleIdsCsv.orEmpty(),
                            autoDeleteSeconds = initial?.autoDeleteSeconds ?: 0,
                            cooldownSeconds = cooldownSec,
                            responseType = responseType,
                            responseBody = responseBody,
                            embedTitle = embedTitle.trim(),
                            embedColorHex = embedColor.trim().ifBlank { "#00FFFF" },
                            componentsJson = StudioJson.encodeComponents(comps),
                            pipelineJson = StudioJson.encodePipeline(pipelineSpec),
                            isBuiltIn = initial?.isBuiltIn ?: false,
                            enabled = initial?.enabled ?: true
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_command_button")
            ) {
                Text("Save Command")
            }
        }
    }
}
