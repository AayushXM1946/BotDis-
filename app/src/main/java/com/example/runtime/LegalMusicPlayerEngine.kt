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
    val lastError: String? = null
)

sealed interface MusicSourceResolution {
    data class PlayableTrack(val track: MusicTrackSpec) : MusicSourceResolution
    data class MetadataOnly(val track: MusicTrackSpec, val notice: String) : MusicSourceResolution
    data class Unsupported(val reason: String) : MusicSourceResolution
}

/**
 * Legally compliant multi-guild Music Engine with real Android MediaPlayer playback for verified
 * direct HTTPS audio streams and official Spotify oEmbed metadata lookup.
 * Never bypasses DRM or extracts unauthorized YouTube/Spotify audio streams.
 */
class LegalMusicPlayerEngine(
    private val restClient: DiscordRestClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _guildQueues = MutableStateFlow<Map<String, GuildMusicState>>(emptyMap())
    val guildQueues: StateFlow<Map<String, GuildMusicState>> = _guildQueues.asStateFlow()

    private var activeMediaPlayer: MediaPlayer? = null
    private var activeAudioGuildId: String? = null
    private var progressJob: Job? = null

    private val supportedAudioExtensions = listOf(".mp3", ".ogg", ".opus", ".wav", ".aac", ".m4a", ".flac", ".m3u8")

    suspend fun resolveLegalSource(query: String, requestedBy: String): MusicSourceResolution {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return MusicSourceResolution.Unsupported("Provide a direct legal HTTPS audio URL (MP3/OGG/WAV/Radio) or a Spotify link for metadata.")
        }

        val lower = trimmed.lowercase()
        // Official YouTube & YouTube Music URLs -> played via official visible YouTube IFrame Embed + oEmbed metadata (no unauthorized stream extraction)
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
                    streamUrl = videoId, // Strictly validated 11-char video ID for official YouTube IFrame Embed
                    sourceType = "YOUTUBE_EMBED",
                    thumbnailUrl = meta?.thumbnailUrl?.takeIf { it.isNotBlank() }
                        ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                    durationSec = 0,
                    requestedBy = requestedBy
                )
            )
        }

        // Spotify links: official public oEmbed metadata ONLY (no stream extraction)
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
                    notice = "Loaded official Spotify metadata for '${meta.title}'. Direct DRM stream extraction is intentionally blocked; supply a legal direct audio stream URL to play audio."
                )
            } else {
                MusicSourceResolution.Unsupported("Could not fetch Spotify oEmbed metadata for that link.")
            }
        }

        // Direct legal HTTPS audio stream validation
        val safeUrl = EncryptedTokenVault.validateHttpsUrl(trimmed)
            ?: return MusicSourceResolution.Unsupported("Unsupported source. Only public HTTPS direct audio streams (MP3, OGG, WAV, AAC, OPUS, Radio) or official Spotify metadata links are permitted.")

        val looksLikeDirectAudio = supportedAudioExtensions.any { lower.substringBefore("?").endsWith(it) } ||
            lower.contains("stream") || lower.contains("radio") || lower.contains("archive.org/download") ||
            lower.contains("soundhelix.com")

        if (!looksLikeDirectAudio) {
            return MusicSourceResolution.Unsupported(
                "URL does not look like a direct legal audio stream (.mp3, .ogg, .wav, .aac, .opus, or verified radio stream). Unauthorized scraping is not allowed."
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

    fun enqueueAndPlay(guildId: String, track: MusicTrackSpec, defaultVolume: Int = 75): GuildMusicState {
        val current = _guildQueues.value[guildId] ?: GuildMusicState(guildId = guildId, volume = defaultVolume)
        val updated = if (current.currentTrack == null) {
            current.copy(currentTrack = track, isPlaying = true, isPaused = false, positionSec = 0, lastError = null)
        } else {
            current.copy(queue = current.queue + track, lastError = null)
        }
        setGuildState(guildId, updated)
        if (current.currentTrack == null) {
            if (track.sourceType == "YOUTUBE_EMBED") {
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
        if (activeAudioGuildId == guildId) {
            runCatching { activeMediaPlayer?.pause() }
        }
        setGuildState(guildId, state.copy(isPaused = true))
        return true
    }

    fun resume(guildId: String): Boolean {
        val state = _guildQueues.value[guildId] ?: return false
        if (state.currentTrack == null) return false
        if (state.currentTrack.sourceType == "YOUTUBE_EMBED") {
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
            lastError = null
        )
        setGuildState(guildId, updated)
        if (nextTrack.sourceType == "YOUTUBE_EMBED") {
            releaseMediaPlayer()
        } else if (nextTrack.streamUrl.isNotBlank()) {
            startRealAudioPlayback(guildId, nextTrack, updated.volume)
        }
        return nextTrack
    }

    fun stop(guildId: String) {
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
        val updated = prev.copy(currentTrack = target, queue = remaining, isPlaying = true, isPaused = false, positionSec = 0)
        setGuildState(guildId, updated)
        if (target.sourceType == "YOUTUBE_EMBED") {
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
                        val durSec = (mp.duration / 1000).coerceAtLeast(0)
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

            val embed = JSONObject().apply {
                put("title", if (state.isPaused) "⏸ Paused — ${track?.title ?: "Nothing Playing"}" else "🎵 Now Playing — ${track?.title ?: "Nothing Playing"}")
                put(
                    "description",
                    if (track != null) {
                        "**Artist / Channel:** ${track.artist}\n" +
                            "**Progress:** `$bar` `$timeLabel`\n" +
                            "**Volume:** ${state.volume}% • **Loop:** ${state.loopMode.label} • **Filter:** ${state.filter.label}\n" +
                            "**Queue:** ${state.queue.size} upcoming • **Autoplay:** ${if (state.autoplay) "On" else "Off"}$ytWatchLine"
                    } else {
                        "Queue is empty. Use `/play <YouTube URL or HTTPS audio URL>` to start playing."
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
