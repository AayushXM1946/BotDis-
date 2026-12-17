package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BotCredentialEntity
import com.example.data.local.BotProjectEntity
import com.example.data.model.BotActivityType
import com.example.data.model.BotPresenceStatus
import com.example.data.model.ReXTerPresets
import com.example.runtime.BotRuntimeSnapshot
import com.example.runtime.RuntimeConnectionStatus
import com.example.ui.components.BotAvatarView
import com.example.ui.components.CodePill
import com.example.ui.components.RexMascotCrest
import com.example.ui.components.RuntimeStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.theme.StudioTheme
import java.io.ByteArrayOutputStream
import kotlin.math.min

/**
 * Tab 2 ("Bot") — Focused strictly on managing MY Discord Bot:
 * Avatar, Banner, Username, App Description (synced live to Discord via PATCH /users/@me),
 * Live Presence/Activity (OP 3), Runtime Start/Stop/Restart, and Uptime Alerts.
 * Never modifies Discord server metadata.
 */
@Composable
fun BotControlCenterScreen(
    bot: BotProjectEntity?,
    credential: BotCredentialEntity?,
    runtime: BotRuntimeSnapshot?,
    isBusy: Boolean,
    focusPresenceOnly: Boolean = false,
    onStartBot: (Long) -> Unit,
    onStopBot: (Long) -> Unit,
    onRestartBot: (Long) -> Unit,
    onSaveAndSyncProfile: (
        bot: BotProjectEntity,
        name: String,
        description: String,
        prefix: String,
        avatarDataUri: String?,
        bannerDataUri: String?,
        localAvatarUri: String?,
        localBannerUri: String?
    ) -> Unit,
    onUpdatePresenceLive: (BotProjectEntity) -> Unit,
    onOpenWizard: () -> Unit,
    onOpenCloudHosting: () -> Unit
) {
    if (bot == null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StudioCard {
                    Text("No Bot Project Selected", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Create your Discord bot project first to customize its profile, avatar, live presence, and 24/7 cloud hosting.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onOpenWizard, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create Bot in Wizard")
                    }
                }
            }
        }
        return
    }

    val context = LocalContext.current
    val rt = runtime ?: BotRuntimeSnapshot(botId = bot.id)
    val isRunning = rt.status == RuntimeConnectionStatus.ONLINE || rt.status == RuntimeConnectionStatus.CONNECTING

    var botName by remember(bot.id, bot.name) { mutableStateOf(bot.name) }
    var botDesc by remember(bot.id, bot.description) { mutableStateOf(bot.description) }
    var botPrefix by remember(bot.id, bot.commandPrefix) { mutableStateOf(bot.commandPrefix) }
    var botStyle by remember(bot.id, bot.style) { mutableStateOf(bot.style) }
    var rexAvatarId by remember(bot.id, bot.rexAvatarId) { mutableStateOf(bot.rexAvatarId) }
    var embedColorHex by remember(bot.id, bot.embedColorHex) { mutableStateOf(bot.embedColorHex) }
    var embedFooterText by remember(bot.id, bot.embedFooterText) { mutableStateOf(bot.embedFooterText) }
    var pendingAvatarUri by remember(bot.id, bot.avatarUri) { mutableStateOf(bot.avatarUri) }
    var pendingAvatarDataUri by remember(bot.id) { mutableStateOf<String?>(null) }
    var pendingBannerUri by remember(bot.id, bot.bannerUri) { mutableStateOf(bot.bannerUri) }
    var pendingBannerDataUri by remember(bot.id) { mutableStateOf<String?>(null) }

    var presenceStatus by remember(bot.id, bot.presenceStatus) { mutableStateOf(bot.presenceStatus) }
    var activityType by remember(bot.id, bot.activityType) { mutableIntStateOf(bot.activityType) }
    var activityText by remember(bot.id, bot.activityText) { mutableStateOf(bot.activityText) }
    var uptimeAlerts by remember(bot.id, bot.uptimeAlertEnabled) { mutableStateOf(bot.uptimeAlertEnabled) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            pendingAvatarUri = uri.toString()
            pendingAvatarDataUri = encodeCroppedImageDataUri(context, uri, squareCrop = true, maxDim = 256)
        }
    }

    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            pendingBannerUri = uri.toString()
            pendingBannerDataUri = encodeCroppedImageDataUri(context, uri, squareCrop = false, maxDim = 600)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = if (focusPresenceOnly) "Bot Activity & Presence" else "My Discord Bot Control Center",
                subtitle = "Customize only your Discord bot's identity, avatar, live status, and runtime—server names and channels are never altered."
            )
        }

        // Bot Live Identity & Runtime Card
        item {
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BotAvatarView(
                        avatarUrl = pendingAvatarUri ?: credential?.verifiedAvatarUrl,
                        botName = bot.name,
                        size = 56.dp,
                        statusDotColor = when (rt.status) {
                            RuntimeConnectionStatus.ONLINE -> StudioTheme.colors.online
                            RuntimeConnectionStatus.CONNECTING,
                            RuntimeConnectionStatus.RECONNECTING -> StudioTheme.colors.idle
                            RuntimeConnectionStatus.ERROR -> StudioTheme.colors.dnd
                            RuntimeConnectionStatus.OFFLINE -> StudioTheme.colors.offline
                        }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(bot.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            credential?.verifiedUsername?.let { "@$it • App ${credential.applicationId}" }
                                ?: "Discord token not linked yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RuntimeStatusBadge(status = rt.status)
                            if (rt.latencyMs > 0) CodePill("${rt.latencyMs}ms")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isRunning) {
                        Button(
                            onClick = { onStopBot(bot.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("bot_stop_btn")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Stop")
                        }
                        OutlinedButton(
                            onClick = { onRestartBot(bot.id) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Restart")
                        }
                    } else {
                        Button(
                            onClick = { onStartBot(bot.id) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("bot_start_btn")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Start Runtime")
                        }
                        OutlinedButton(
                            onClick = onOpenCloudHosting,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("bot_open_cloud_btn")
                        ) {
                            Icon(Icons.Rounded.Cloud, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("24/7 Cloud")
                        }
                    }
                }
            }
        }

        if (!focusPresenceOnly) {
            // Bot Profile & Appearance Editor (Avatar via Photo Picker + Square Crop, Username, Bio)
            item {
                StudioCard {
                    Text("Bot Profile & Branding (Synced to Discord)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pick_bot_avatar_btn")
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (pendingAvatarDataUri != null) "Avatar Ready" else "Pick Avatar")
                        }
                        OutlinedButton(
                            onClick = {
                                bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pick_bot_banner_btn")
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (pendingBannerDataUri != null) "Banner Ready" else "Pick Banner")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("20 Ready ReXTer T-Rex Avatars", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ReXTerPresets.twentyRexAvatars, key = { it.id }) { preset ->
                            val selected = pendingAvatarUri == "${ReXTerPresets.AVATAR_URI_PREFIX}${preset.id}" ||
                                (pendingAvatarUri.isNullOrBlank() && rexAvatarId == preset.id)
                            androidx.compose.material3.Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = if (selected) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .clickable {
                                        rexAvatarId = preset.id
                                        pendingAvatarUri = "${ReXTerPresets.AVATAR_URI_PREFIX}${preset.id}"
                                        pendingAvatarDataUri = null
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
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Bot Style", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ReXTerPresets.botStyles) { st ->
                            FilterChip(
                                selected = botStyle == st.key,
                                onClick = {
                                    botStyle = st.key
                                    embedColorHex = st.embedColorHex
                                },
                                label = { Text(st.label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = botName,
                        onValueChange = { botName = it.take(32) },
                        label = { Text("Bot Username (Discord Display Handle)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("bot_profile_name_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = botDesc,
                        onValueChange = { botDesc = it.take(400) },
                        label = { Text("Bot Application Bio / About Me") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("bot_profile_desc_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = botPrefix,
                        onValueChange = { botPrefix = it.take(5) },
                        label = { Text("Default Command Prefix") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = embedColorHex,
                            onValueChange = { embedColorHex = it.take(7) },
                            label = { Text("Embed Accent Color") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = embedFooterText,
                            onValueChange = { embedFooterText = it.take(64) },
                            label = { Text("Embed Footer Text") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            onSaveAndSyncProfile(
                                bot.copy(
                                    style = botStyle,
                                    rexAvatarId = rexAvatarId,
                                    embedColorHex = embedColorHex.trim().ifBlank { "#00FFFF" },
                                    embedFooterText = embedFooterText.trim().ifBlank { "Made by ReXTer" }
                                ),
                                botName,
                                botDesc,
                                botPrefix,
                                pendingAvatarDataUri,
                                pendingBannerDataUri,
                                pendingAvatarUri,
                                pendingBannerUri
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_sync_bot_profile_btn")
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save & Push Bot Profile to Discord")
                    }
                }
            }
        }

        // Presence, Activity & Uptime Monitoring Card
        item {
            StudioCard {
                Text("Presence & Live Activity (Gateway OP 3)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Online Status", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BotPresenceStatus.entries) { st ->
                        FilterChip(
                            selected = presenceStatus == st.apiValue,
                            onClick = { presenceStatus = st.apiValue },
                            label = { Text(st.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Activity Type", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BotActivityType.entries) { act ->
                        FilterChip(
                            selected = activityType == act.apiCode,
                            onClick = { activityType = act.apiCode },
                            label = { Text(act.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = activityText,
                    onValueChange = { activityText = it.take(128) },
                    label = { Text("Activity Text (e.g. /help | Cloud Hosted)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bot_activity_text_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Uptime Disconnection Alerts", style = MaterialTheme.typography.titleSmall)
                            Text("Record urgent alert logs if Gateway disconnects unexpectedly", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(checked = uptimeAlerts, onCheckedChange = { uptimeAlerts = it })
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        onUpdatePresenceLive(
                            bot.copy(
                                presenceStatus = presenceStatus,
                                activityType = activityType,
                                activityText = activityText.trim(),
                                uptimeAlertEnabled = uptimeAlerts
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("update_presence_live_btn")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply Live Status & Activity")
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

private fun encodeCroppedImageDataUri(
    context: Context,
    uri: Uri,
    squareCrop: Boolean,
    maxDim: Int
): String? {
    return runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
        val cropped = if (squareCrop) {
            val side = min(raw.width, raw.height)
            val x = (raw.width - side) / 2
            val y = (raw.height - side) / 2
            Bitmap.createBitmap(raw, x, y, side, side)
        } else {
            val targetHeight = (raw.width * 9) / 16
            if (targetHeight in 1..raw.height) {
                val y = (raw.height - targetHeight) / 2
                Bitmap.createBitmap(raw, 0, y, raw.width, targetHeight)
            } else {
                raw
            }
        }
        val scale = (maxDim.toFloat() / maxOf(cropped.width, cropped.height)).coerceAtMost(1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                cropped,
                (cropped.width * scale).toInt().coerceAtLeast(1),
                (cropped.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            cropped
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        "data:image/png;base64,$b64"
    }.getOrNull()
}
