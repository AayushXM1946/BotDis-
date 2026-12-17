package com.example.discord

import com.example.data.local.BotCommandEntity
import com.example.data.local.EmbedTemplateEntity
import com.example.data.model.CommandArgType
import com.example.data.model.CommandComponentsSpec
import com.example.data.model.CommandTriggerType
import com.example.data.model.DiscordChannelSummary
import com.example.data.model.DiscordRoleSummary
import com.example.data.model.StudioJson
import com.example.security.EncryptedTokenVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class DiscordBotIdentity(
    val userId: String,
    val username: String,
    val discriminator: String,
    val avatarUrl: String?,
    val applicationId: String
)

data class DiscordGuildRemote(
    val id: String,
    val name: String,
    val iconUrl: String?,
    val isOwner: Boolean,
    val permissionsRaw: String,
    val approximateMemberCount: Int
)

data class DiscordGuildLiveDetails(
    val id: String,
    val name: String,
    val iconUrl: String?,
    val memberCount: Int,
    val onlineCount: Int,
    val channels: List<DiscordChannelSummary>,
    val roles: List<DiscordRoleSummary>
)

sealed interface DiscordApiResult<out T> {
    data class Success<T>(val data: T) : DiscordApiResult<T>
    data class Failure(val code: Int, val message: String) : DiscordApiResult<Nothing>
}

/**
 * Production Discord REST API v10 client using OkHttp with automatic HTTP 429 rate-limit backoff.
 * Never logs Authorization headers or raw bot tokens.
 */
