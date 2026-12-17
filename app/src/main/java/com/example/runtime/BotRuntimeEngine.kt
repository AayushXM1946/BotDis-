package com.example.runtime

import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.local.AnalyticsEventEntity
import com.example.data.local.BotProjectEntity
import com.example.data.model.AutomationTriggerType
import com.example.data.repository.BotStudioRepository
import com.example.data.repository.ReXTerRepository
import com.example.data.repository.UltimateFeaturesRepository
import com.example.discord.DiscordApiResult
import com.example.discord.DiscordRestClient
import kotlinx.coroutines.CompletableDeferred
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
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

enum class RuntimeConnectionStatus(val label: String) {
    OFFLINE("Offline"),
    CONNECTING("Connecting"),
    ONLINE("Connected"),
    RECONNECTING("Reconnecting"),
    ERROR("Connection Error")
}

data class BotRuntimeSnapshot(
    val botId: Long,
    val status: RuntimeConnectionStatus = RuntimeConnectionStatus.OFFLINE,
    val connectedAsTag: String? = null,
    val latencyMs: Long = 0L,
    val startedAtMs: Long? = null,
    val liveGuildCount: Int = 0,
    val lastError: String? = null,
    val privilegedIntentsActive: Boolean = false
)

/**
 * Live Discord Gateway v10 WebSocket runtime manager.
 * Connects using the real Keystore-decrypted bot token—never pretends a bot is online when disconnected.
 */
