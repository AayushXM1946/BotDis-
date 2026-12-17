package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.BotProjectEntity
import com.example.data.local.DiscordServerEntity
import com.example.data.local.MusicConfigEntity
import com.example.data.local.MusicPlaylistEntity
import com.example.data.model.MusicFilterPreset
import com.example.data.model.MusicTrackSpec
import com.example.data.model.StudioJson
import com.example.runtime.DiscordVoiceStatus
import com.example.runtime.GuildMusicState
import com.example.runtime.LegalMusicPlayerEngine
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard

/**
 * Dedicated screen for Section 11 (Legally Compliant Advanced Music Bot Module).
 * Streams legal HTTPS audio directly into Discord Server Voice Channels via Gateway OP 4 + Voice Gateway v8
 * (and supports optional Phone Monitor preview or official YouTube IFrame Embed preview).
 */
@Composable
fun MusicStudioScreen(
    bot: BotProjectEntity,
    servers: List<DiscordServerEntity>,
    config: MusicConfigEntity?,
    playlists: List<MusicPlaylistEntity>,
    guildQueues: Map<String, GuildMusicState>,
    musicEngine: LegalMusicPlayerEngine,
    isBusy: Boolean,
    onJoinVoiceChannel: (String, String) -> Unit,
    onLeaveVoiceChannel: (String) -> Unit,
    onPlayUrl: (String, String, String?) -> Unit,
    onSendNowPlaying: (String, String) -> Unit,
    onSaveConfig: (MusicConfigEntity) -> Unit,
    onSavePlaylist: (MusicPlaylistEntity) -> Unit,
    onDeletePlaylist: (Long) -> Unit
) {
    val cfg = config ?: MusicConfigEntity(botId = bot.id)
    var selectedGuildId by remember(servers) { mutableStateOf(servers.firstOrNull()?.guildId ?: "default") }
    val selectedServer = remember(servers, selectedGuildId) { servers.firstOrNull { it.guildId == selectedGuildId } }
    val serverChannels = remember(selectedServer?.channelsJson) {
        selectedServer?.let { StudioJson.decodeChannels(it.channelsJson) }.orEmpty()
    }
    val voiceChannels = remember(serverChannels) { serverChannels.filter { it.type == 2 || it.type == 13 } }
    val state = guildQueues[selectedGuildId] ?: GuildMusicState(guildId = selectedGuildId, volume = cfg.defaultVolume)

    var selectedVoiceChannelId by remember(selectedGuildId, voiceChannels) {
        mutableStateOf(state.connectedVoiceChannelId ?: voiceChannels.firstOrNull()?.id.orEmpty())
    }
    var streamToDiscordVc by remember(selectedGuildId) { mutableStateOf(selectedGuildId != "default") }

    var streamUrlInput by remember { mutableStateOf("") }
    var discordChannelId by remember { mutableStateOf("") }
    var djRoleId by remember(cfg) { mutableStateOf(cfg.djRoleId) }
    var idleMinutes by remember(cfg) { mutableStateOf(cfg.idleDisconnectMinutes.toString()) }
    var defaultVolume by remember(cfg) { mutableFloatStateOf(cfg.defaultVolume.toFloat()) }
    var musicEnabled by remember(cfg) { mutableStateOf(cfg.enabled) }

    var newPlaylistName by remember { mutableStateOf("") }
    var newPlaylistUrl by remember { mutableStateOf("") }

    val all17Commands = listOf(
        "/play", "/join", "/leave", "/pause", "/resume", "/skip", "/stop", "/queue", "/nowplaying",
        "/volume", "/loop", "/shuffle", "/clearqueue", "/remove", "/jump",
        "/seek", "/lyrics", "/filters", "/autoplay"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Music Bot Studio",
                subtitle = "Independent per-server audio queues, real legal HTTPS audio playback, Spotify oEmbed metadata, and 17 interactive commands."
            )
        }

        // Server Queue & Voice Channel Selector
        item {
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Discord Server Voice Target", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    CodePill(state.voiceStatus.label)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (servers.isEmpty()) {
                        FilterChip(
                            selected = selectedGuildId == "default",
                            onClick = { selectedGuildId = "default" },
                            label = { Text("Phone Studio Deck") }
                        )
                    } else {
                        servers.forEach { srv ->
                            FilterChip(
                                selected = selectedGuildId == srv.guildId,
                                onClick = { selectedGuildId = srv.guildId },
                                label = { Text(srv.name) }
                            )
                        }
                    }
                }
                if (selectedGuildId != "default") {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = streamToDiscordVc,
                            onClick = { streamToDiscordVc = true },
                            leadingIcon = { Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null) },
                            label = { Text("Discord Server VC") }
                        )
                        FilterChip(
                            selected = !streamToDiscordVc,
                            onClick = { streamToDiscordVc = false },
                            leadingIcon = { Icon(Icons.Rounded.Headset, contentDescription = null) },
                            label = { Text("Phone Monitor") }
                        )
                    }
                    if (voiceChannels.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            voiceChannels.forEach { vc ->
                                val prefix = if (vc.type == 13) "Stage:" else "VC:"
                                FilterChip(
                                    selected = selectedVoiceChannelId == vc.id,
                                    onClick = { selectedVoiceChannelId = vc.id },
                                    label = { Text("$prefix ${vc.name}") }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = selectedVoiceChannelId,
                            onValueChange = { selectedVoiceChannelId = it },
                            label = { Text("Discord Voice Channel ID") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.voiceStatus == DiscordVoiceStatus.CONNECTED) {
                            OutlinedButton(
                                onClick = { onLeaveVoiceChannel(selectedGuildId) },
                                enabled = !isBusy,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.CallEnd, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Leave")
                            }
                        } else {
                            Button(
                                onClick = {
                                    if (selectedVoiceChannelId.isNotBlank()) {
                                        onJoinVoiceChannel(selectedGuildId, selectedVoiceChannelId.trim())
                                    }
                                },
                                enabled = !isBusy && selectedVoiceChannelId.isNotBlank(),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Join VC")
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Running /play <song or HTTPS audio URL> inside your Discord server joins your Voice Channel and streams audio directly to Discord. Use 24/7 Cloud Hosting (includes @discordjs/voice + @snazzah/davey) for DAVE E2EE servers requiring code 4017.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Now Playing Card & Real Audio / Official YouTube Embed Player
        item {
            val context = LocalContext.current
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Now Playing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    CodePill("Loop: ${state.loopMode.label}")
                }
                Spacer(modifier = Modifier.height(8.dp))
                val current = state.currentTrack
                if (current != null) {
                    Text(current.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "${current.artist} • Requested by ${current.requestedBy}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (current.sourceType == "YOUTUBE_EMBED" && current.streamUrl.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        YouTubeOfficialEmbedPlayer(
                            videoId = current.streamUrl,
                            isPaused = state.isPaused,
                            volumePercent = state.volume
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                val watchUri = Uri.parse("https://www.youtube.com/watch?v=${current.streamUrl}")
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, watchUri)) }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open on YouTube")
                        }
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                        val progress = if (state.durationSec > 0) (state.positionSec.toFloat() / state.durationSec.toFloat()).coerceIn(0f, 1f) else 0f
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(LegalMusicPlayerEngine.formatTime(state.positionSec), style = MaterialTheme.typography.labelSmall)
                            Text(if (state.durationSec > 0) LegalMusicPlayerEngine.formatTime(state.durationSec) else "LIVE", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                } else {
                    Text("No track currently playing in this server queue. Paste a YouTube link or HTTPS audio URL below.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (!state.lastError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(state.lastError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { musicEngine.shuffleQueue(selectedGuildId) }) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle queue")
                    }
                    IconButton(
                        onClick = {
                            if (state.isPlaying && !state.isPaused) musicEngine.pause(selectedGuildId)
                            else musicEngine.resume(selectedGuildId)
                        },
                        modifier = Modifier.testTag("music_play_pause_btn")
                    ) {
                        Icon(
                            if (state.isPlaying && !state.isPaused) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Pause or Resume",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { musicEngine.skip(selectedGuildId) }, modifier = Modifier.testTag("music_skip_btn")) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Skip track")
                    }
                    IconButton(onClick = { musicEngine.stop(selectedGuildId) }, modifier = Modifier.testTag("music_stop_btn")) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Stop playback", tint = MaterialTheme.colorScheme.error)
                    }
                    IconButton(onClick = { musicEngine.cycleOrSetLoop(selectedGuildId) }) {
                        Icon(Icons.Rounded.Repeat, contentDescription = "Cycle loop mode")
                    }
                }

                Text("Volume: ${state.volume}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = state.volume.toFloat(),
                    onValueChange = { musicEngine.setVolume(selectedGuildId, it.toInt()) },
                    valueRange = 0f..100f
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MusicFilterPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = state.filter == preset,
                            onClick = { musicEngine.setFilter(selectedGuildId, preset.name) },
                            label = { Text(preset.label) }
                        )
                    }
                    FilterChip(
                        selected = state.autoplay,
                        onClick = { musicEngine.toggleAutoplay(selectedGuildId) },
                        label = { Text("Autoplay") }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = streamUrlInput,
                    onValueChange = { streamUrlInput = it },
                    label = { Text("YouTube / YouTube Music URL, Direct Audio URL, or Spotify Link") },
                    placeholder = { Text("https://youtu.be/... or https://.../track.mp3") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("music_url_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            if (streamUrlInput.isNotBlank()) {
                                val targetVc = if (streamToDiscordVc && selectedGuildId != "default") {
                                    selectedVoiceChannelId.trim().takeIf { it.isNotBlank() }
                                } else null
                                onPlayUrl(selectedGuildId, streamUrlInput.trim(), targetVc)
                                streamUrlInput = ""
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("music_enqueue_btn")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (streamToDiscordVc && selectedGuildId != "default") "Play in Server VC" else "Play Preview")
                    }
                    OutlinedButton(
                        onClick = { musicEngine.clearQueue(selectedGuildId) },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.ClearAll, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = discordChannelId,
                        onValueChange = { discordChannelId = it },
                        label = { Text("Discord Channel ID for Controller Embed") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onSendNowPlaying(selectedGuildId, discordChannelId.trim()) },
                        enabled = !isBusy,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Post")
                    }
                }
            }
        }

        // Queue list
        if (state.queue.isNotEmpty()) {
            item {
                Text("Up Next in Queue (${state.queue.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            items(state.queue.indices.toList(), key = { idx -> "${state.queue[idx].id}_$idx" }) { idx ->
                val tr = state.queue[idx]
                StudioCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${idx + 1}. ${tr.title}", fontWeight = FontWeight.SemiBold)
                            Text("${tr.artist} • by ${tr.requestedBy}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { musicEngine.jumpToTrack(selectedGuildId, idx + 1) }) {
                            Text("Jump")
                        }
                        IconButton(onClick = { musicEngine.removeTrack(selectedGuildId, idx + 1) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove track", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Personal Playlists
        item {
            StudioCard {
                Text("Personal Playlists (${playlists.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = newPlaylistUrl,
                    onValueChange = { newPlaylistUrl = it },
                    label = { Text("Initial Legal HTTPS Audio URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (newPlaylistName.isNotBlank() && newPlaylistUrl.isNotBlank()) {
                            val track = MusicTrackSpec(
                                id = "pl_${System.currentTimeMillis() % 10000}",
                                title = newPlaylistName.trim(),
                                artist = "Playlist Track",
                                streamUrl = newPlaylistUrl.trim()
                            )
                            onSavePlaylist(
                                MusicPlaylistEntity(
                                    botId = bot.id,
                                    ownerName = "Studio",
                                    name = newPlaylistName.trim(),
                                    tracksJson = StudioJson.encodeTracks(listOf(track))
                                )
                            )
                            newPlaylistName = ""
                            newPlaylistUrl = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Personal Playlist")
                }
                playlists.forEach { pl ->
                    val tracks = remember(pl.tracksJson) { StudioJson.decodeTracks(pl.tracksJson) }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, fontWeight = FontWeight.SemiBold)
                            Text("${tracks.size} track(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = {
                            val targetVc = if (streamToDiscordVc && selectedGuildId != "default") {
                                selectedVoiceChannelId.trim().takeIf { it.isNotBlank() }
                            } else null
                            tracks.firstOrNull()?.streamUrl?.takeIf { it.isNotBlank() }?.let { onPlayUrl(selectedGuildId, it, targetVc) }
                        }) { Text("Play") }
                        IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete playlist", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // DJ Permissions & Idle Disconnect Config
        item {
            StudioCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Music Module Enabled", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Switch(checked = musicEnabled, onCheckedChange = { musicEnabled = it })
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = djRoleId,
                        onValueChange = { djRoleId = it },
                        label = { Text("DJ Role ID (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = idleMinutes,
                        onValueChange = { idleMinutes = it.filter(Char::isDigit) },
                        label = { Text("Idle Disconnect (m)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Default Start Volume: ${defaultVolume.toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(value = defaultVolume, onValueChange = { defaultVolume = it }, valueRange = 10f..100f)
                Button(
                    onClick = {
                        onSaveConfig(
                            MusicConfigEntity(
                                botId = bot.id,
                                enabled = musicEnabled,
                                defaultVolume = defaultVolume.toInt(),
                                djRoleId = djRoleId.trim(),
                                idleDisconnectMinutes = idleMinutes.toIntOrNull()?.coerceIn(1, 60) ?: 5,
                                autoplayEnabled = state.autoplay,
                                defaultFilter = state.filter.name
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Music Settings")
                }
            }
        }

        // 17 Commands Reference
        item {
            StudioCard {
                Text("17 Live Discord Music Commands", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    all17Commands.forEach { cmd -> CodePill(cmd) }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

/**
 * Visible, YouTube ToS-compliant Official YouTube IFrame Player.
 * Strictly validates the 11-character video ID, blocks untrusted navigations, disables file access,
 * and pauses automatically when the screen goes to background.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeOfficialEmbedPlayer(
    videoId: String,
    isPaused: Boolean,
    volumePercent: Int
) {
    val safeId = remember(videoId) {
        videoId.takeIf { Regex("^[A-Za-z0-9_-]{11}$").matches(it) }
    } ?: return

    val lifecycleOwner = LocalLifecycleOwner.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadedVideoId by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner, safeId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    webViewRef?.evaluateJavascript("if(window.ytPlayer && window.ytPlayer.pauseVideo){window.ytPlayer.pauseVideo();}", null)
                    webViewRef?.onPause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    webViewRef?.onResume()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            webViewRef?.stopLoading()
            webViewRef?.onPause()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    val playerHtml = remember(safeId) {
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0">
          <style>
            html, body { margin:0; padding:0; width:100%; height:100%; background:#000; overflow:hidden; }
            #player { width:100%; height:100%; }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script src="https://www.youtube.com/iframe_api"></script>
          <script>
            var ytPlayer;
            function onYouTubeIframeAPIReady() {
              ytPlayer = new YT.Player('player', {
                videoId: '$safeId',
                playerVars: { autoplay: 1, playsinline: 1, rel: 0, modestbranding: 1, origin: 'https://www.youtube-nocookie.com' },
                events: {
                  onReady: function(e) { e.target.playVideo(); }
                }
              });
            }
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(12.dp))
            .testTag("youtube_official_embed_player"),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val host = request?.url?.host?.lowercase().orEmpty()
                        val allowed = host.endsWith("youtube-nocookie.com") ||
                            host.endsWith("youtube.com") ||
                            host.endsWith("youtu.be")
                        return !allowed
                    }
                }
                loadedVideoId = safeId
                loadDataWithBaseURL("https://www.youtube-nocookie.com", playerHtml, "text/html", "UTF-8", null)
                webViewRef = this
            }
        },
        update = { wv ->
            webViewRef = wv
            if (loadedVideoId != safeId) {
                loadedVideoId = safeId
                wv.loadDataWithBaseURL("https://www.youtube-nocookie.com", playerHtml, "text/html", "UTF-8", null)
            } else {
                val cmd = if (isPaused) "pauseVideo" else "playVideo"
                val vol = volumePercent.coerceIn(0, 100)
                wv.evaluateJavascript(
                    "if(window.ytPlayer){ if(window.ytPlayer.$cmd){window.ytPlayer.$cmd();} if(window.ytPlayer.setVolume){window.ytPlayer.setVolume($vol);} }",
                    null
                )
            }
        }
    )
}
