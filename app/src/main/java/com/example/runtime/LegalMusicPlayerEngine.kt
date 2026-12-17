package com.example.runtime

import android.media.AudioAttributes
import android.media.MediaPlayer
import com.example.data.model.MusicFilterPreset
import com.example.data.model.MusicLoopMode
import com.example.data.model.MusicTrackSpec
import com.example.discord.DiscordRestClient
import com.example.security.EncryptedTokenVault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class GuildMusicState(
    val guildId: String,
    val currentTrack: MusicTrackSpec? = null,
    val queue: List<MusicTrackSpec> = emptyList(),
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val volume: Int = 75,
    val loopMode: MusicLoopMode = MusicLoopMode.OFF,
    val filter: MusicFilterPreset = MusicFilterPreset.NONE,
    val autoplay: Boolean = false,
    val positionSec: Int = 0,
    val durationSec: Int = 0,
    val connectedVoiceChannelId: String? = null,
    val voiceStatus: DiscordVoiceStatus = DiscordVoiceStatus.DISCONNECTED,
    val lastError: String? = null
)

sealed interface MusicSourceResolution {
    data class PlayableTrack(val track: MusicTrackSpec) : MusicSourceResolution
    data class MetadataOnly(val track: MusicTrackSpec, val notice: String) : MusicSourceResolution
    data class Unsupported(val reason: String) : MusicSourceResolution
}

sealed interface VcPlaybackResult {
    data class Streaming(val state: GuildMusicState, val channelId: String) : VcPlaybackResult
    data class Queued(val state: GuildMusicState, val position: Int) : VcPlaybackResult
    data class DaveRequired(val state: GuildMusicState, val message: String) : VcPlaybackResult
    data class Failed(val message: String) : VcPlaybackResult
}

/**
 * Legally compliant multi-guild Music Engine supporting:
 * 1) Direct Discord Server Voice Channel streaming via Voice Gateway v8 + UDP AEAD (`aead_aes256_gcm_rtpsize`) + Concentus Opus.
 * 2) Optional in-app Studio Phone Monitor via Android MediaPlayer / official YouTube IFrame Embed.
 * Never bypasses DRM or extracts unauthorized YouTube/Spotify audio streams.
 */