class BotRuntimeEngine(
    private val appContext: Context,
    private val repository: BotStudioRepository,
    private val ultimateRepository: UltimateFeaturesRepository,
    private val rexterRepository: ReXTerRepository,
    private val restClient: DiscordRestClient,
    private val processor: CommandAndAutomationProcessor,
    private val advancedRouter: AdvancedEventRouter
) : DiscordVoiceBridge {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _runtimeStates = MutableStateFlow<Map<Long, BotRuntimeSnapshot>>(emptyMap())
    val runtimeStates: StateFlow<Map<Long, BotRuntimeSnapshot>> = _runtimeStates.asStateFlow()

    private val activeSockets = ConcurrentHashMap<Long, ActiveSession>()
    private val botUserIds = ConcurrentHashMap<Long, String>()
    private val guildBotIds = ConcurrentHashMap<String, Long>()
    // guildId -> (userId -> channelId)
    private val guildVoiceStates = ConcurrentHashMap<String, ConcurrentHashMap<String, String>>()
    // "$botId:$guildId" -> partial voice session handshake
    private val botVoicePartials = ConcurrentHashMap<String, VoiceSessionPartial>()
    private val voiceHandshakeWaiters = ConcurrentHashMap<String, CompletableDeferred<DiscordVoiceHandshake>>()

    private data class VoiceSessionPartial(
        var channelId: String? = null,
        var sessionId: String? = null,
        var token: String? = null,
        var endpoint: String? = null
    )

    private data class ActiveSession(
        val botId: Long,
        var webSocket: WebSocket? = null,
        var heartbeatJob: Job? = null,
        var schedulerJob: Job? = null,
        var sequenceNumber: Int? = null,
        var lastHeartbeatSentMs: Long = 0L,
        var startedAtMs: Long = System.currentTimeMillis(),
        var intentionallyStopped: Boolean = false,
        var usePrivilegedIntents: Boolean = true
    )

    override fun getUserVoiceChannelId(guildId: String, userId: String): String? =
        guildVoiceStates[guildId]?.get(userId)

    override fun getBotVoiceChannelId(guildId: String): String? {
        val botId = guildBotIds[guildId] ?: return null
        val botUserId = botUserIds[botId] ?: return null
        return guildVoiceStates[guildId]?.get(botUserId)
    }

    override fun getActiveBotIdForGuild(guildId: String): Long? =
        guildBotIds[guildId]?.takeIf { activeSockets.containsKey(it) }
            ?: activeSockets.keys.firstOrNull()

    override fun isBotOnline(botId: Long): Boolean =
        activeSockets[botId]?.webSocket != null &&
            _runtimeStates.value[botId]?.status == RuntimeConnectionStatus.ONLINE

    override suspend fun joinVoiceChannel(
        botId: Long,
        guildId: String,
        channelId: String
    ): Result<DiscordVoiceHandshake> {
        val session = activeSockets[botId]
            ?: return Result.failure(IllegalStateException("Start the bot runtime first so it is Online in Discord."))
        val ws = session.webSocket
            ?: return Result.failure(IllegalStateException("Discord Gateway WebSocket is not connected yet."))
        if (guildId.isBlank() || channelId.isBlank()) {
            return Result.failure(IllegalArgumentException("Select a server and voice channel first."))
        }

        val key = "$botId:$guildId"
        val partial = botVoicePartials.getOrPut(key) { VoiceSessionPartial() }
        synchronized(partial) {
            partial.channelId = channelId
            partial.token = null
            partial.endpoint = null
        }

        val deferred = CompletableDeferred<DiscordVoiceHandshake>()
        voiceHandshakeWaiters[key]?.cancel()
        voiceHandshakeWaiters[key] = deferred

        val op4 = JSONObject().apply {
            put("op", 4)
            put("d", JSONObject().apply {
                put("guild_id", guildId)
                put("channel_id", channelId)
                put("self_mute", false)
                put("self_deaf", false)
            })
        }
        val sent = ws.send(op4.toString())
        if (!sent) {
            voiceHandshakeWaiters.remove(key)
            return Result.failure(IllegalStateException("Failed to send Gateway Voice State Update (OP 4)."))
        }

        val handshake = withTimeoutOrNull(10_000L) { deferred.await() }
        voiceHandshakeWaiters.remove(key)
        return if (handshake != null) {
            repository.logActivity(botId, "INFO", "VOICE", "Gateway OP 4 joined voice channel #$channelId (server $guildId).")
            Result.success(handshake)
        } else {
            Result.failure(
                IllegalStateException("Discord did not return voice server credentials within 10s. Verify the bot has Connect & Speak permissions in that channel.")
            )
        }
    }

    override suspend fun leaveVoiceChannel(botId: Long, guildId: String) {
        val ws = activeSockets[botId]?.webSocket ?: return
        val key = "$botId:$guildId"
        botVoicePartials.remove(key)
        voiceHandshakeWaiters.remove(key)?.cancel()
        val op4 = JSONObject().apply {
            put("op", 4)
            put("d", JSONObject().apply {
                put("guild_id", guildId)
                put("channel_id", JSONObject.NULL)
                put("self_mute", false)
                put("self_deaf", false)
            })
        }
        ws.send(op4.toString())
    }

    fun startBot(botId: Long) {
        scope.launch {
            val bot = repository.getBot(botId)
            if (bot == null) {
                updateSnapshot(botId) {
                    it.copy(status = RuntimeConnectionStatus.ERROR, lastError = "Bot project not found.")
                }
                return@launch
            }
            val token = repository.decryptBotToken(botId)
            if (token.isNullOrBlank()) {
                val msg = "No encrypted Discord bot token saved. Complete Step 3 (Connect Discord App) first."
                updateSnapshot(botId) {
                    it.copy(status = RuntimeConnectionStatus.ERROR, lastError = msg)
                }
                repository.logActivity(botId, "ERROR", "RUNTIME", msg)
                return@launch
            }

            stopInternal(botId, logStop = false)
            updateSnapshot(botId) {
                BotRuntimeSnapshot(
                    botId = botId,
                    status = RuntimeConnectionStatus.CONNECTING,
                    lastError = null
                )
            }
            repository.logActivity(botId, "GATEWAY", "RUNTIME", "Starting live Discord Gateway v10 connection for '${bot.name}'...")

            // Ensure Foreground Service stays alive while bots run
            startForegroundServiceSafe()

            val gatewayRes = restClient.fetchGatewayUrl(token)
            if (gatewayRes is DiscordApiResult.Failure) {
                val errMsg = "Discord Gateway rejected authentication: ${gatewayRes.message}"
                updateSnapshot(botId) {
                    it.copy(status = RuntimeConnectionStatus.ERROR, lastError = errMsg)
                }
                repository.logActivity(botId, "ERROR", "RUNTIME", errMsg)
                repository.recordAnalytics(AnalyticsEventEntity(botId = botId, eventType = "ERROR", commandName = "gateway_auth", success = false))
                stopForegroundServiceIfIdle()
                return@launch
            }

            val gatewayUrl = (gatewayRes as DiscordApiResult.Success).data
            val session = ActiveSession(botId = botId, usePrivilegedIntents = true)
            activeSockets[botId] = session
            openWebSocket(bot, token, gatewayUrl, session)
        }
    }

    fun stopBot(botId: Long) {
        scope.launch {
            stopInternal(botId, logStop = true)
            stopForegroundServiceIfIdle()
        }
    }

    fun restartBot(botId: Long) {
        scope.launch {
            repository.logActivity(botId, "GATEWAY", "RUNTIME", "Restarting live bot runtime...")
            stopInternal(botId, logStop = false)
            delay(400L)
            startBot(botId)
        }
    }

    fun stopAllBots() {
        scope.launch {
            activeSockets.keys.toList().forEach { stopInternal(it, logStop = true) }
            stopForegroundServiceIfIdle()
        }
    }

    /**
     * Pushes live presence & activity (OP 3) immediately over the active Gateway WebSocket.
     */
    fun sendLivePresenceUpdate(bot: BotProjectEntity) {
        val session = activeSockets[bot.id] ?: return
        val ws = session.webSocket ?: return
        scope.launch {
            val activityObj = JSONObject().apply {
                put("name", bot.activityText.ifBlank { "Discord Bot Studio" }.take(128))
                put("type", bot.activityType)
            }
            val payload = JSONObject().apply {
                put("op", 3)
                put("d", JSONObject().apply {
                    put("since", JSONObject.NULL)
                    put("activities", JSONArray().put(activityObj))
                    put("status", bot.presenceStatus)
                    put("afk", false)
                })
            }
            ws.send(payload.toString())
            repository.logActivity(bot.id, "GATEWAY", "PRESENCE", "Updated live presence: ${bot.presenceStatus} • ${bot.activityText}")
        }
    }

    private suspend fun stopInternal(botId: Long, logStop: Boolean) {
        val existing = activeSockets.remove(botId)
        if (existing != null) {
            existing.intentionallyStopped = true
            existing.heartbeatJob?.cancel()
            existing.schedulerJob?.cancel()
            existing.webSocket?.close(1000, "Stopped by user")
        }
        guildBotIds.entries.filter { it.value == botId }.forEach { (gId, _) ->
            advancedRouter.musicEngine.onBotRuntimeStopped(gId)
        }
        updateSnapshot(botId) {
            it.copy(
                status = RuntimeConnectionStatus.OFFLINE,
                startedAtMs = null,
                latencyMs = 0L
            )
        }
        if (logStop) {
            repository.logActivity(botId, "GATEWAY", "RUNTIME", "Bot runtime stopped cleanly.")
        }
    }

    private fun openWebSocket(
        bot: BotProjectEntity,
        rawToken: String,
        gatewayUrl: String,
        session: ActiveSession
    ) {
        val request = Request.Builder().url(gatewayUrl).build()
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                scope.launch {
                    repository.logActivity(bot.id, "GATEWAY", "RUNTIME", "WebSocket handshake opened with Discord Gateway v10.")
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                scope.launch {
                    handleGatewayFrame(bot, rawToken, webSocket, session, text)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                scope.launch {
                    handleSocketClosed(bot, rawToken, gatewayUrl, session, code, reason)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                scope.launch {
                    if (session.intentionallyStopped) return@launch
                    val msg = t.message ?: "Gateway WebSocket connection lost."
                    repository.logActivity(bot.id, "ERROR", "RUNTIME", "Gateway error: $msg")
                    repository.recordAnalytics(AnalyticsEventEntity(botId = bot.id, eventType = "ERROR", commandName = "gateway_socket", success = false))
                    updateSnapshot(bot.id) {
                        it.copy(status = RuntimeConnectionStatus.ERROR, lastError = msg, startedAtMs = null)
                    }
                    activeSockets.remove(bot.id)
                    if (bot.uptimeAlertEnabled) {
                        repository.logActivity(bot.id, "ERROR", "UPTIME_ALERT", "Uptime Alert: '${bot.name}' lost Gateway connection ($msg)")
                    }
                    stopForegroundServiceIfIdle()
                }
            }
        }
        session.webSocket = restClient.okHttpClient.newWebSocket(request, listener)
    }

    private suspend fun handleGatewayFrame(
        bot: BotProjectEntity,
        rawToken: String,
        ws: WebSocket,
        session: ActiveSession,
        rawJson: String
    ) {
        val frame = runCatching { JSONObject(rawJson) }.getOrNull() ?: return
        val op = frame.optInt("op", -1)
        if (!frame.isNull("s")) {
            session.sequenceNumber = frame.optInt("s")
        }

        when (op) {
            10 -> { // HELLO
                val d = frame.optJSONObject("d") ?: return
                val intervalMs = d.optLong("heartbeat_interval", 41250L).coerceAtLeast(5000L)
                startHeartbeatLoop(ws, session, intervalMs)
                sendIdentify(bot, rawToken, ws, session.usePrivilegedIntents)
            }
            11 -> { // HEARTBEAT ACK
                if (session.lastHeartbeatSentMs > 0L) {
                    val ping = (System.currentTimeMillis() - session.lastHeartbeatSentMs).coerceAtLeast(1L)
                    updateSnapshot(bot.id) { it.copy(latencyMs = ping) }
                }
            }
            1 -> { // Immediate Heartbeat request
                sendHeartbeat(ws, session)
            }
            7 -> { // RECONNECT
                repository.logActivity(bot.id, "GATEWAY", "RUNTIME", "Discord requested Gateway reconnect.")
                ws.close(4000, "Reconnect requested")
            }
            9 -> { // INVALID SESSION
                repository.logActivity(bot.id, "WARN", "RUNTIME", "Gateway session invalidated; re-identifying...")
                delay(2000L)
                sendIdentify(bot, rawToken, ws, session.usePrivilegedIntents)
            }
            0 -> { // DISPATCH
                val eventName = frame.optString("t", "")
                val d = frame.optJSONObject("d") ?: return
                handleDispatchEvent(bot, rawToken, session, eventName, d)
            }
        }
    }

    private suspend fun handleDispatchEvent(
        bot: BotProjectEntity,
        rawToken: String,
        session: ActiveSession,
        eventName: String,
        d: JSONObject
    ) {
        val latestBot = repository.getBot(bot.id) ?: bot
        val currentPing = _runtimeStates.value[bot.id]?.latencyMs ?: 0L

        when (eventName) {
            "READY" -> {
                val user = d.optJSONObject("user")
                val botUserId = user?.optString("id", "").orEmpty()
                if (botUserId.isNotBlank()) botUserIds[bot.id] = botUserId
                val tag = user?.optString("username", latestBot.name) ?: latestBot.name
                val guildsCount = d.optJSONArray("guilds")?.length() ?: 0
                session.startedAtMs = System.currentTimeMillis()
                updateSnapshot(bot.id) {
                    it.copy(
                        status = RuntimeConnectionStatus.ONLINE,
                        connectedAsTag = tag,
                        startedAtMs = session.startedAtMs,
                        liveGuildCount = guildsCount,
                        lastError = null,
                        privilegedIntentsActive = session.usePrivilegedIntents
                    )
                }
                repository.logActivity(
                    bot.id,
                    "GATEWAY",
                    "RUNTIME",
                    "READY! Connected to Discord as @$tag ($guildsCount servers, intents=${if (session.usePrivilegedIntents) "Full" else "Standard"})."
                )
                startScheduledAutomationLoop(latestBot, rawToken, session)
            }
            "GUILD_CREATE" -> {
                val guildId = d.optString("id", "")
                if (guildId.isNotBlank()) {
                    guildBotIds[guildId] = bot.id
                    val voiceStatesArr = d.optJSONArray("voice_states")
                    val guildVoiceMap = guildVoiceStates.getOrPut(guildId) { ConcurrentHashMap() }
                    if (voiceStatesArr != null) {
                        for (i in 0 until voiceStatesArr.length()) {
                            val vs = voiceStatesArr.optJSONObject(i) ?: continue
                            val vsUserId = vs.optString("user_id", "")
                            val vsChId = vs.optString("channel_id", "").takeIf { it != "null" && it.isNotBlank() }
                            if (vsUserId.isNotBlank() && vsChId != null) {
                                guildVoiceMap[vsUserId] = vsChId
                            }
                        }
                    }

                    val guildName = d.optString("name", "Discord Server")
                    val memberCount = d.optInt("member_count", 0)
                        .takeIf { it > 0 } ?: d.optInt("approximate_member_count", 0)
                    val iconHash = d.optString("icon", "")
                    val iconUrl = if (iconHash.isNotEmpty()) {
                        "https://cdn.discordapp.com/icons/$guildId/$iconHash.png?size=128"
                    } else null
                    val channelsArr = d.optJSONArray("channels")
                    val channels = buildList {
                        if (channelsArr != null) {
                            for (i in 0 until channelsArr.length()) {
                                val ch = channelsArr.optJSONObject(i) ?: continue
                                val type = ch.optInt("type", -1)
                                if (type == 0 || type == 5 || type == 2 || type == 13) {
                                    add(
                                        com.example.data.model.DiscordChannelSummary(
                                            id = ch.optString("id"),
                                            name = ch.optString("name", "channel"),
                                            type = type
                                        )
                                    )
                                }
                            }
                        }
                    }
                    val rolesArr = d.optJSONArray("roles")
                    val roles = buildList {
                        if (rolesArr != null) {
                            for (i in 0 until rolesArr.length()) {
                                val r = rolesArr.optJSONObject(i) ?: continue
                                val rName = r.optString("name", "")
                                if (rName != "@everyone" && rName.isNotBlank()) {
                                    add(
                                        com.example.data.model.DiscordRoleSummary(
                                            id = r.optString("id"),
                                            name = rName,
                                            colorInt = r.optInt("color", 0)
                                        )
                                    )
                                }
                            }
                        }
                    }
                    val existing = repository.getServer(bot.id, guildId)
                    val updatedServer = (existing ?: com.example.data.local.DiscordServerEntity(
                        botId = bot.id,
                        guildId = guildId,
                        name = guildName
                    )).copy(
                        name = guildName,
                        iconUrl = iconUrl ?: existing?.iconUrl,
                        memberCount = if (memberCount > 0) memberCount else (existing?.memberCount ?: 0),
                        channelsJson = if (channels.isNotEmpty()) com.example.data.model.StudioJson.encodeChannels(channels) else (existing?.channelsJson ?: "[]"),
                        rolesJson = if (roles.isNotEmpty()) com.example.data.model.StudioJson.encodeRoles(roles) else (existing?.rolesJson ?: "[]"),
                        lastSyncedAt = System.currentTimeMillis()
                    )
                    repository.updateServer(updatedServer)
                }
            }
            "INTERACTION_CREATE" -> {
                processor.handleInteractionCreate(latestBot, rawToken, d, currentPing, session.startedAtMs)
            }
            "MESSAGE_CREATE" -> {
                processor.handleMessageCreate(latestBot, rawToken, d, currentPing, session.startedAtMs)
            }
            "MESSAGE_UPDATE" -> {
                advancedRouter.logGatewayServerEvent(latestBot, rawToken, eventName, d)
            }
            "MESSAGE_DELETE" -> {
                processor.handleGatewayAutomationEvent(latestBot, rawToken, AutomationTriggerType.MESSAGE_DELETED, d)
                advancedRouter.logGatewayServerEvent(latestBot, rawToken, eventName, d)
            }
            "GUILD_MEMBER_ADD" -> {
                processor.handleMemberJoin(latestBot, rawToken, d)
                advancedRouter.logGatewayServerEvent(latestBot, rawToken, eventName, d)
            }
            "GUILD_MEMBER_REMOVE" -> {
                processor.handleMemberLeave(latestBot, rawToken, d)
                advancedRouter.logGatewayServerEvent(latestBot, rawToken, eventName, d)
            }
            "GUILD_MEMBER_UPDATE" -> {
                processor.handleGatewayAutomationEvent(latestBot, rawToken, AutomationTriggerType.ROLE_ASSIGNED, d)
                if (d.has("nick")) {
                    processor.handleGatewayAutomationEvent(latestBot, rawToken, AutomationTriggerType.NICKNAME_CHANGED, d)
                }
                advancedRouter.logGatewayServerEvent(latestBot, rawToken, eventName, d)
            }
            "MESSAGE_REACTION_ADD" -> {
                processor.handleGatewayAutomationEvent(latestBot, rawToken, AutomationTriggerType.REACTION_ADDED, d)
                advancedRouter.onReactionEvent(latestBot, rawToken, d, isAdd = true)
            }
            "MESSAGE_REACTION_REMOVE" -> {
                advancedRouter.onReactionEvent(latestBot, rawToken, d, isAdd = false)
            }
            "CHANNEL_CREATE", "CHANNEL_DELETE", "CHANNEL_UPDATE" -> {
                advancedRouter.logGatewayServerEvent(latestBot, rawToken, eventName, d)
            }
            "VOICE_STATE_UPDATE" -> {
                val guildId = d.optString("guild_id", "")
                val userId = d.optString("user_id", "")
                val chId = if (d.isNull("channel_id")) null else d.optString("channel_id", "").takeIf { it.isNotBlank() && it != "null" }
                val sessId = d.optString("session_id", "")
                if (guildId.isNotBlank() && userId.isNotBlank()) {
                    guildBotIds[guildId] = bot.id
                    val map = guildVoiceStates.getOrPut(guildId) { ConcurrentHashMap() }
                    if (chId != null) map[userId] = chId else map.remove(userId)

                    val myBotUserId = botUserIds[bot.id]
                    if (userId == myBotUserId) {
                        val key = "${bot.id}:$guildId"
                        if (chId == null) {
                            botVoicePartials.remove(key)
                            advancedRouter.musicEngine.onVoiceDisconnected(guildId)
                        } else {
                            val partial = botVoicePartials.getOrPut(key) { VoiceSessionPartial() }
                            synchronized(partial) {
                                partial.channelId = chId
                                if (sessId.isNotBlank()) partial.sessionId = sessId
                            }
                            tryCompleteVoiceHandshake(bot.id, guildId, myBotUserId)
                        }
                    }
                }
                advancedRouter.logGatewayServerEvent(latestBot, rawToken, eventName, d)
            }
            "VOICE_SERVER_UPDATE" -> {
                val guildId = d.optString("guild_id", "")
                val vToken = d.optString("token", "")
                val endpoint = if (d.isNull("endpoint")) "" else d.optString("endpoint", "")
                val myBotUserId = botUserIds[bot.id].orEmpty()
                if (guildId.isNotBlank() && vToken.isNotBlank() && endpoint.isNotBlank()) {
                    val key = "${bot.id}:$guildId"
                    val partial = botVoicePartials.getOrPut(key) { VoiceSessionPartial() }
                    synchronized(partial) {
                        partial.token = vToken
                        partial.endpoint = endpoint
                    }
                    tryCompleteVoiceHandshake(bot.id, guildId, myBotUserId)
                }
            }
        }
    }

    private fun tryCompleteVoiceHandshake(botId: Long, guildId: String, botUserId: String) {
        if (botUserId.isBlank()) return
        val key = "$botId:$guildId"
        val partial = botVoicePartials[key] ?: return
        val waiter = voiceHandshakeWaiters[key] ?: return
        val handshake = synchronized(partial) {
            val ch = partial.channelId
            val sess = partial.sessionId
            val tok = partial.token
            val ep = partial.endpoint
            if (!ch.isNullOrBlank() && !sess.isNullOrBlank() && !tok.isNullOrBlank() && !ep.isNullOrBlank()) {
                DiscordVoiceHandshake(
                    botId = botId,
                    guildId = guildId,
                    channelId = ch,
                    botUserId = botUserId,
                    sessionId = sess,
                    token = tok,
                    endpoint = ep
                )
            } else null
        }
        if (handshake != null && !waiter.isCompleted) {
            waiter.complete(handshake)
        }
    }

    private suspend fun handleSocketClosed(
        bot: BotProjectEntity,
        rawToken: String,
        gatewayUrl: String,
        session: ActiveSession,
        code: Int,
        reason: String
    ) {
        session.heartbeatJob?.cancel()
        session.schedulerJob?.cancel()
        if (session.intentionallyStopped) return

        // Close code 4014 = Disallowed Privileged Intents. Gracefully fall back to standard intents so slash commands still run!
        if (code == 4014 && session.usePrivilegedIntents) {
            session.usePrivilegedIntents = false
            repository.logActivity(
                bot.id,
                "WARN",
                "RUNTIME",
                "Discord Gateway returned 4014 (Privileged Intents not enabled in Developer Portal). Reconnecting with Standard Intents (Slash commands active; enable Message Content & Server Members intents in Discord Portal for prefix/welcome events)."
            )
            updateSnapshot(bot.id) {
                it.copy(
                    status = RuntimeConnectionStatus.RECONNECTING,
                    lastError = "Reconnecting with standard intents (enable Message Content & Server Members intents in Discord Portal for full events)."
                )
            }
            delay(1500L)
            openWebSocket(bot, rawToken, gatewayUrl, session)
            return
        }

        val errMsg = when (code) {
            4004 -> "Authentication failed (4004): Bot token was rejected by Discord."
            4014 -> "Disallowed Intents (4014): Enable required Gateway Intents in Discord Developer Portal."
            else -> "Disconnected from Discord Gateway (code $code${if (reason.isNotBlank()) ": $reason" else ""})."
        }
        activeSockets.remove(bot.id)
        updateSnapshot(bot.id) {
            it.copy(
                status = if (code == 1000) RuntimeConnectionStatus.OFFLINE else RuntimeConnectionStatus.ERROR,
                lastError = if (code == 1000) null else errMsg,
                startedAtMs = null
            )
        }
        repository.logActivity(bot.id, if (code == 1000) "GATEWAY" else "ERROR", "RUNTIME", errMsg)
        stopForegroundServiceIfIdle()
    }

    private fun startHeartbeatLoop(ws: WebSocket, session: ActiveSession, intervalMs: Long) {
        session.heartbeatJob?.cancel()
        session.heartbeatJob = scope.launch {
            delay((intervalMs * 0.25).toLong().coerceAtLeast(1000L))
            while (isActive && !session.intentionallyStopped) {
                sendHeartbeat(ws, session)
                delay(intervalMs)
            }
        }
    }

    private fun startScheduledAutomationLoop(bot: BotProjectEntity, rawToken: String, session: ActiveSession) {
        session.schedulerJob?.cancel()
        session.schedulerJob = scope.launch {
            var tickCount = 0
            while (isActive && !session.intentionallyStopped) {
                delay(60_000L)
                tickCount++
                val latestBot = repository.getBot(bot.id) ?: continue
                processor.triggerScheduledAutomations(latestBot, rawToken)
                advancedRouter.checkAndFinishExpiredGiveaways(latestBot, rawToken)
                // Fire due ReXTer /remind notifications
                val dueReminders = rexterRepository.getDueReminders(latestBot.id)
                for (rem in dueReminders) {
                    if (rem.channelId.isNotBlank()) {
                        val remEmbed = JSONObject().apply {
                            put("title", "⏰ Reminder")
                            put("description", "<@${rem.userId}> ${rem.message}")
                            put("color", DiscordRestClient.parseHexColorInt(latestBot.embedColorHex))
                            put("footer", JSONObject().put("text", latestBot.embedFooterText.ifBlank { "Made by ReXTer" }))
                        }
                        restClient.sendChannelMessage(rawToken, rem.channelId, content = "<@${rem.userId}>", embed = remEmbed)
                    }
                    rexterRepository.markReminderFired(rem.id)
                }
                // Check expired TempBans for automatic unban (#4)
                val expiredBans = ultimateRepository.getPendingExpiredUnbans(latestBot.id)
                for (ban in expiredBans) {
                    val res = restClient.unbanMember(rawToken, ban.guildId, ban.targetUserId, "Temporary ban expired")
                    if (res is DiscordApiResult.Success || (res is DiscordApiResult.Failure && res.code == 404)) {
                        ultimateRepository.markTempBanUnbanned(ban.id)
                        repository.logActivity(latestBot.id, "AUDIT", "MODERATION", "Automatically unbanned user ${ban.targetUserId} after tempban expiry.")
                    }
                }
                // Automated periodic configuration backup every 360 minutes (#90)
                if (tickCount % 360 == 0) {
                    ultimateRepository.createBotBackupSnapshot(latestBot.id, "Scheduled 6h Auto-Backup")
                }
            }
        }
    }

    private fun sendHeartbeat(ws: WebSocket, session: ActiveSession) {
        session.lastHeartbeatSentMs = System.currentTimeMillis()
        val payload = JSONObject().apply {
            put("op", 1)
            put("d", session.sequenceNumber ?: JSONObject.NULL)
        }
        ws.send(payload.toString())
    }

    private fun sendIdentify(bot: BotProjectEntity, rawToken: String, ws: WebSocket, usePrivileged: Boolean) {
        // Standard intents: GUILDS (1) | GUILD_MODERATION (4) | GUILD_VOICE_STATES (128) | GUILD_MESSAGES (512) | GUILD_MESSAGE_REACTIONS (1024)
        // Privileged intents: GUILD_MEMBERS (2) | MESSAGE_CONTENT (32768)
        val standardIntents = (1 shl 0) or (1 shl 2) or (1 shl 7) or (1 shl 9) or (1 shl 10)
        val intents = if (usePrivileged) standardIntents or (1 shl 1) or (1 shl 15) else standardIntents

        val activityObj = JSONObject().apply {
            put("name", bot.activityText.ifBlank { "Made with ReXTer" }.take(128))
            put("type", bot.activityType)
        }
        val presenceObj = JSONObject().apply {
            put("since", JSONObject.NULL)
            put("activities", JSONArray().put(activityObj))
            put("status", bot.presenceStatus)
            put("afk", false)
        }
        val identify = JSONObject().apply {
            put("op", 2)
            put("d", JSONObject().apply {
                put("token", rawToken.trim())
                put("intents", intents)
                put("properties", JSONObject().apply {
                    put("os", "android")
                    put("browser", "ReXTer")
                    put("device", "ReXTer")
                })
                put("presence", presenceObj)
            })
        }
        ws.send(identify.toString())
    }

    private fun updateSnapshot(botId: Long, transform: (BotRuntimeSnapshot) -> BotRuntimeSnapshot) {
        _runtimeStates.update { current ->
            val prev = current[botId] ?: BotRuntimeSnapshot(botId = botId)
            current + (botId to transform(prev))
        }
    }

    private fun startForegroundServiceSafe() {
        runCatching {
            val intent = Intent(appContext, DiscordBotForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(intent)
            } else {
                appContext.startService(intent)
            }
        }
    }

    private fun stopForegroundServiceIfIdle() {
        if (activeSockets.isEmpty()) {
            runCatching {
                appContext.stopService(Intent(appContext, DiscordBotForegroundService::class.java))
            }
        }
    }
}
