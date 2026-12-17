package com.example.runtime

import com.example.data.model.MusicFilterPreset
import com.example.data.model.MusicTrackSpec
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

sealed interface VoiceConnectOutcome {
    data class Connected(val channelId: String) : VoiceConnectOutcome
    data class DaveRequired(val message: String) : VoiceConnectOutcome
    data class Failed(val message: String) : VoiceConnectOutcome
}

/**
 * Manages a live Discord Voice Gateway v8 WebSocket + UDP RTP (`aead_aes256_gcm_rtpsize`) audio
 * session for one guild, streaming Opus frames directly into a Discord server voice channel.
 */
class DiscordVoiceClient(
    private val okHttpClient: OkHttpClient,
    val guildId: String,
    val channelId: String,
    private val onTrackFinished: (String) -> Unit,
    private val onDurationKnown: (String, Int) -> Unit,
    private val onProgressSec: (String, Int) -> Unit,
    private val onStatusUpdate: (String, DiscordVoiceStatus, String?) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var voiceWebSocket: WebSocket? = null

    @Volatile
    private var udpSocket: DatagramSocket? = null

    @Volatile
    private var voiceAddress: InetAddress? = null

    @Volatile
    private var voicePort: Int = 0

    @Volatile
    private var ssrc: Int = 0

    @Volatile
    private var secretKey32: ByteArray? = null

    @Volatile
    private var lastSeqAck: Int = -1

    @Volatile
    private var isConnected: Boolean = false

    @Volatile
    private var closedByClient: Boolean = false

    private val sequence = AtomicInteger(0)
    private val timestamp = AtomicLong(0L)
    private val nonceCounter = AtomicInteger(1)

    private var heartbeatJob: Job? = null
    private var streamingJob: Job? = null

    @Volatile
    private var activeStreamer: AudioPcmOpusStreamer? = null

    @Volatile
    private var currentVolume: Int = 75

    @Volatile
    private var currentFilter: MusicFilterPreset = MusicFilterPreset.NONE

    suspend fun connect(handshake: DiscordVoiceHandshake): VoiceConnectOutcome {
        closeInternal(notifyDisconnected = false)
        closedByClient = false
        onStatusUpdate(guildId, DiscordVoiceStatus.CONNECTING, null)

        val hostOnly = handshake.endpoint.substringBefore(":").trim()
        if (hostOnly.isEmpty()) {
            val msg = "Discord returned an empty voice server endpoint."
            onStatusUpdate(guildId, DiscordVoiceStatus.ERROR, msg)
            return VoiceConnectOutcome.Failed(msg)
        }

        val deferred = CompletableDeferred<VoiceConnectOutcome>()
        val wsUrl = "wss://$hostOnly/?v=8"
        val request = Request.Builder().url(wsUrl).build()

        voiceWebSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                scope.launch {
                    handleVoiceFrame(webSocket, handshake, text, deferred)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                heartbeatJob?.cancel()
                isConnected = false
                if (!closedByClient) {
                    if (code == 4017) {
                        val daveMsg = "Discord requires DAVE E2EE (code 4017) for standard voice channels on this server. Join a Stage Channel for direct phone streaming, or deploy with 24/7 Cloud Hosting (Node.js + @discordjs/voice + @snazzah/davey)."
                        onStatusUpdate(guildId, DiscordVoiceStatus.DAVE_REQUIRED, daveMsg)
                        if (!deferred.isCompleted) deferred.complete(VoiceConnectOutcome.DaveRequired(daveMsg))
                    } else {
                        val errMsg = "Discord Voice disconnected (code $code${if (reason.isNotBlank()) ": $reason" else ""})."
                        onStatusUpdate(guildId, DiscordVoiceStatus.ERROR, errMsg)
                        if (!deferred.isCompleted) deferred.complete(VoiceConnectOutcome.Failed(errMsg))
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                heartbeatJob?.cancel()
                isConnected = false
                if (!closedByClient) {
                    val errMsg = t.message ?: "Discord Voice WebSocket failed."
                    onStatusUpdate(guildId, DiscordVoiceStatus.ERROR, errMsg)
                    if (!deferred.isCompleted) deferred.complete(VoiceConnectOutcome.Failed(errMsg))
                }
            }
        })

        return withTimeoutOrNull(12_000L) { deferred.await() }
            ?: VoiceConnectOutcome.Failed("Timed out connecting to Discord Voice server ($hostOnly).").also {
                onStatusUpdate(guildId, DiscordVoiceStatus.ERROR, it.message)
                closeInternal(notifyDisconnected = false)
            }
    }

    private fun handleVoiceFrame(
        ws: WebSocket,
        handshake: DiscordVoiceHandshake,
        rawJson: String,
        connectDeferred: CompletableDeferred<VoiceConnectOutcome>
    ) {
        val frame = runCatching { JSONObject(rawJson) }.getOrNull() ?: return
        val op = frame.optInt("op", -1)
        if (!frame.isNull("seq")) {
            lastSeqAck = frame.optInt("seq", lastSeqAck)
        }
        val d = frame.optJSONObject("d")

        when (op) {
            8 -> { // HELLO
                val interval = d?.optLong("heartbeat_interval", 13750L)?.coerceAtLeast(3000L) ?: 13750L
                startVoiceHeartbeat(ws, interval)
                val identify = JSONObject().apply {
                    put("op", 0)
                    put("d", JSONObject().apply {
                        put("server_id", handshake.guildId)
                        put("user_id", handshake.botUserId)
                        put("session_id", handshake.sessionId)
                        put("token", handshake.token)
                        put("max_dave_protocol_version", 0)
                    })
                }
                ws.send(identify.toString())
            }
            2 -> { // READY
                val readySsrc = d?.optInt("ssrc", 0) ?: 0
                val ip = d?.optString("ip", "").orEmpty()
                val port = d?.optInt("port", 0) ?: 0
                val modesArr = d?.optJSONArray("modes") ?: JSONArray()
                val modes = (0 until modesArr.length()).map { modesArr.optString(it) }
                if (ip.isEmpty() || port <= 0) {
                    connectDeferred.complete(VoiceConnectOutcome.Failed("Invalid UDP endpoint from Discord Voice Ready."))
                    return
                }
                if (DiscordVoicePacketCrypto.AEAD_AES256_GCM_RTPSIZE !in modes) {
                    connectDeferred.complete(
                        VoiceConnectOutcome.Failed("Voice server did not offer ${DiscordVoicePacketCrypto.AEAD_AES256_GCM_RTPSIZE} (modes=$modes).")
                    )
                    return
                }
                ssrc = readySsrc
                voiceAddress = InetAddress.getByName(ip)
                voicePort = port

                val discovered = runCatching { performUdpIpDiscovery(readySsrc, voiceAddress!!, port) }.getOrNull()
                if (discovered == null) {
                    connectDeferred.complete(VoiceConnectOutcome.Failed("UDP IP discovery failed against Discord voice server $ip:$port."))
                    return
                }
                val (externalIp, externalPort) = discovered
                val selectProtocol = JSONObject().apply {
                    put("op", 1)
                    put("d", JSONObject().apply {
                        put("protocol", "udp")
                        put("data", JSONObject().apply {
                            put("address", externalIp)
                            put("port", externalPort)
                            put("mode", DiscordVoicePacketCrypto.AEAD_AES256_GCM_RTPSIZE)
                        })
                    })
                }
                ws.send(selectProtocol.toString())
            }
            4 -> { // SESSION DESCRIPTION
                val arr = d?.optJSONArray("secret_key")
                if (arr == null || arr.length() != 32) {
                    connectDeferred.complete(VoiceConnectOutcome.Failed("Invalid secret_key received from Discord Voice."))
                    return
                }
                val key = ByteArray(32) { idx -> (arr.optInt(idx, 0) and 0xFF).toByte() }
                secretKey32 = key
                isConnected = true
                onStatusUpdate(guildId, DiscordVoiceStatus.CONNECTED, null)
                if (!connectDeferred.isCompleted) {
                    connectDeferred.complete(VoiceConnectOutcome.Connected(channelId))
                }
            }
        }
    }

    private fun performUdpIpDiscovery(ssrcValue: Int, addr: InetAddress, port: Int): Pair<String, Int>? {
        udpSocket?.close()
        val sock = DatagramSocket()
        sock.soTimeout = 5000
        udpSocket = sock
        val reqBytes = DiscordVoicePacketCrypto.buildIpDiscoveryRequest(ssrcValue)
        sock.send(DatagramPacket(reqBytes, reqBytes.size, addr, port))
        val respBuf = ByteArray(DiscordVoicePacketCrypto.IP_DISCOVERY_PACKET_BYTES)
        val respPacket = DatagramPacket(respBuf, respBuf.size)
        sock.receive(respPacket)
        return DiscordVoicePacketCrypto.parseIpDiscoveryResponse(respBuf)
    }

    private fun startVoiceHeartbeat(ws: WebSocket, intervalMs: Long) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && !closedByClient) {
                val payload = JSONObject().apply {
                    put("op", 3)
                    put("d", JSONObject().apply {
                        put("t", System.currentTimeMillis())
                        if (lastSeqAck >= 0) put("seq_ack", lastSeqAck)
                    })
                }
                ws.send(payload.toString())
                delay(intervalMs)
            }
        }
    }

    fun startStreamingTrack(track: MusicTrackSpec, volumePercent: Int, filter: MusicFilterPreset) {
        stopStreamingOnly()
        currentVolume = volumePercent
        currentFilter = filter

        val streamer = AudioPcmOpusStreamer().apply {
            this.volumePercent = volumePercent
            this.filterPreset = filter
            this.isPaused = false
        }
        activeStreamer = streamer

        streamingJob = scope.launch {
            var completedNaturally = false
            try {
                streamer.streamUrl(
                    streamUrl = track.streamUrl,
                    onDurationKnown = { dur -> onDurationKnown(guildId, dur) },
                    onProgressSec = { sec -> onProgressSec(guildId, sec) },
                    onSpeakingChanged = { speaking -> sendSpeaking(speaking) },
                    onOpusFrame = { opusFrame -> sendEncryptedOpusPacket(opusFrame) }
                )
                completedNaturally = true
            } catch (e: Exception) {
                onStatusUpdate(guildId, DiscordVoiceStatus.ERROR, e.message ?: "Voice stream interrupted.")
            } finally {
                if (completedNaturally && !closedByClient && isConnected) {
                    onTrackFinished(guildId)
                }
            }
        }
    }

    fun pause() {
        activeStreamer?.isPaused = true
    }

    fun resume() {
        activeStreamer?.isPaused = false
    }

    fun setVolume(volumePercent: Int) {
        currentVolume = volumePercent
        activeStreamer?.volumePercent = volumePercent
    }

    fun setFilter(filter: MusicFilterPreset) {
        currentFilter = filter
        activeStreamer?.filterPreset = filter
    }

    fun seekTo(seconds: Int) {
        activeStreamer?.requestSeek(seconds)
    }

    fun stopStreamingOnly() {
        activeStreamer?.requestStop()
        activeStreamer = null
        streamingJob?.cancel()
        streamingJob = null
        sendSpeaking(false)
    }

    fun isReady(): Boolean = isConnected && secretKey32 != null && udpSocket != null

    fun close() {
        closeInternal(notifyDisconnected = true)
    }

    private fun closeInternal(notifyDisconnected: Boolean) {
        closedByClient = true
        isConnected = false
        stopStreamingOnly()
        heartbeatJob?.cancel()
        heartbeatJob = null
        runCatching { voiceWebSocket?.close(1000, "Disconnected") }
        voiceWebSocket = null
        runCatching { udpSocket?.close() }
        udpSocket = null
        secretKey32 = null
        if (notifyDisconnected) {
            onStatusUpdate(guildId, DiscordVoiceStatus.DISCONNECTED, null)
        }
    }

    private fun sendSpeaking(speaking: Boolean) {
        val ws = voiceWebSocket ?: return
        if (!isConnected) return
        val payload = JSONObject().apply {
            put("op", 5)
            put("d", JSONObject().apply {
                put("speaking", if (speaking) 1 else 0)
                put("delay", 0)
                put("ssrc", ssrc)
            })
        }
        runCatching { ws.send(payload.toString()) }
    }

    private fun sendEncryptedOpusPacket(opusFrame: ByteArray) {
        val sock = udpSocket ?: return
        val addr = voiceAddress ?: return
        val key = secretKey32 ?: return
        if (!isConnected) return

        val seq = sequence.getAndIncrement() and 0xFFFF
        val ts = timestamp.getAndAdd(AudioPcmOpusStreamer.FRAME_SAMPLES_PER_CHANNEL.toLong())
        val nonce = nonceCounter.getAndIncrement()

        val packet = DiscordVoicePacketCrypto.buildAeadAes256GcmPacket(
            secretKey32 = key,
            sequence = seq,
            timestamp = ts,
            ssrc = ssrc,
            nonceCounter = nonce,
            opusPayload = opusFrame
        )
        runCatching {
            sock.send(DatagramPacket(packet, packet.size, addr, voicePort))
        }
    }
}