class LegalMusicPlayerEngine(
    private val restClient: DiscordRestClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _guildQueues = MutableStateFlow<Map<String, GuildMusicState>>(emptyMap())
    val guildQueues: StateFlow<Map<String, GuildMusicState>> = _guildQueues.asStateFlow()

    @Volatile
    var voiceBridge: DiscordVoiceBridge? = null

    private val voiceClients = ConcurrentHashMap<String, DiscordVoiceClient>()

    private var activeMediaPlayer: MediaPlayer? = null
    private var activeAudioGuildId: String? = null
    private var progressJob: Job? = null

    private val supportedAudioExtensions = listOf(".mp3", ".ogg", ".opus", ".wav", ".aac", ".m4a", ".flac", ".m3u8")

    suspend fun resolveLegalSource(query: String, requestedBy: String): MusicSourceResolution {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return MusicSourceResolution.Unsupported("Provide a song search query or a direct legal HTTPS audio URL (MP3/OGG/M4A/WAV/Radio).")
        }

        val lower = trimmed.lowercase()
        // Official YouTube & YouTube Music URLs -> Studio Preview Embed + oEmbed metadata (no unauthorized stream extraction)
        if (lower.contains("youtube.com") || lower.contains("youtu.be") || lower.contains("music.youtube.com")) {
            val videoId = extractYouTubeVideoId(trimmed)
                ?: return MusicSourceResolution.Unsupported(
                    "Invalid YouTube link. Paste a valid YouTube or YouTube Music video URL (e.g. https://youtu.be/VIDEO_ID or https://www.youtube.com/watch?v=VIDEO_ID)."
                )
            val canonicalWatchUrl = "https://www.youtube.com/watch?v=$videoId"
            val meta = restClient.fetchYouTubeOEmbedMetadata(canonicalWatchUrl)
            return MusicSourceResolution.PlayableTrack(
                MusicTrackSpec(
                    id = UUID.randomUUID().toString().take(8),
                    title = meta?.title?.takeIf { it.isNotBlank() } ?: "YouTube Track ($videoId)",
                    artist = meta?.author?.takeIf { it.isNotBlank() } ?: "YouTube",
                    streamUrl = videoId,
                    sourceType = "YOUTUBE_EMBED",
                    thumbnailUrl = meta?.thumbnailUrl?.takeIf { it.isNotBlank() }
                        ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                    durationSec = 0,
                    requestedBy = requestedBy
                )
            )
        }

        // Spotify links: official public oEmbed metadata ONLY (no DRM bypass)
        if (lower.contains("open.spotify.com/")) {
            val validUrl = EncryptedTokenVault.validateHttpsUrl(trimmed)
                ?: return MusicSourceResolution.Unsupported("Invalid Spotify HTTPS URL.")
            val meta = restClient.fetchSpotifyOEmbedMetadata(validUrl)
            return if (meta != null) {
                val track = MusicTrackSpec(
                    id = UUID.randomUUID().toString().take(8),
                    title = meta.title,
                    artist = meta.author,
                    streamUrl = "",
                    sourceType = "SPOTIFY_METADATA",
                    thumbnailUrl = meta.thumbnailUrl,
                    durationSec = 0,
                    requestedBy = requestedBy
                )
                MusicSourceResolution.MetadataOnly(
                    track = track,
                    notice = "Loaded official Spotify metadata for '${meta.title}'. Direct DRM extraction is disabled; search by song name or supply a direct HTTPS audio URL to stream in Discord VC."
                )
            } else {
                MusicSourceResolution.Unsupported("Could not fetch Spotify oEmbed metadata for that link.")
            }
        }

        // Plain-text song search query (not an http/https URL) -> legal Apple iTunes Search API 30s AAC preview
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            val hit = restClient.searchLegalItunesPreview(trimmed)
            return if (hit != null) {
                MusicSourceResolution.PlayableTrack(
                    MusicTrackSpec(
                        id = UUID.randomUUID().toString().take(8),
                        title = hit.title,
                        artist = "${hit.artist} (30s Official Preview)",
                        streamUrl = hit.previewUrl,
                        sourceType = "ITUNES_PREVIEW",
                        thumbnailUrl = hit.thumbnailUrl,
                        durationSec = hit.durationSec,
                        requestedBy = requestedBy
                    )
                )
            } else {
                MusicSourceResolution.Unsupported(
                    "No legal audio stream found for '$trimmed'. Try another song title/artist or paste a direct HTTPS MP3/OGG/M4A/Radio URL."
                )
            }
        }

        // Direct legal HTTPS audio stream validation
        val safeUrl = EncryptedTokenVault.validateHttpsUrl(trimmed)
            ?: return MusicSourceResolution.Unsupported("Unsupported source. Only public HTTPS direct audio streams (MP3, OGG, M4A, WAV, AAC, OPUS, Radio) are permitted.")

        val looksLikeDirectAudio = supportedAudioExtensions.any { lower.substringBefore("?").endsWith(it) } ||
            lower.contains("stream") || lower.contains("radio") || lower.contains("archive.org/download") ||
            lower.contains("soundhelix.com") || lower.contains("itunes.apple.com")

        if (!looksLikeDirectAudio) {
            return MusicSourceResolution.Unsupported(
                "URL does not look like a direct legal audio stream (.mp3, .ogg, .m4a, .wav, .aac, .opus, or verified radio stream). Unauthorized scraping is not allowed."
            )
        }

        val fileTitle = safeUrl.substringAfterLast("/").substringBefore("?")
            .replace("%20", " ")
            .replace("_", " ")
            .replace("-", " ")
            .substringBeforeLast(".")
            .ifBlank { "Live HTTPS Audio Stream" }

        return MusicSourceResolution.PlayableTrack(
            MusicTrackSpec(
                id = UUID.randomUUID().toString().take(8),
                title = fileTitle.replaceFirstChar { it.uppercase() },
                artist = safeUrl.substringAfter("://").substringBefore("/"),
                streamUrl = safeUrl,
                sourceType = "DIRECT_STREAM",
                durationSec = 0,
                requestedBy = requestedBy
            )
        )
    }

    /**
     * Joins a Discord server Voice Channel (or reuses an active voice session in that channel)
     * and streams the track directly into Discord via Voice Gateway v8 + UDP AEAD Opus.
     * Never falls back to playing audio on the Android phone speakers.
     */
    suspend fun enqueueAndPlayInDiscordVc(
        botId: Long,
        guildId: String,
        voiceChannelId: String,
        track: MusicTrackSpec,
        defaultVolume: Int = 75
    ): VcPlaybackResult {
        if (track.sourceType == "YOUTUBE_EMBED" || track.streamUrl.isBlank()) {
            return VcPlaybackResult.Failed(
                "YouTube links cannot be extracted into Discord voice audio due to YouTube Terms of Service. Type `/play <song name>` or pass a direct HTTPS MP3/OGG/M4A/Radio URL instead."
            )
        }

        val existingState = _guildQueues.value[guildId] ?: GuildMusicState(guildId = guildId, volume = defaultVolume)
        val existingClient = voiceClients[guildId]
        val needsConnect = existingClient == null || !existingClient.isReady() || existingClient.channelId != voiceChannelId

        if (needsConnect) {
            when (val outcome = joinVoiceChannel(botId, guildId, voiceChannelId)) {
                is VoiceConnectOutcome.Connected -> Unit
                is VoiceConnectOutcome.DaveRequired -> {
                    val errState = (_guildQueues.value[guildId] ?: existingState).copy(
                        connectedVoiceChannelId = null,
                        voiceStatus = DiscordVoiceStatus.DAVE_REQUIRED,
                        isPlaying = false,
                        lastError = outcome.message
                    )
                    setGuildState(guildId, errState)
                    return VcPlaybackResult.DaveRequired(errState, outcome.message)
                }
                is VoiceConnectOutcome.Failed -> {
                    val errState = (_guildQueues.value[guildId] ?: existingState).copy(
                        voiceStatus = DiscordVoiceStatus.ERROR,
                        isPlaying = false,
                        lastError = outcome.message
                    )
                    setGuildState(guildId, errState)
                    return VcPlaybackResult.Failed(outcome.message)
                }
            }
        }

        releaseMediaPlayer() // Never double-play locally on phone speakers while streaming to Discord VC

        val current = _guildQueues.value[guildId] ?: existingState
        return if (current.currentTrack == null) {
            val updated = current.copy(
                currentTrack = track,
                isPlaying = true,
                isPaused = false,
                positionSec = 0,
                durationSec = track.durationSec,
                connectedVoiceChannelId = voiceChannelId,
                voiceStatus = DiscordVoiceStatus.CONNECTED,
                lastError = null
            )
            setGuildState(guildId, updated)
            voiceClients[guildId]?.startStreamingTrack(track, updated.volume, updated.filter)
            VcPlaybackResult.Streaming(updated, voiceChannelId)
        } else {
            val updated = current.copy(
                queue = current.queue + track,
                connectedVoiceChannelId = voiceChannelId,
                voiceStatus = DiscordVoiceStatus.CONNECTED,
                lastError = null
            )
            setGuildState(guildId, updated)
            VcPlaybackResult.Queued(updated, updated.queue.size)
        }
    }

    suspend fun joinVoiceChannel(
        botId: Long,
        guildId: String,
        channelId: String
    ): VoiceConnectOutcome {
        val bridge = voiceBridge ?: return VoiceConnectOutcome.Failed("Bot voice bridge is unavailable.")
        val existingClient = voiceClients[guildId]
        if (existingClient != null && existingClient.isReady() && existingClient.channelId == channelId) {
            return VoiceConnectOutcome.Connected(channelId)
        }

        updateGuildState(guildId) {
            it.copy(voiceStatus = DiscordVoiceStatus.CONNECTING, lastError = null)
        }
        existingClient?.close()
        voiceClients.remove(guildId)

        val handshakeRes = bridge.joinVoiceChannel(botId, guildId, channelId)
        val handshake = handshakeRes.getOrElse { err ->
            val msg = err.message ?: "Unable to join voice channel #$channelId."
            updateGuildState(guildId) {
                it.copy(voiceStatus = DiscordVoiceStatus.ERROR, connectedVoiceChannelId = null, lastError = msg)
            }
            return VoiceConnectOutcome.Failed(msg)
        }

        val client = DiscordVoiceClient(
            okHttpClient = restClient.okHttpClient,
            guildId = guildId,
            channelId = channelId,
            onTrackFinished = { gid -> scope.launch { skip(gid) } },
            onDurationKnown = { gid, durSec ->
                updateGuildState(gid) { st -> st.copy(durationSec = durSec) }
            },
            onProgressSec = { gid, sec ->
                updateGuildState(gid) { st -> st.copy(positionSec = sec) }
            },
            onStatusUpdate = { gid, status, errMsg ->
                updateGuildState(gid) { st ->
                    st.copy(
                        voiceStatus = status,
                        connectedVoiceChannelId = if (status == DiscordVoiceStatus.CONNECTED || status == DiscordVoiceStatus.CONNECTING) channelId else null,
                        lastError = errMsg ?: if (status == DiscordVoiceStatus.CONNECTED) null else st.lastError
                    )
                }
            }
        )

        val outcome = client.connect(handshake)
        if (outcome is VoiceConnectOutcome.Connected) {
            voiceClients[guildId] = client
            updateGuildState(guildId) {
                it.copy(
                    connectedVoiceChannelId = channelId,
                    voiceStatus = DiscordVoiceStatus.CONNECTED,
                    lastError = null
                )
            }
        } else {
            client.close()
            if (outcome is VoiceConnectOutcome.DaveRequired) {
                runCatching { bridge.leaveVoiceChannel(botId, guildId) }
            }
        }
        return outcome
    }

    suspend fun leaveVoiceChannel(botId: Long?, guildId: String) {
        stop(guildId)
        voiceClients.remove(guildId)?.close()
        val resolvedBotId = botId ?: voiceBridge?.getActiveBotIdForGuild(guildId)
        if (resolvedBotId != null) {
            runCatching { voiceBridge?.leaveVoiceChannel(resolvedBotId, guildId) }
        }
        updateGuildState(guildId) {
            it.copy(
                connectedVoiceChannelId = null,
                voiceStatus = DiscordVoiceStatus.DISCONNECTED
            )
        }
    }

    fun onVoiceDisconnected(guildId: String) {
        voiceClients.remove(guildId)?.close()
        updateGuildState(guildId) {
            it.copy(
                connectedVoiceChannelId = null,
                voiceStatus = DiscordVoiceStatus.DISCONNECTED,
                isPlaying = false,
                isPaused = false
            )
        }
    }

    fun onBotRuntimeStopped(guildId: String) {
        stop(guildId)
        onVoiceDisconnected(guildId)
    }

    /**
     * Local Studio Phone Monitor playback (when user explicitly selects "Phone Studio Monitor" inside MusicStudioScreen).
     */
    fun enqueueAndPlay(guildId: String, track: MusicTrackSpec, defaultVolume: Int = 75): GuildMusicState {
        val current = _guildQueues.value[guildId] ?: GuildMusicState(guildId = guildId, volume = defaultVolume)
        val updated = if (current.currentTrack == null) {
            current.copy(currentTrack = track, isPlaying = true, isPaused = false, positionSec = 0, durationSec = track.durationSec, lastError = null)
        } else {
            current.copy(queue = current.queue + track, lastError = null)
        }
        setGuildState(guildId, updated)
        if (current.currentTrack == null) {
            val vcClient = voiceClients[guildId]
            if (vcClient != null && vcClient.isReady() && track.sourceType != "YOUTUBE_EMBED" && track.streamUrl.isNotBlank()) {
                releaseMediaPlayer()
                vcClient.startStreamingTrack(track, updated.volume, updated.filter)
            } else if (track.sourceType == "YOUTUBE_EMBED") {
                releaseMediaPlayer()
            } else if (track.streamUrl.isNotBlank()) {
                startRealAudioPlayback(guildId, track, updated.volume)
            }
        }
        return updated
    }

    fun pause(guildId: String): Boolean {
        val state = _guildQueues.value[guildId] ?: return false
        if (!state.isPlaying || state.isPaused) return false
        voiceClients[guildId]?.takeIf { it.isReady() }?.pause()
        if (activeAudioGuildId == guildId) {
            runCatching { activeMediaPlayer?.pause() }
        }
        setGuildState(guildId, state.copy(isPaused = true))
        return true
    }

    fun resume(guildId: String): Boolean {
        val state = _guildQueues.value[guildId] ?: return false
        if (state.currentTrack == null) return false
        val vcClient = voiceClients[guildId]
        if (vcClient != null && vcClient.isReady() && state.currentTrack.sourceType != "YOUTUBE_EMBED") {
            vcClient.resume()
        } else if (state.currentTrack.sourceType == "YOUTUBE_EMBED") {
            releaseMediaPlayer()
        } else if (activeAudioGuildId == guildId) {
            runCatching { activeMediaPlayer?.start() }
        } else if (state.currentTrack.streamUrl.isNotBlank()) {
            startRealAudioPlayback(guildId, state.currentTrack, state.volume)
        }
        setGuildState(guildId, state.copy(isPlaying = true, isPaused = false))
        return true
    }

    fun skip(guildId: String): MusicTrackSpec? {
        val state = _guildQueues.value[guildId] ?: return null
        val finished = state.currentTrack
        val nextQueue = state.queue.toMutableList()

        val nextTrack = when {
            state.loopMode == MusicLoopMode.TRACK && finished != null -> finished
            nextQueue.isNotEmpty() -> {
                val popped = nextQueue.removeAt(0)
                if (state.loopMode == MusicLoopMode.QUEUE && finished != null) {
                    nextQueue.add(finished)
                }
                popped
            }
            state.loopMode == MusicLoopMode.QUEUE && finished != null -> finished
            else -> null
        }

        if (nextTrack == null) {
            stop(guildId)
            return null
        }
        val updated = state.copy(
            currentTrack = nextTrack,
            queue = nextQueue,
            isPlaying = true,
            isPaused = false,
            positionSec = 0,
            durationSec = nextTrack.durationSec,
            lastError = null
        )
        setGuildState(guildId, updated)
        val vcClient = voiceClients[guildId]
        if (vcClient != null && vcClient.isReady() && nextTrack.sourceType != "YOUTUBE_EMBED" && nextTrack.streamUrl.isNotBlank()) {
            releaseMediaPlayer()
            vcClient.startStreamingTrack(nextTrack, updated.volume, updated.filter)
        } else if (nextTrack.sourceType == "YOUTUBE_EMBED") {
            releaseMediaPlayer()
        } else if (nextTrack.streamUrl.isNotBlank()) {
            startRealAudioPlayback(guildId, nextTrack, updated.volume)
        }
        return nextTrack
    }

    fun stop(guildId: String) {
        voiceClients[guildId]?.stopStreamingOnly()
        if (activeAudioGuildId == guildId) {
            releaseMediaPlayer()
        }
        val prev = _guildQueues.value[guildId] ?: GuildMusicState(guildId = guildId)
        setGuildState(
            guildId,
            prev.copy(
                currentTrack = null,
                queue = emptyList(),
                isPlaying = false,
                isPaused = false,
                positionSec = 0,
                durationSec = 0
            )
        )
    }

    fun setVolume(guildId: String, level: Int): Int {
        val clamped = level.coerceIn(0, 100)
        val prev = _guildQueues.value[guildId] ?: GuildMusicState(guildId = guildId)
        setGuildState(guildId, prev.copy(volume = clamped))
        voiceClients[guildId]?.setVolume(clamped)
        if (activeAudioGuildId == guildId) {
            val scalar = clamped / 100f
            runCatching { activeMediaPlayer?.setVolume(scalar, scalar) }
        }
        return clamped
    }

    fun cycleOrSetLoop(guildId: String, requestedMode: String? = null): MusicLoopMode {
        val prev = _guildQueues.value[guildId] ?: GuildMusicState(guildId = guildId)
        val next = when (requestedMode?.lowercase()) {
            "off" -> MusicLoopMode.OFF
            "track", "one", "song" -> MusicLoopMode.TRACK
            "queue", "all" -> MusicLoopMode.QUEUE
            else -> when (prev.loopMode) {
                MusicLoopMode.OFF -> MusicLoopMode.TRACK
                MusicLoopMode.TRACK -> MusicLoopMode.QUEUE
                MusicLoopMode.QUEUE -> MusicLoopMode.OFF
            }
        }
        setGuildState(guildId, prev.copy(loopMode = next))
        return next
    }

    fun shuffleQueue(guildId: String): Int {
        val prev = _guildQueues.value[guildId] ?: return 0
        val shuffled = prev.queue.shuffled()
        setGuildState(guildId, prev.copy(queue = shuffled))
        return shuffled.size
    }

    fun clearQueue(guildId: String): Int {
        val prev = _guildQueues.value[guildId] ?: return 0
        val count = prev.queue.size
        setGuildState(guildId, prev.copy(queue = emptyList()))
        return count
    }

    fun removeTrack(guildId: String, positionOneBased: Int): MusicTrackSpec? {
        val prev = _guildQueues.value[guildId] ?: return null
        val idx = positionOneBased - 1
        if (idx !in prev.queue.indices) return null
        val mutable = prev.queue.toMutableList()
        val removed = mutable.removeAt(idx)
        setGuildState(guildId, prev.copy(queue = mutable))
        return removed
    }

    fun jumpToTrack(guildId: String, positionOneBased: Int): MusicTrackSpec? {
        val prev = _guildQueues.value[guildId] ?: return null
        val idx = positionOneBased - 1
        if (idx !in prev.queue.indices) return null
        val target = prev.queue[idx]
        val remaining = prev.queue.drop(idx + 1)
        val updated = prev.copy(currentTrack = target, queue = remaining, isPlaying = true, isPaused = false, positionSec = 0, durationSec = target.durationSec)
        setGuildState(guildId, updated)
        val vcClient = voiceClients[guildId]
        if (vcClient != null && vcClient.isReady() && target.sourceType != "YOUTUBE_EMBED" && target.streamUrl.isNotBlank()) {
            releaseMediaPlayer()
            vcClient.startStreamingTrack(target, updated.volume, updated.filter)
        } else if (target.sourceType == "YOUTUBE_EMBED") {
            releaseMediaPlayer()
        } else if (target.streamUrl.isNotBlank()) {
            startRealAudioPlayback(guildId, target, updated.volume)
        }
        return target
    }

    fun seekTo(guildId: String, seconds: Int): Boolean {
        val prev = _guildQueues.value[guildId] ?: return false
        if (prev.currentTrack == null) return false
        val clamped = seconds.coerceAtLeast(0)
        voiceClients[guildId]?.takeIf { it.isReady() }?.seekTo(clamped)
        if (activeAudioGuildId == guildId) {
            runCatching { activeMediaPlayer?.seekTo(clamped * 1000) }
        }
        setGuildState(guildId, prev.copy(positionSec = clamped))
        return true
    }

    fun setFilter(guildId: String, presetName: String): MusicFilterPreset {
        val preset = runCatching { MusicFilterPreset.valueOf(presetName.uppercase()) }
            .getOrDefault(MusicFilterPreset.NONE)
        val prev = _guildQueues.value[guildId] ?: GuildMusicState(guildId = guildId)
        setGuildState(guildId, prev.copy(filter = preset))
        voiceClients[guildId]?.setFilter(preset)
        return preset
    }

    fun toggleAutoplay(guildId: String): Boolean {
        val prev = _guildQueues.value[guildId] ?: GuildMusicState(guildId = guildId)
        val next = !prev.autoplay
        setGuildState(guildId, prev.copy(autoplay = next))
        return next
    }

    fun getState(guildId: String): GuildMusicState =
        _guildQueues.value[guildId] ?: GuildMusicState(guildId = guildId)

    private fun startRealAudioPlayback(guildId: String, track: MusicTrackSpec, volumePercent: Int) {
        scope.launch {
            releaseMediaPlayer()
            try {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    setDataSource(track.streamUrl)
                    val scalar = volumePercent.coerceIn(0, 100) / 100f
                    setVolume(scalar, scalar)
                    setOnPreparedListener { mp ->
                        mp.start()
                        val durSec = (mp.duration / 1000).coerceAtLeast(track.durationSec)
                        _guildQueues.update { map ->
                            val cur = map[guildId] ?: GuildMusicState(guildId = guildId)
                            map + (guildId to cur.copy(isPlaying = true, isPaused = false, durationSec = durSec, lastError = null))
                        }
                        startProgressTicker(guildId)
                    }
                    setOnCompletionListener {
                        skip(guildId)
                    }
                    setOnErrorListener { _, what, extra ->
                        _guildQueues.update { map ->
                            val cur = map[guildId] ?: GuildMusicState(guildId = guildId)
                            map + (guildId to cur.copy(isPlaying = false, lastError = "Audio playback error ($what/$extra). Ensure URL is a direct playable audio stream."))
                        }
                        true
                    }
                    prepareAsync()
                }
                activeMediaPlayer = player
                activeAudioGuildId = guildId
            } catch (e: Exception) {
                _guildQueues.update { map ->
                    val cur = map[guildId] ?: GuildMusicState(guildId = guildId)
                    map + (guildId to cur.copy(isPlaying = false, lastError = e.message ?: "Unable to stream audio URL."))
                }
            }
        }
    }

    private fun startProgressTicker(guildId: String) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive && activeAudioGuildId == guildId) {
                val mp = activeMediaPlayer ?: break
                val pos = runCatching { if (mp.isPlaying) mp.currentPosition / 1000 else null }.getOrNull()
                if (pos != null) {
                    _guildQueues.update { map ->
                        val cur = map[guildId] ?: return@update map
                        map + (guildId to cur.copy(positionSec = pos))
                    }
                }
                delay(1000L)
            }
        }
    }

    private fun releaseMediaPlayer() {
        progressJob?.cancel()
        runCatching {
            activeMediaPlayer?.stop()
            activeMediaPlayer?.reset()
            activeMediaPlayer?.release()
        }
        activeMediaPlayer = null
        activeAudioGuildId = null
    }

    private fun setGuildState(guildId: String, state: GuildMusicState) {
        _guildQueues.update { it + (guildId to state) }
    }

    private fun updateGuildState(guildId: String, transform: (GuildMusicState) -> GuildMusicState) {
        _guildQueues.update { current ->
            val prev = current[guildId] ?: GuildMusicState(guildId = guildId)
            current + (guildId to transform(prev))
        }
    }

    companion object {
        fun buildNowPlayingEmbedAndButtons(state: GuildMusicState): Pair<JSONObject, JSONArray> {
            val track = state.currentTrack
            val dur = state.durationSec.coerceAtLeast(track?.durationSec ?: 0)
            val pos = state.positionSec.coerceIn(0, dur.coerceAtLeast(1))
            val barLength = 14
            val filled = if (dur > 0) ((pos.toFloat() / dur) * barLength).toInt().coerceIn(0, barLength - 1) else 0
            val bar = buildString {
                repeat(barLength) { idx -> append(if (idx == filled) "🔘" else "▬") }
            }
            val timeLabel = if (dur > 0) "${formatTime(pos)} / ${formatTime(dur)}" else "${formatTime(pos)} / LIVE"

            val isYouTube = track?.sourceType == "YOUTUBE_EMBED"
            val ytWatchLine = if (isYouTube && !track?.streamUrl.isNullOrBlank()) {
                "\n**YouTube Player:** https://www.youtube.com/watch?v=${track!!.streamUrl}"
            } else ""
            val vcLine = if (!state.connectedVoiceChannelId.isNullOrBlank() && state.voiceStatus == DiscordVoiceStatus.CONNECTED) {
                "\n**Voice Channel:** 🔊 <#${state.connectedVoiceChannelId}> (Live Server Audio)"
            } else ""

            val embed = JSONObject().apply {
                put("title", if (state.isPaused) "⏸ Paused — ${track?.title ?: "Nothing Playing"}" else "🎵 Now Playing — ${track?.title ?: "Nothing Playing"}")
                put(
                    "description",
                    if (track != null) {
                        "**Artist / Channel:** ${track.artist}\n" +
                            "**Progress:** `$bar` `$timeLabel`\n" +
                            "**Volume:** ${state.volume}% • **Loop:** ${state.loopMode.label} • **Filter:** ${state.filter.label}\n" +
                            "**Queue:** ${state.queue.size} upcoming • **Autoplay:** ${if (state.autoplay) "On" else "Off"}$vcLine$ytWatchLine"
                    } else {
                        "Queue is empty. Join a voice channel and run `/play <song name or HTTPS audio URL>`."
                    }
                )
                put("color", if (isYouTube) 0xFF0000 else 0x5865F2)
                if (!track?.thumbnailUrl.isNullOrBlank()) {
                    put("thumbnail", JSONObject().put("url", track!!.thumbnailUrl))
                }
                put("footer", JSONObject().put("text", "Requested by ${track?.requestedBy ?: "Studio"}"))
            }

            val row = JSONArray().apply {
                put(JSONObject().put("type", 2).put("style", 2).put("label", "Pause").put("custom_id", "studio_music_pause:${state.guildId}"))
                put(JSONObject().put("type", 2).put("style", 3).put("label", "Resume").put("custom_id", "studio_music_resume:${state.guildId}"))
                put(JSONObject().put("type", 2).put("style", 1).put("label", "Skip").put("custom_id", "studio_music_skip:${state.guildId}"))
                put(JSONObject().put("type", 2).put("style", 4).put("label", "Stop").put("custom_id", "studio_music_stop:${state.guildId}"))
                put(JSONObject().put("type", 2).put("style", 2).put("label", "Loop").put("custom_id", "studio_music_loop:${state.guildId}"))
            }
            val components = JSONArray().put(JSONObject().put("type", 1).put("components", row))
            return Pair(embed, components)
        }

        private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")

        fun extractYouTubeVideoId(rawUrl: String): String? {
            val safe = EncryptedTokenVault.validateHttpsUrl(rawUrl) ?: return null
            val uri = runCatching { java.net.URI(safe) }.getOrNull() ?: return null
            val host = uri.host?.lowercase().orEmpty()
            val path = uri.path.orEmpty().trim('/')
            val candidate = when {
                host == "youtu.be" || host == "www.youtu.be" -> path.substringBefore("/")
                host == "youtube.com" || host == "www.youtube.com" || host == "m.youtube.com" || host == "music.youtube.com" -> {
                    when {
                        path == "watch" || path.startsWith("watch") -> {
                            uri.rawQuery.orEmpty().split("&")
                                .firstOrNull { it.startsWith("v=") }
                                ?.removePrefix("v=")
                                ?.substringBefore("&")
                        }
                        path.startsWith("shorts/") -> path.removePrefix("shorts/").substringBefore("/")
                        path.startsWith("embed/") -> path.removePrefix("embed/").substringBefore("/")
                        path.startsWith("live/") -> path.removePrefix("live/").substringBefore("/")
                        else -> null
                    }
                }
                else -> null
            }?.trim()
            return candidate?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
        }

        fun formatTime(seconds: Int): String {
            val s = seconds.coerceAtLeast(0)
            return "%d:%02d".format(s / 60, s % 60)
        }
    }
}