class DiscordRestClient(
    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()
) {
    private val baseUrl = "https://discord.com/api/v10"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val userAgent = "DiscordBot (https://discordbotstudio.app, 1.0)"

    suspend fun verifyBotToken(rawToken: String): DiscordApiResult<DiscordBotIdentity> {
        val token = rawToken.trim()
        if (token.isEmpty()) {
            return DiscordApiResult.Failure(400, "Bot token cannot be empty.")
        }
        val meRes = executeJson("GET", "/users/@me", token)
        if (meRes is DiscordApiResult.Failure) return meRes
        val meObj = JSONObject((meRes as DiscordApiResult.Success).data)
        val userId = meObj.optString("id")
        val username = meObj.optString("username")
        val disc = meObj.optString("discriminator", "0")
        val avatarHash = meObj.optString("avatar", "")
        val avatarUrl = if (avatarHash.isNotEmpty() && userId.isNotEmpty()) {
            "https://cdn.discordapp.com/avatars/$userId/$avatarHash.png?size=256"
        } else null

        val appRes = executeJson("GET", "/oauth2/applications/@me", token)
        val appId = when (appRes) {
            is DiscordApiResult.Success -> JSONObject(appRes.data).optString("id", userId)
            is DiscordApiResult.Failure -> userId
        }
        return DiscordApiResult.Success(
            DiscordBotIdentity(
                userId = userId,
                username = username,
                discriminator = disc,
                avatarUrl = avatarUrl,
                applicationId = appId
            )
        )
    }

    suspend fun fetchGatewayUrl(rawToken: String): DiscordApiResult<String> {
        return when (val res = executeJson("GET", "/gateway/bot", rawToken)) {
            is DiscordApiResult.Success -> {
                val url = JSONObject(res.data).optString("url", "wss://gateway.discord.gg")
                DiscordApiResult.Success("$url/?v=10&encoding=json")
            }
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun fetchBotGuilds(rawToken: String): DiscordApiResult<List<DiscordGuildRemote>> {
        return when (val res = executeJson("GET", "/users/@me/guilds?with_counts=true", rawToken)) {
            is DiscordApiResult.Success -> {
                val array = JSONArray(res.data)
                val guilds = buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val id = obj.optString("id")
                        val iconHash = obj.optString("icon", "")
                        val iconUrl = if (iconHash.isNotEmpty()) {
                            "https://cdn.discordapp.com/icons/$id/$iconHash.png?size=128"
                        } else null
                        add(
                            DiscordGuildRemote(
                                id = id,
                                name = obj.optString("name", "Discord Server"),
                                iconUrl = iconUrl,
                                isOwner = obj.optBoolean("owner", false),
                                permissionsRaw = obj.optString("permissions", "0"),
                                approximateMemberCount = obj.optInt("approximate_member_count", 0)
                            )
                        )
                    }
                }
                DiscordApiResult.Success(guilds)
            }
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun fetchGuildChannels(rawToken: String, guildId: String): DiscordApiResult<List<DiscordChannelSummary>> {
        return when (val res = executeJson("GET", "/guilds/$guildId/channels", rawToken)) {
            is DiscordApiResult.Success -> {
                val array = JSONArray(res.data)
                val list = buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val type = obj.optInt("type", -1)
                        if (type == 0 || type == 5 || type == 2 || type == 13) { // TEXT, ANNOUNCEMENT, VOICE, STAGE
                            add(
                                DiscordChannelSummary(
                                    id = obj.optString("id"),
                                    name = obj.optString("name", "channel"),
                                    type = type
                                )
                            )
                        }
                    }
                }
                DiscordApiResult.Success(list)
            }
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun fetchGuildRoles(rawToken: String, guildId: String): DiscordApiResult<List<DiscordRoleSummary>> {
        return when (val res = executeJson("GET", "/guilds/$guildId/roles", rawToken)) {
            is DiscordApiResult.Success -> {
                val array = JSONArray(res.data)
                val list = buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val name = obj.optString("name", "")
                        if (name != "@everyone") {
                            add(
                                DiscordRoleSummary(
                                    id = obj.optString("id"),
                                    name = name,
                                    colorInt = obj.optInt("color", 0)
                                )
                            )
                        }
                    }
                }
                DiscordApiResult.Success(list)
            }
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun fetchGuildLiveDetails(rawToken: String, guildId: String): DiscordGuildLiveDetails? {
        if (guildId.isBlank()) return null
        val guildRes = executeJson("GET", "/guilds/$guildId?with_counts=true", rawToken)
        if (guildRes !is DiscordApiResult.Success) return null
        val obj = runCatching { JSONObject(guildRes.data) }.getOrNull() ?: return null
        val iconHash = obj.optString("icon", "")
        val iconUrl = if (iconHash.isNotEmpty()) {
            "https://cdn.discordapp.com/icons/$guildId/$iconHash.png?size=128"
        } else null
        val approxMembers = obj.optInt("approximate_member_count", 0)
            .takeIf { it > 0 } ?: obj.optInt("member_count", 0)
        val approxPresence = obj.optInt("approximate_presence_count", 0)
        val channels = (fetchGuildChannels(rawToken, guildId) as? DiscordApiResult.Success)?.data ?: emptyList()
        val roles = (fetchGuildRoles(rawToken, guildId) as? DiscordApiResult.Success)?.data ?: emptyList()
        return DiscordGuildLiveDetails(
            id = guildId,
            name = obj.optString("name", "Discord Server"),
            iconUrl = iconUrl,
            memberCount = approxMembers,
            onlineCount = approxPresence,
            channels = channels,
            roles = roles
        )
    }

    suspend fun registerGlobalSlashCommands(
        rawToken: String,
        applicationId: String,
        commands: List<BotCommandEntity>
    ): DiscordApiResult<Int> {
        val slashCommands = commands.filter {
            it.enabled && (it.triggerType == CommandTriggerType.SLASH.name || it.triggerType == CommandTriggerType.BOTH.name)
        }
            .mapNotNull { cmd ->
                val safeName = EncryptedTokenVault.sanitizeDiscordCommandName(cmd.name)
                if (safeName.isEmpty()) null else safeName to cmd
            }
            .sortedBy { (_, cmd) -> cmd.isBuiltIn }
            .distinctBy { (safeName, _) -> safeName }
            .take(100)
        val payload = JSONArray()
        for ((safeName, cmd) in slashCommands) {
            val obj = JSONObject().apply {
                put("name", safeName)
                put("description", cmd.description.ifBlank { "Bot command" }.take(100))
                put("type", 1) // CHAT_INPUT
                val args = StudioJson.decodeArgs(cmd.argumentsJson)
                if (args.isNotEmpty()) {
                    val optionsArr = JSONArray()
                    args.sortedByDescending { it.required }.forEach { arg ->
                        val argType = runCatching { CommandArgType.valueOf(arg.type) }
                            .getOrDefault(CommandArgType.STRING)
                        optionsArr.put(
                            JSONObject().apply {
                                put("name", EncryptedTokenVault.sanitizeDiscordCommandName(arg.name).ifEmpty { "arg" })
                                put("description", arg.description.ifBlank { "Option value" }.take(100))
                                put("type", argType.discordType)
                                put("required", arg.required)
                            }
                        )
                    }
                    put("options", optionsArr)
                }
            }
            payload.put(obj)
        }
        return when (val res = executeJson("PUT", "/applications/$applicationId/commands", rawToken, payload.toString())) {
            is DiscordApiResult.Success -> {
                val registeredCount = runCatching { JSONArray(res.data).length() }.getOrDefault(slashCommands.size)
                DiscordApiResult.Success(registeredCount)
            }
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun sendChannelMessage(
        rawToken: String,
        channelId: String,
        content: String? = null,
        embed: JSONObject? = null,
        components: JSONArray? = null
    ): DiscordApiResult<String> {
        val body = JSONObject().apply {
            if (!content.isNullOrBlank()) put("content", content.take(2000))
            if (embed != null) put("embeds", JSONArray().put(embed))
            if (components != null && components.length() > 0) put("components", components)
        }
        return when (val res = executeJson("POST", "/channels/$channelId/messages", rawToken, body.toString())) {
            is DiscordApiResult.Success -> {
                val messageId = runCatching { JSONObject(res.data).optString("id") }.getOrDefault("")
                DiscordApiResult.Success(messageId)
            }
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun sendChannelImage(
        rawToken: String,
        channelId: String,
        pngBytes: ByteArray,
        fileName: String = "rexter_imagine.png",
        content: String? = null,
        embed: JSONObject? = null
    ): DiscordApiResult<String> = withContext(Dispatchers.IO) {
        try {
            val payloadJson = JSONObject().apply {
                if (!content.isNullOrBlank()) put("content", content.take(2000))
                if (embed != null) {
                    embed.put("image", JSONObject().put("url", "attachment://$fileName"))
                    put("embeds", JSONArray().put(embed))
                }
            }
            val multipart = okhttp3.MultipartBody.Builder()
                .setType(okhttp3.MultipartBody.FORM)
                .addFormDataPart("payload_json", payloadJson.toString())
                .addFormDataPart(
                    "files[0]",
                    fileName,
                    pngBytes.toRequestBody("image/png".toMediaType())
                )
                .build()
            val req = Request.Builder()
                .url("$baseUrl/channels/$channelId/messages")
                .header("User-Agent", userAgent)
                .header("Authorization", "Bot ${rawToken.trim()}")
                .post(multipart)
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    DiscordApiResult.Success(runCatching { JSONObject(body).optString("id") }.getOrDefault(""))
                } else {
                    DiscordApiResult.Failure(resp.code, "Image upload failed (HTTP ${resp.code})")
                }
            }
        } catch (e: Exception) {
            DiscordApiResult.Failure(-1, e.message ?: "Failed to upload image to Discord.")
        }
    }

    suspend fun respondToInteraction(
        interactionId: String,
        interactionToken: String,
        content: String? = null,
        embed: JSONObject? = null,
        components: JSONArray? = null,
        ephemeral: Boolean = false
    ): DiscordApiResult<Unit> {
        val dataObj = JSONObject().apply {
            if (!content.isNullOrBlank()) put("content", content.take(2000))
            if (embed != null) put("embeds", JSONArray().put(embed))
            if (components != null && components.length() > 0) put("components", components)
            if (ephemeral) put("flags", 64)
        }
        val body = JSONObject().apply {
            put("type", 4) // CHANNEL_MESSAGE_WITH_SOURCE
            put("data", dataObj)
        }
        return when (
            val res = executeJson(
                method = "POST",
                path = "/interactions/$interactionId/$interactionToken/callback",
                rawToken = null,
                bodyJson = body.toString()
            )
        ) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun deferInteraction(
        interactionId: String,
        interactionToken: String,
        ephemeral: Boolean = false
    ): DiscordApiResult<Unit> {
        val body = JSONObject().apply {
            put("type", 5) // DEFERRED_CHANNEL_MESSAGE_WITH_SOURCE
            if (ephemeral) put("data", JSONObject().put("flags", 64))
        }
        return when (
            val res = executeJson(
                method = "POST",
                path = "/interactions/$interactionId/$interactionToken/callback",
                rawToken = null,
                bodyJson = body.toString()
            )
        ) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun editInteractionReply(
        applicationId: String,
        interactionToken: String,
        content: String? = null,
        embed: JSONObject? = null,
        components: JSONArray? = null
    ): DiscordApiResult<Unit> {
        val body = JSONObject().apply {
            if (!content.isNullOrBlank()) put("content", content.take(2000))
            if (embed != null) put("embeds", JSONArray().put(embed))
            if (components != null && components.length() > 0) put("components", components)
        }
        return when (
            val res = executeJson(
                method = "PATCH",
                path = "/webhooks/$applicationId/$interactionToken/messages/@original",
                rawToken = null,
                bodyJson = body.toString()
            )
        ) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun editInteractionWithImage(
        applicationId: String,
        interactionToken: String,
        pngBytes: ByteArray,
        fileName: String = "rexter_imagine.png",
        embed: JSONObject
    ): DiscordApiResult<Unit> = withContext(Dispatchers.IO) {
        try {
            embed.put("image", JSONObject().put("url", "attachment://$fileName"))
            val payloadJson = JSONObject().put("embeds", JSONArray().put(embed))
            val multipart = okhttp3.MultipartBody.Builder()
                .setType(okhttp3.MultipartBody.FORM)
                .addFormDataPart("payload_json", payloadJson.toString())
                .addFormDataPart("files[0]", fileName, pngBytes.toRequestBody("image/png".toMediaType()))
                .build()
            val req = Request.Builder()
                .url("$baseUrl/webhooks/$applicationId/$interactionToken/messages/@original")
                .header("User-Agent", userAgent)
                .patch(multipart)
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) DiscordApiResult.Success(Unit)
                else DiscordApiResult.Failure(resp.code, "Follow-up image upload failed (HTTP ${resp.code})")
            }
        } catch (e: Exception) {
            DiscordApiResult.Failure(-1, e.message ?: "Failed to post AI artwork.")
        }
    }

    suspend fun deleteMessage(rawToken: String, channelId: String, messageId: String): DiscordApiResult<Unit> {
        return when (val res = executeJson("DELETE", "/channels/$channelId/messages/$messageId", rawToken)) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun purgeMessages(rawToken: String, channelId: String, amount: Int): DiscordApiResult<Int> {
        val clamped = amount.coerceIn(1, 100)
        val fetchRes = executeJson("GET", "/channels/$channelId/messages?limit=$clamped", rawToken)
        if (fetchRes is DiscordApiResult.Failure) return fetchRes
        val arr = JSONArray((fetchRes as DiscordApiResult.Success).data)
        val ids = buildList {
            for (i in 0 until arr.length()) {
                val id = arr.getJSONObject(i).optString("id")
                if (id.isNotEmpty()) add(id)
            }
        }
        if (ids.isEmpty()) return DiscordApiResult.Success(0)
        if (ids.size == 1) {
            val del = deleteMessage(rawToken, channelId, ids.first())
            return if (del is DiscordApiResult.Success) DiscordApiResult.Success(1)
            else (del as DiscordApiResult.Failure)
        }
        val body = JSONObject().put("messages", JSONArray(ids))
        return when (val res = executeJson("POST", "/channels/$channelId/messages/bulk-delete", rawToken, body.toString())) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(ids.size)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun addReaction(rawToken: String, channelId: String, messageId: String, emoji: String): DiscordApiResult<Unit> {
        val encoded = URLEncoder.encode(emoji, "UTF-8")
        return when (val res = executeJson("PUT", "/channels/$channelId/messages/$messageId/reactions/$encoded/@me", rawToken, "")) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun assignRole(rawToken: String, guildId: String, userId: String, roleId: String): DiscordApiResult<Unit> {
        return when (val res = executeJson("PUT", "/guilds/$guildId/members/$userId/roles/$roleId", rawToken, "")) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun removeRole(rawToken: String, guildId: String, userId: String, roleId: String): DiscordApiResult<Unit> {
        return when (val res = executeJson("DELETE", "/guilds/$guildId/members/$userId/roles/$roleId", rawToken)) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun kickMember(rawToken: String, guildId: String, userId: String, reason: String?): DiscordApiResult<Unit> {
        val headers = if (!reason.isNullOrBlank()) mapOf("X-Audit-Log-Reason" to URLEncoder.encode(reason.take(200), "UTF-8")) else emptyMap()
        return when (val res = executeJson("DELETE", "/guilds/$guildId/members/$userId", rawToken, extraHeaders = headers)) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun banMember(rawToken: String, guildId: String, userId: String, reason: String?): DiscordApiResult<Unit> {
        val headers = if (!reason.isNullOrBlank()) mapOf("X-Audit-Log-Reason" to URLEncoder.encode(reason.take(200), "UTF-8")) else emptyMap()
        val body = JSONObject().put("delete_message_seconds", 0).toString()
        return when (val res = executeJson("PUT", "/guilds/$guildId/bans/$userId", rawToken, body, headers)) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun unbanMember(rawToken: String, guildId: String, userId: String, reason: String? = null): DiscordApiResult<Unit> {
        val headers = if (!reason.isNullOrBlank()) mapOf("X-Audit-Log-Reason" to URLEncoder.encode(reason.take(200), "UTF-8")) else emptyMap()
        return when (val res = executeJson("DELETE", "/guilds/$guildId/bans/$userId", rawToken, extraHeaders = headers)) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun updateChannelSlowmode(rawToken: String, channelId: String, seconds: Int): DiscordApiResult<Unit> {
        val clamped = seconds.coerceIn(0, 21600)
        val body = JSONObject().put("rate_limit_per_user", clamped).toString()
        return when (val res = executeJson("PATCH", "/channels/$channelId", rawToken, body)) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun lockOrUnlockChannel(
        rawToken: String,
        channelId: String,
        guildId: String,
        locked: Boolean
    ): DiscordApiResult<Unit> {
        val sendMessagesBit = "2048" // SEND_MESSAGES = 1 << 11
        val body = JSONObject().apply {
            if (locked) {
                put("deny", sendMessagesBit)
                put("allow", "0")
            } else {
                put("deny", "0")
                put("allow", "0")
            }
            put("type", 0) // role overwrite for @everyone
        }.toString()
        return when (val res = executeJson("PUT", "/channels/$channelId/permissions/$guildId", rawToken, body)) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun updateBotProfile(
        rawToken: String,
        username: String?,
        avatarDataUri: String? = null,
        bannerDataUri: String? = null
    ): DiscordApiResult<DiscordBotIdentity> {
        val body = JSONObject().apply {
            if (!username.isNullOrBlank()) put("username", username.trim().take(32))
            if (!avatarDataUri.isNullOrBlank()) put("avatar", avatarDataUri)
            if (!bannerDataUri.isNullOrBlank()) put("banner", bannerDataUri)
        }.toString()
        return when (val res = executeJson("PATCH", "/users/@me", rawToken, body)) {
            is DiscordApiResult.Success -> verifyBotToken(rawToken)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun updateBotApplication(
        rawToken: String,
        description: String?,
        iconDataUri: String? = null
    ): DiscordApiResult<Unit> {
        val body = JSONObject().apply {
            if (description != null) put("description", description.trim().take(400))
            if (!iconDataUri.isNullOrBlank()) put("icon", iconDataUri)
        }.toString()
        return when (val res = executeJson("PATCH", "/oauth2/applications/@me", rawToken, body)) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun timeoutMember(
        rawToken: String,
        guildId: String,
        userId: String,
        durationMinutes: Int,
        reason: String?
    ): DiscordApiResult<Unit> {
        val clampedMins = durationMinutes.coerceIn(1, 40320)
        val until = Date(System.currentTimeMillis() + clampedMins * 60_000L)
        val isoFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val body = JSONObject().put("communication_disabled_until", isoFormatter.format(until)).toString()
        val headers = if (!reason.isNullOrBlank()) mapOf("X-Audit-Log-Reason" to URLEncoder.encode(reason.take(200), "UTF-8")) else emptyMap()
        return when (val res = executeJson("PATCH", "/guilds/$guildId/members/$userId", rawToken, body, headers)) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(Unit)
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun createPrivateTicketChannel(
        rawToken: String,
        guildId: String,
        channelName: String,
        categoryId: String,
        openerUserId: String,
        supportRoleIds: List<String>
    ): DiscordApiResult<String> {
        val overwrites = JSONArray().apply {
            // Deny @everyone VIEW_CHANNEL (1024)
            put(JSONObject().put("id", guildId).put("type", 0).put("deny", "1024"))
            // Allow opener VIEW_CHANNEL | SEND_MESSAGES | READ_MESSAGE_HISTORY
            if (openerUserId.isNotBlank()) {
                put(JSONObject().put("id", openerUserId).put("type", 1).put("allow", "68608"))
            }
            supportRoleIds.forEach { roleId ->
                put(JSONObject().put("id", roleId).put("type", 0).put("allow", "68608"))
            }
        }
        val body = JSONObject().apply {
            put("name", channelName.lowercase().take(90))
            put("type", 0)
            if (categoryId.isNotBlank()) put("parent_id", categoryId)
            put("permission_overwrites", overwrites)
        }
        return when (val res = executeJson("POST", "/guilds/$guildId/channels", rawToken, body.toString())) {
            is DiscordApiResult.Success -> DiscordApiResult.Success(JSONObject(res.data).optString("id"))
            is DiscordApiResult.Failure -> res
        }
    }

    suspend fun fetchChannelMessages(rawToken: String, channelId: String, limit: Int = 30): DiscordApiResult<String> {
        return when (val res = executeJson("GET", "/channels/$channelId/messages?limit=${limit.coerceIn(1, 50)}", rawToken)) {
            is DiscordApiResult.Success -> {
                val arr = JSONArray(res.data)
                val lines = buildList {
                    for (i in arr.length() - 1 downTo 0) {
                        val m = arr.getJSONObject(i)
                        val author = m.optJSONObject("author")?.optString("username", "User") ?: "User"
                        val content = m.optString("content", "").ifBlank { "[embed/attachment]" }
                        add("$author: $content")
                    }
                }
                DiscordApiResult.Success(lines.joinToString("\n"))
            }
            is DiscordApiResult.Failure -> res
        }
    }

    data class RemoteUserProfile(val username: String, val bannerUrl: String?)

    suspend fun fetchUserProfile(rawToken: String, userId: String): RemoteUserProfile? {
        return when (val res = executeJson("GET", "/users/$userId", rawToken)) {
            is DiscordApiResult.Success -> {
                val obj = JSONObject(res.data)
                val bannerHash = obj.optString("banner", "")
                val bannerUrl = if (bannerHash.isNotEmpty()) {
                    "https://cdn.discordapp.com/banners/$userId/$bannerHash.png?size=600"
                } else null
                RemoteUserProfile(obj.optString("username", "User"), bannerUrl)
            }
            is DiscordApiResult.Failure -> null
        }
    }

    data class SpotifyOEmbedMeta(val title: String, val author: String, val thumbnailUrl: String)

    suspend fun fetchSpotifyOEmbedMetadata(spotifyUrl: String): SpotifyOEmbedMeta? = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(spotifyUrl, "UTF-8")
            val req = Request.Builder()
                .url("https://open.spotify.com/oembed?url=$encoded")
                .header("Accept", "application/json")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                SpotifyOEmbedMeta(
                    title = json.optString("title", "Spotify Track"),
                    author = json.optString("author_name", "Spotify"),
                    thumbnailUrl = json.optString("thumbnail_url", "")
                )
            }
        }.getOrNull()
    }

    suspend fun fetchYouTubeOEmbedMetadata(youtubeWatchUrl: String): SpotifyOEmbedMeta? = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(youtubeWatchUrl, "UTF-8")
            val req = Request.Builder()
                .url("https://www.youtube.com/oembed?url=$encoded&format=json")
                .header("Accept", "application/json")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string().orEmpty())
                SpotifyOEmbedMeta(
                    title = json.optString("title", "YouTube Music Track"),
                    author = json.optString("author_name", "YouTube"),
                    thumbnailUrl = json.optString("thumbnail_url", "")
                )
            }
        }.getOrNull()
    }

    data class LegalAudioSearchHit(
        val title: String,
        val artist: String,
        val previewUrl: String,
        val thumbnailUrl: String,
        val durationSec: Int
    )

    suspend fun searchLegalItunesPreview(query: String): LegalAudioSearchHit? = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext null
        runCatching {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val req = Request.Builder()
                .url("https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=1")
                .header("Accept", "application/json")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val results = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return@use null
                if (results.length() == 0) return@use null
                val item = results.getJSONObject(0)
                val preview = EncryptedTokenVault.validateHttpsUrl(item.optString("previewUrl", "")) ?: return@use null
                val art = item.optString("artworkUrl100", "").replace("100x100bb", "600x600bb")
                LegalAudioSearchHit(
                    title = item.optString("trackName", clean),
                    artist = item.optString("artistName", "Artist"),
                    previewUrl = preview,
                    thumbnailUrl = EncryptedTokenVault.validateHttpsUrl(art).orEmpty(),
                    durationSec = 30
                )
            }
        }.getOrNull()
    }

    private suspend fun executeJson(
        method: String,
        path: String,
        rawToken: String?,
        bodyJson: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        attempt: Int = 0
    ): DiscordApiResult<String> = withContext(Dispatchers.IO) {
        try {
            val builder = Request.Builder()
                .url("$baseUrl$path")
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
            if (!rawToken.isNullOrBlank()) {
                builder.header("Authorization", "Bot ${rawToken.trim()}")
            }
            extraHeaders.forEach { (k, v) -> builder.header(k, v) }

            val requestBody = when (method) {
                "POST", "PUT", "PATCH" -> (bodyJson ?: "{}").toRequestBody(jsonMediaType)
                else -> null
            }
            builder.method(method, requestBody)

            okHttpClient.newCall(builder.build()).execute().use { response ->
                val respBody = response.body?.string().orEmpty()
                if (response.code == 429 && attempt < 2) {
                    val retryAfterSec = runCatching {
                        JSONObject(respBody).optDouble("retry_after", 1.5)
                    }.getOrDefault(1.5)
                    delay((retryAfterSec * 1000).toLong().coerceIn(500L, 6000L))
                    return@withContext executeJson(method, path, rawToken, bodyJson, extraHeaders, attempt + 1)
                }
                if (response.isSuccessful) {
                    DiscordApiResult.Success(respBody)
                } else {
                    val parsedMsg = runCatching {
                        JSONObject(respBody).optString("message")
                    }.getOrNull().takeUnless { it.isNullOrBlank() }
                        ?: when (response.code) {
                            401 -> "Unauthorized: Discord rejected this bot token."
                            403 -> "Missing Permissions: Bot lacks Discord permissions for this action."
                            404 -> "Resource not found on Discord."
                            else -> "Discord API HTTP ${response.code}"
                        }
                    DiscordApiResult.Failure(response.code, parsedMsg)
                }
            }
        } catch (e: Exception) {
            DiscordApiResult.Failure(-1, e.message ?: "Network error contacting Discord API.")
        }
    }

    companion object {
        fun buildEmbedJson(template: EmbedTemplateEntity): JSONObject {
            val fields = StudioJson.decodeEmbedFields(template.fieldsJson)
            return JSONObject().apply {
                if (template.title.isNotBlank()) put("title", template.title.take(256))
                if (template.description.isNotBlank()) put("description", template.description.take(4096))
                put("color", parseHexColorInt(template.colorHex))
                if (template.authorName.isNotBlank()) {
                    put("author", JSONObject().apply {
                        put("name", template.authorName.take(256))
                        EncryptedTokenVault.validateHttpsUrl(template.authorIconUrl)?.let { put("icon_url", it) }
                    })
                }
                EncryptedTokenVault.validateHttpsUrl(template.thumbnailUrl)?.let {
                    put("thumbnail", JSONObject().put("url", it))
                }
                EncryptedTokenVault.validateHttpsUrl(template.imageUrl)?.let {
                    put("image", JSONObject().put("url", it))
                }
                if (template.footerText.isNotBlank()) {
                    put("footer", JSONObject().put("text", template.footerText.take(2048)))
                }
                if (template.showTimestamp) {
                    val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }.format(Date())
                    put("timestamp", iso)
                }
                if (fields.isNotEmpty()) {
                    val arr = JSONArray()
                    fields.take(25).forEach { field ->
                        if (field.name.isNotBlank() && field.value.isNotBlank()) {
                            arr.put(
                                JSONObject().apply {
                                    put("name", field.name.take(256))
                                    put("value", field.value.take(1024))
                                    put("inline", field.inline)
                                }
                            )
                        }
                    }
                    if (arr.length() > 0) put("fields", arr)
                }
            }
        }

        fun buildComponentsJson(spec: CommandComponentsSpec): JSONArray {
            val rows = JSONArray()
            if (spec.buttons.isNotEmpty()) {
                val btnRow = JSONArray()
                spec.buttons.take(5).forEach { btn ->
                    btnRow.put(
                        JSONObject().apply {
                            put("type", 2) // BUTTON
                            put("style", btn.style.coerceIn(1, 4))
                            put("label", btn.label.ifBlank { "Action" }.take(80))
                            put("custom_id", "studio_btn:${btn.id}")
                        }
                    )
                }
                rows.put(JSONObject().put("type", 1).put("components", btnRow))
            }
            if (spec.selectOptions.isNotEmpty()) {
                val optionsArr = JSONArray()
                spec.selectOptions.take(25).forEach { opt ->
                    optionsArr.put(
                        JSONObject().apply {
                            put("label", opt.label.ifBlank { "Option" }.take(100))
                            put("value", opt.value.ifBlank { opt.label }.take(100))
                            if (opt.description.isNotBlank()) put("description", opt.description.take(100))
                        }
                    )
                }
                val selectMenu = JSONObject().apply {
                    put("type", 3) // STRING_SELECT
                    put("custom_id", "studio_select:main")
                    put("placeholder", spec.selectPlaceholder.ifBlank { "Select an option..." }.take(150))
                    put("options", optionsArr)
                }
                rows.put(JSONObject().put("type", 1).put("components", JSONArray().put(selectMenu)))
            }
            return rows
        }

        fun parseHexColorInt(hex: String): Int {
            val clean = hex.trim().removePrefix("#")
            return runCatching { clean.toInt(16) and 0xFFFFFF }.getOrDefault(0x5865F2)
        }
    }
}
