package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.BotCommandEntity
import com.example.data.local.BotCredentialEntity
import com.example.data.local.BotProjectEntity
import com.example.data.model.BotActivityType
import com.example.data.model.BotPresenceStatus
import com.example.data.model.DiscordPermissionFlag
import com.example.data.model.ReXTerPresets
import com.example.runtime.BotRuntimeSnapshot
import com.example.ui.components.BotAvatarView
import com.example.ui.components.CodePill
import com.example.ui.components.RexMascotCrest
import com.example.ui.components.RuntimeStatusBadge
import com.example.ui.components.StudioCard
import com.example.ui.theme.StudioTheme

private val WIZARD_STEP_TITLES = listOf(
    "1. Project",
    "2. Profile",
    "3. Discord App",
    "4. Commands",
    "5. Modules",
    "6. Invite Link",
    "7. Launch"
)

@Composable
fun BotCreationWizardScreen(
    existingBot: BotProjectEntity?,
    credential: BotCredentialEntity?,
    commands: List<BotCommandEntity>,
    runtimeSnapshot: BotRuntimeSnapshot?,
    isBusy: Boolean,
    onClose: () -> Unit,
    onCreateBot: (name: String, description: String, prefix: String, onCreated: (Long) -> Unit) -> Unit,
    onUpdateBot: (BotProjectEntity) -> Unit,
    onVerifyAndSaveToken: (botId: Long, appId: String, rawToken: String, onDone: (Boolean) -> Unit) -> Unit,
    onRevokeToken: (Long) -> Unit,
    onToggleCommand: (BotCommandEntity) -> Unit,
    onSyncSlashCommands: (Long) -> Unit,
    onStartBot: (Long) -> Unit,
    onExportNodeJs: (Long) -> Unit,
    onCreateBotWithStyle: ((name: String, description: String, prefix: String, style: String, rexAvatarId: String, templateCommandsCsv: String?, onCreated: (Long) -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    var currentStep by rememberSaveable { mutableIntStateOf(if (existingBot == null) 0 else 1) }

    // Step 1 fields
    var botName by rememberSaveable(existingBot?.id) { mutableStateOf(existingBot?.name ?: "") }
    var botDescription by rememberSaveable(existingBot?.id) { mutableStateOf(existingBot?.description ?: "") }
    var botPrefix by rememberSaveable(existingBot?.id) { mutableStateOf(existingBot?.commandPrefix ?: "!") }
    var selectedStyle by rememberSaveable(existingBot?.id) { mutableStateOf(existingBot?.style ?: "ALL_IN_ONE") }

    // Step 2 fields
    var rexAvatarId by rememberSaveable(existingBot?.id) { mutableStateOf(existingBot?.rexAvatarId ?: "rex_cyber") }
    var avatarUri by rememberSaveable(existingBot?.id) { mutableStateOf(existingBot?.avatarUri ?: "${ReXTerPresets.AVATAR_URI_PREFIX}rex_cyber") }
    var embedColorHex by rememberSaveable(existingBot?.id) { mutableStateOf(existingBot?.embedColorHex ?: "#00FFFF") }
    var embedFooterText by rememberSaveable(existingBot?.id) { mutableStateOf(existingBot?.embedFooterText ?: "Made by ReXTer") }
    var presenceStatus by rememberSaveable(existingBot?.id) { mutableStateOf(existingBot?.presenceStatus ?: BotPresenceStatus.ONLINE.apiValue) }
    var activityType by rememberSaveable(existingBot?.id) { mutableIntStateOf(existingBot?.activityType ?: BotActivityType.PLAYING.apiCode) }
    var activityText by rememberSaveable(existingBot?.id) { mutableStateOf(existingBot?.activityText ?: "Made with ReXTer") }

    // Step 3 fields (never pre-populated with plaintext token)
    var applicationIdInput by rememberSaveable(credential?.applicationId) { mutableStateOf(credential?.applicationId ?: "") }
    var rawTokenInput by remember { mutableStateOf("") }

    // Step 5 & 6 fields
    var welcomeEnabled by rememberSaveable(existingBot?.id) { mutableStateOf(existingBot?.welcomeEnabled ?: false) }
    var moderationEnabled by rememberSaveable(existingBot?.id) { mutableStateOf(existingBot?.moderationEnabled ?: false) }
    var automationsEnabled by rememberSaveable(existingBot?.id) { mutableStateOf(existingBot?.automationsEnabled ?: true) }
    var permBitfield by rememberSaveable(existingBot?.id) {
        mutableLongStateOf(existingBot?.permissionsBitfield ?: DiscordPermissionFlag.defaultLeastPrivilegeBitfield())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(existingBot) {
        if (existingBot != null) {
            botName = existingBot.name
            botDescription = existingBot.description
            botPrefix = existingBot.commandPrefix
            selectedStyle = existingBot.style
            rexAvatarId = existingBot.rexAvatarId
            avatarUri = existingBot.avatarUri.orEmpty().ifBlank { "${ReXTerPresets.AVATAR_URI_PREFIX}${existingBot.rexAvatarId}" }
            embedColorHex = existingBot.embedColorHex
            embedFooterText = existingBot.embedFooterText
            presenceStatus = existingBot.presenceStatus
            activityType = existingBot.activityType
            activityText = existingBot.activityText
            welcomeEnabled = existingBot.welcomeEnabled
            moderationEnabled = existingBot.moderationEnabled
            automationsEnabled = existingBot.automationsEnabled
            permBitfield = existingBot.permissionsBitfield
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            avatarUri = uri.toString()
            existingBot?.let { onUpdateBot(it.copy(avatarUri = uri.toString())) }
        }
    }

    BackHandler {
        if (currentStep > 0) currentStep -= 1 else onClose()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header + 7-step progress indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("wizard_close_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close wizard")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Bot Creation Wizard",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Step ${currentStep + 1} of 7 • ${WIZARD_STEP_TITLES[currentStep]}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onClose) { Text("Done") }
        }

        LinearProgressIndicator(
            progress = { (currentStep + 1) / 7f },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(WIZARD_STEP_TITLES) { idx, title ->
                val enabled = idx == 0 || existingBot != null
                FilterChip(
                    selected = currentStep == idx,
                    enabled = enabled,
                    onClick = { if (enabled) currentStep = idx },
                    label = { Text(title, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (currentStep) {
                0 -> item {
                    StudioCard {
                        Text("Step 1: Create Bot Project", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Name your Discord bot project and choose a command prefix for message commands.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedTextField(
                            value = botName,
                            onValueChange = { botName = it; validationError = null },
                            label = { Text("Bot Name *") },
                            placeholder = { Text("e.g., Sentinel Guard") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wizard_bot_name_input")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = botDescription,
                            onValueChange = { botDescription = it },
                            label = { Text("Bot Description") },
                            placeholder = { Text("Moderation, welcome greetings, and community utilities") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wizard_bot_desc_input")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = botPrefix,
                            onValueChange = { botPrefix = it.take(4) },
                            label = { Text("Prefix Command Symbol") },
                            supportingText = { Text("Used alongside Slash (/) commands, e.g., !ping") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wizard_bot_prefix_input")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Bot Style Preset", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ReXTerPresets.botStyles) { preset ->
                                FilterChip(
                                    selected = selectedStyle == preset.key,
                                    onClick = {
                                        selectedStyle = preset.key
                                        if (existingBot == null) {
                                            botPrefix = preset.defaultPrefix
                                            embedColorHex = preset.embedColorHex
                                            welcomeEnabled = preset.welcomeEnabled
                                            moderationEnabled = preset.moderationEnabled
                                            if (botDescription.isBlank()) botDescription = preset.description
                                        }
                                    },
                                    label = { Text(preset.label) }
                                )
                            }
                        }
                        ReXTerPresets.botStyles.firstOrNull { it.key == selectedStyle }?.let { st ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(st.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (validationError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                1 -> item {
                    StudioCard {
                        Text("Step 2: Configure Bot Profile", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            BotAvatarView(
                                avatarUrl = avatarUri.ifBlank { credential?.verifiedAvatarUrl },
                                botName = botName.ifBlank { "Bot" },
                                size = 64.dp
                            )
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("wizard_pick_avatar_button")
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Upload Custom Avatar")
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Or Pick from 20 Ready T-Rex Avatars", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ReXTerPresets.twentyRexAvatars, key = { it.id }) { preset ->
                                val uriForPreset = "${ReXTerPresets.AVATAR_URI_PREFIX}${preset.id}"
                                val isSelected = avatarUri == uriForPreset
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .clickable {
                                            rexAvatarId = preset.id
                                            avatarUri = uriForPreset
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        RexMascotCrest(preset = preset, size = 40.dp)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(preset.badgeTag, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Discord Presence Status", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(BotPresenceStatus.entries) { _, st ->
                                FilterChip(
                                    selected = presenceStatus == st.apiValue,
                                    onClick = { presenceStatus = st.apiValue },
                                    label = { Text(st.label) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Custom Activity Type", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(BotActivityType.entries) { _, act ->
                                FilterChip(
                                    selected = activityType == act.apiCode,
                                    onClick = { activityType = act.apiCode },
                                    label = { Text(act.label) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = activityText,
                            onValueChange = { activityText = it },
                            label = { Text("Custom Activity Text") },
                            placeholder = { Text("e.g., /help across your servers") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wizard_activity_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = embedColorHex,
                                onValueChange = { embedColorHex = it.take(7) },
                                label = { Text("Embed Color") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = embedFooterText,
                                onValueChange = { embedFooterText = it.take(64) },
                                label = { Text("Embed Footer") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                        }
                    }
                }

                2 -> item {
                    StudioCard {
                        Text("Step 3: Connect Discord Application", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Paste your bot token from the Discord Developer Portal. It is validated live against Discord API v10 and sealed with Android Keystore AES-256-GCM.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (credential != null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            StudioCard(
                                containerColor = StudioTheme.colors.onlineContainer,
                                borderColor = StudioTheme.colors.online
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = StudioTheme.colors.online)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Connected: @${credential.verifiedUsername ?: "Discord Bot"}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "App ID: ${credential.applicationId} • Vault: ${credential.maskedPreview}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                TextButton(onClick = { existingBot?.let { onRevokeToken(it.id) } }) {
                                    Text("Revoke & Replace Token", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedTextField(
                            value = applicationIdInput,
                            onValueChange = { applicationIdInput = it.filter(Char::isDigit) },
                            label = { Text("Discord Application ID (Optional — auto-detected)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wizard_app_id_input")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = rawTokenInput,
                            onValueChange = { rawTokenInput = it },
                            label = { Text("Discord Bot Token") },
                            placeholder = { Text("Paste bot token (never logged or exported)") },
                            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wizard_token_input")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                existingBot?.let { bot ->
                                    onVerifyAndSaveToken(bot.id, applicationIdInput, rawTokenInput) { ok ->
                                        if (ok) rawTokenInput = ""
                                    }
                                }
                            },
                            enabled = !isBusy && rawTokenInput.isNotBlank() && existingBot != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("wizard_verify_token_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Verify Live & Encrypt Token")
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://discord.com/developers/applications"))
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Discord Developer Portal")
                        }
                    }
                }

                3 -> item {
                    StudioCard {
                        Text("Step 4: Configure Commands", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Enable or disable any of the 90+ built-in executable Discord commands. You can customize parameters, embeds, cooldowns, and buttons in the Command Builder.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        commands.forEachIndexed { idx, cmd ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        CodePill("/${cmd.name}")
                                        Text(cmd.requiredPermission, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(cmd.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = cmd.enabled,
                                    onCheckedChange = { onToggleCommand(cmd.copy(enabled = it)) }
                                )
                            }
                            if (idx < commands.lastIndex) HorizontalDivider(color = StudioTheme.colors.cardBorder)
                        }
                    }
                }

                4 -> item {
                    StudioCard {
                        Text("Step 5: Enable Modules", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(12.dp))
                        ModuleToggleRow(
                            title = "Welcome & Auto-Role System",
                            description = "Send welcome embeds, banners, goodbye messages, and assign default roles.",
                            checked = welcomeEnabled,
                            onCheckedChange = { welcomeEnabled = it }
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = StudioTheme.colors.cardBorder)
                        ModuleToggleRow(
                            title = "Moderation Shield",
                            description = "Enable anti-spam, anti-link, anti-raid alerts, word filters, and warning escalation.",
                            checked = moderationEnabled,
                            onCheckedChange = { moderationEnabled = it }
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = StudioTheme.colors.cardBorder)
                        ModuleToggleRow(
                            title = "Visual Automation Engine",
                            description = "Run multi-step event workflows for joins, messages, roles, reactions, and schedules.",
                            checked = automationsEnabled,
                            onCheckedChange = { automationsEnabled = it }
                        )
                    }
                }

                5 -> item {
                    val appId = credential?.applicationId?.ifBlank { applicationIdInput } ?: ""
                    val inviteUrl = if (appId.isNotBlank()) {
                        DiscordPermissionFlag.buildOAuth2InviteUrl(appId, permBitfield)
                    } else null

                    StudioCard {
                        Text("Step 6: Least-Privilege Invite Link", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Grant only the permissions your bot actually needs. Calculated bitfield: $permBitfield",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        DiscordPermissionFlag.entries.forEach { flag ->
                            val checked = DiscordPermissionFlag.hasFlag(permBitfield, flag)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        permBitfield = DiscordPermissionFlag.toggleFlag(permBitfield, flag)
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(flag.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(flag.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        if (inviteUrl != null) {
                            CodePill(inviteUrl, modifier = Modifier.fillMaxWidth())
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Discord Invite Link", inviteUrl))
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("wizard_copy_invite_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy Invite")
                                }
                                Button(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(inviteUrl)))
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("wizard_open_invite_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Invite Bot")
                                }
                            }
                        } else {
                            Text(
                                "Connect your Discord Bot Token in Step 3 to generate your OAuth2 invite URL.",
                                color = StudioTheme.colors.idle,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                6 -> item {
                    StudioCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Step 7: Start & Deploy Bot", style = MaterialTheme.typography.titleLarge)
                            runtimeSnapshot?.let { RuntimeStatusBadge(it.status) }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Sync your slash commands with Discord API v10, launch the live on-device Gateway runtime, or export a production-ready Node.js (discord.js) archive.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedButton(
                            onClick = { existingBot?.let { onSyncSlashCommands(it.id) } },
                            enabled = !isBusy && existingBot != null && credential != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("wizard_sync_slash_button")
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sync Slash Commands to Discord")
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = { existingBot?.let { onStartBot(it.id) } },
                            enabled = existingBot != null && credential != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("wizard_start_live_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Start Live Bot Runtime")
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = { existingBot?.let { onExportNodeJs(it.id) } },
                            enabled = existingBot != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("wizard_export_nodejs_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Export Node.js (discord.js) ZIP Bundle")
                        }

                        if (credential == null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "Note: Complete Step 3 with a valid Discord bot token before starting live runtime or syncing commands.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioTheme.colors.idle
                            )
                        }
                    }
                }
            }
        }

        // Bottom Wizard Navigation Bar
        HorizontalDivider(color = StudioTheme.colors.cardBorder)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { if (currentStep > 0) currentStep -= 1 else onClose() },
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (currentStep == 0) "Cancel" else "Previous")
            }

            Button(
                onClick = {
                    when (currentStep) {
                        0 -> {
                            if (botName.trim().length < 2) {
                                validationError = "Enter a bot name (at least 2 characters)."
                                return@Button
                            }
                            if (existingBot == null) {
                                val styleStarterCsv = ReXTerPresets.botStyles
                                    .firstOrNull { it.key == selectedStyle }
                                    ?.starterCommands
                                    ?.takeIf { it.isNotEmpty() }
                                    ?.joinToString(",")
                                if (onCreateBotWithStyle != null) {
                                    onCreateBotWithStyle(botName, botDescription, botPrefix, selectedStyle, rexAvatarId, styleStarterCsv) {
                                        currentStep = 1
                                    }
                                } else {
                                    onCreateBot(botName, botDescription, botPrefix) {
                                        currentStep = 1
                                    }
                                }
                            } else {
                                onUpdateBot(
                                    existingBot.copy(
                                        name = botName.trim(),
                                        description = botDescription.trim(),
                                        commandPrefix = botPrefix.trim().ifEmpty { "!" },
                                        style = selectedStyle,
                                        wizardStepCompleted = maxOf(existingBot.wizardStepCompleted, 1)
                                    )
                                )
                                currentStep = 1
                            }
                        }
                        1 -> {
                            existingBot?.let {
                                onUpdateBot(
                                    it.copy(
                                        rexAvatarId = rexAvatarId,
                                        avatarUri = avatarUri.ifBlank { null },
                                        embedColorHex = embedColorHex.trim().ifBlank { "#00FFFF" },
                                        embedFooterText = embedFooterText.trim().ifBlank { "Made by ReXTer" },
                                        presenceStatus = presenceStatus,
                                        activityType = activityType,
                                        activityText = activityText.trim().ifEmpty { "Made with ReXTer" },
                                        wizardStepCompleted = maxOf(it.wizardStepCompleted, 2)
                                    )
                                )
                            }
                            currentStep = 2
                        }
                        4 -> {
                            existingBot?.let {
                                onUpdateBot(
                                    it.copy(
                                        welcomeEnabled = welcomeEnabled,
                                        moderationEnabled = moderationEnabled,
                                        automationsEnabled = automationsEnabled,
                                        wizardStepCompleted = maxOf(it.wizardStepCompleted, 5)
                                    )
                                )
                            }
                            currentStep = 5
                        }
                        5 -> {
                            existingBot?.let {
                                onUpdateBot(
                                    it.copy(
                                        permissionsBitfield = permBitfield,
                                        wizardStepCompleted = maxOf(it.wizardStepCompleted, 6)
                                    )
                                )
                            }
                            currentStep = 6
                        }
                        6 -> onClose()
                        else -> currentStep = (currentStep + 1).coerceAtMost(6)
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("wizard_next_button")
            ) {
                Text(if (currentStep == 6) "Finish" else "Save & Next")
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = if (currentStep == 6) Icons.Rounded.CheckCircle else Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ModuleToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
