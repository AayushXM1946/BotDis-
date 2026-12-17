package com.example.runtime

import com.example.data.local.AnalyticsEventEntity
import com.example.data.local.BotCommandEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.ModerationWarningEntity
import com.example.data.model.AutomationActionType
import com.example.data.model.AutomationTriggerType
import com.example.data.model.CommandResponseType
import com.example.data.model.CommandTriggerType
import com.example.data.model.DiscordPermissionFlag
import com.example.data.model.StudioJson
import com.example.data.repository.AdvancedModulesRepository
import com.example.data.repository.BotStudioRepository
import com.example.discord.DiscordApiResult
import com.example.discord.DiscordRestClient
import com.example.security.EncryptedTokenVault
import com.example.security.PasswordHasher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Executes real Discord slash/prefix commands, interactive components, multi-step automations,
 * welcome/goodbye handlers, and real-time moderation shields using Discord REST API v10.
 */
class CommandAndAutomationProcessor(
    private val repository: BotStudioRepository,
    private val restClient: DiscordRestClient,
    private val advancedRouter: AdvancedEventRouter
) {
    private val cooldowns = ConcurrentHashMap<String, Long>()
    private val spamBuckets = ConcurrentHashMap<String, MutableList<Long>>()
    private val lastMessageNormalized = ConcurrentHashMap<String, String>()
    private val raidJoinBuckets = ConcurrentHashMap<String, MutableList<Long>>()
    private val autoDeleteScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val aiCommandNames = setOf("ai", "ai-story", "ai-meme", "ai-quiz", "ai-code", "ai-translate", "imagine")

    suspend fun handleInteractionCreate(
        bot: BotProjectEntity,
        rawToken: String,
        payload: JSONObject,
        gatewayLatencyMs: Long,
        startedAtMs: Long
    ) {
        val type = payload.optInt("type", 0)
        val interactionId = payload.optString("id")
        val interactionToken = payload.optString("token")
        val applicationId = payload.optString("application_id")
        val guildId = payload.optString("guild_id", "")
        val channelId = payload.optString("channel_id", "")
        val memberObj = payload.optJSONObject("member")
        val userObj = memberObj?.optJSONObject("user") ?: payload.optJSONObject("user")
        val userId = userObj?.optString("id", "") ?: ""
        val username = userObj?.optString("username", "User") ?: "User"
        val memberPerms = memberObj?.optString("permissions", "0")?.toLongOrNull() ?: 0L
        val memberRoleIds = extractRoleIds(memberObj)

        if (advancedRouter.isBlocked(guildId, userId)) return

        if (type == 3) {
            // MESSAGE_COMPONENT (Button or Select Menu interaction)
            val data = payload.optJSONObject("data") ?: return
            val customId = data.optString("custom_id", "")
            val valuesArr = data.optJSONArray("values")
            val selectedValues = mutableListOf<String>()
            if (valuesArr != null) {
                for (i in 0 until valuesArr.length()) selectedValues.add(valuesArr.optString(i))
            }
            val handledAdvanced = advancedRouter.handleAdvancedComponentInteraction(
                bot = bot,
                rawToken = rawToken,
                interactionId = interactionId,
                interactionToken = interactionToken,
                guildId = guildId,
                channelId = channelId,
                userId = userId,
                username = username,
                memberRoleIds = memberRoleIds,
                customId = customId,
                selectedValues = selectedValues
            )
            if (handledAdvanced) return

            val replyText = if (customId.startsWith("studio_select:") && selectedValues.isNotEmpty()) {
                "Selected option: **${selectedValues.first()}**"
            } else {
                val btnId = customId.removePrefix("studio_btn:")
                val commands = repository.getEnabledCommands(bot.id)
                commands.asSequence()
                    .flatMap { StudioJson.decodeComponents(it.componentsJson).buttons.asSequence() }
                    .firstOrNull { it.id == btnId }
                    ?.replyText
                    ?.takeIf { it.isNotBlank() }
                    ?: "Action confirmed by $username."
            }
            restClient.respondToInteraction(interactionId, interactionToken, content = replyText, ephemeral = true)
            repository.logActivity(bot.id, "INFO", "COMMAND", "Handled interactive component '$customId' from $username")
            return
        }

        if (type != 2) return // Only APPLICATION_COMMAND beyond component interactions
        val data = payload.optJSONObject("data") ?: return
        val commandName = data.optString("name").lowercase()
        val startMs = System.currentTimeMillis()
        val commands = repository.getEnabledCommands(bot.id)
        val cmd = findCommandByNameOrAlias(commands, commandName)

        if (cmd == null) {
            restClient.respondToInteraction(
                interactionId,
                interactionToken,
                content = "Command `/$commandName` is currently disabled in Discord Bot Studio.",
                ephemeral = true
            )
            return
        }

        // Check permission requirements on invoking Discord member
        if (!hasRequiredDiscordPermission(cmd.requiredPermission, memberPerms)) {
            restClient.respondToInteraction(
                interactionId,
                interactionToken,
                content = "You lack the `${cmd.requiredPermission}` permission required to run `/$commandName`.",
                ephemeral = true
            )
            repository.logActivity(bot.id, "WARN", "MODERATION", "Blocked /$commandName by $username (missing ${cmd.requiredPermission})")
            return
        }

        // Check per-command allowed channels & allowed roles
        val allowedChannels = cmd.allowedChannelIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (allowedChannels.isNotEmpty() && channelId !in allowedChannels) {
            restClient.respondToInteraction(
                interactionId,
                interactionToken,
                content = "`/${cmd.name}` is restricted to specific channels configured in ReXTer.",
                ephemeral = true
            )
            return
        }
        val allowedRoles = cmd.allowedRoleIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (allowedRoles.isNotEmpty() && memberRoleIds.none { it in allowedRoles }) {
            restClient.respondToInteraction(
                interactionId,
                interactionToken,
                content = "You need an authorized role to run `/${cmd.name}`.",
                ephemeral = true
            )
            return
        }

        // Check per-user cooldown
        val remainingSec = checkAndSetCooldown(bot.id, cmd.name, userId, cmd.cooldownSeconds)
        if (remainingSec > 0) {
            restClient.respondToInteraction(
                interactionId,
                interactionToken,
                content = "Please wait ${remainingSec}s before using `/$commandName` again.",
                ephemeral = true
            )
            return
        }

        val optionsMap = mutableMapOf<String, String>()
        val optionsArr = data.optJSONArray("options")
        if (optionsArr != null) {
            for (i in 0 until optionsArr.length()) {
                val opt = optionsArr.getJSONObject(i)
                optionsMap[opt.optString("name")] = opt.opt("value")?.toString().orEmpty()
            }
        }
        val resolvedUsers = data.optJSONObject("resolved")?.optJSONObject("users")

        val deferredCommandNames = aiCommandNames + setOf("play", "join")
        val isDeferredAi = cmd.name.lowercase() in deferredCommandNames && applicationId.isNotBlank()
        if (isDeferredAi) {
            restClient.deferInteraction(interactionId, interactionToken, ephemeral = false)
        }

        val success = executeCommandLogic(
            bot = bot,
            cmd = cmd,
            allCommands = commands,
            rawToken = rawToken,
            guildId = guildId,
            channelId = channelId,
            invokerId = userId,
            invokerName = username,
            invokerAvatar = userObj?.optString("avatar", ""),
            memberRoleIds = memberRoleIds,
            options = optionsMap,
            resolvedUsers = resolvedUsers,
            gatewayLatencyMs = gatewayLatencyMs,
            startedAtMs = startedAtMs,
            interactionAppId = applicationId.takeIf { isDeferredAi },
            interactionToken = interactionToken.takeIf { isDeferredAi },
            replyHandler = { text, embed, components, ephemeral ->
                if (isDeferredAi) {
                    restClient.editInteractionReply(applicationId, interactionToken, text, embed, components)
                } else {
                    restClient.respondToInteraction(interactionId, interactionToken, text, embed, components, ephemeral)
                }
            }
        )

        val elapsed = System.currentTimeMillis() - startMs
        repository.recordAnalytics(
            AnalyticsEventEntity(
                botId = bot.id,
                serverId = guildId.ifBlank { null },
                eventType = if (success) "COMMAND_EXECUTED" else "ERROR",
                commandName = cmd.name,
                userIdHash = PasswordHasher.hashUserIdForAnalytics(userId),
                success = success,
                latencyMs = elapsed
            )
        )
        repository.logActivity(
            bot.id,
            if (success) "INFO" else "ERROR",
            "COMMAND",
            "Executed /${cmd.name} for $username (${elapsed}ms)"
        )
    }

    suspend fun handleMessageCreate(
        bot: BotProjectEntity,
        rawToken: String,
        payload: JSONObject,
        gatewayLatencyMs: Long,
        startedAtMs: Long
    ) {
        val author = payload.optJSONObject("author") ?: return
        if (author.optBoolean("bot", false)) return

        val content = payload.optString("content", "")
        val channelId = payload.optString("channel_id", "")
        val messageId = payload.optString("id", "")
        val guildId = payload.optString("guild_id", "")
        val userId = author.optString("id", "")
        val username = author.optString("username", "Member")

        if (advancedRouter.isBlocked(guildId, userId)) return

        val memberRoleIds = extractRoleIds(payload.optJSONObject("member"))
        val mentionsArr = payload.optJSONArray("mentions")
        val mentionedIds = buildList {
            if (mentionsArr != null) {
                for (i in 0 until mentionsArr.length()) {
                    mentionsArr.optJSONObject(i)?.optString("id")?.takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }
        }

        // 1. Moderation Shield (Anti-Spam, Anti-Link, Word Filter)
        val server = if (guildId.isNotEmpty()) repository.getServer(bot.id, guildId) else null
        if (bot.moderationEnabled && (server == null || server.moderationModuleEnabled)) {
            val violated = runModerationShield(bot, rawToken, guildId, channelId, messageId, userId, username, content)
            if (violated) return
        }

        // 1b. Leveling XP + Custom Autoresponders + AFK + Sticky
        advancedRouter.onMessageReceived(bot, rawToken, guildId, channelId, messageId, userId, username, memberRoleIds, content, mentionedIds)

        // 2. Prefix Commands (matching name or aliases)
        val activePrefix = server?.prefixOverride?.takeIf { it.isNotBlank() } ?: bot.commandPrefix
        if (activePrefix.isNotEmpty() && content.startsWith(activePrefix)) {
            val trimmedAfterPrefix = content.removePrefix(activePrefix).trim()
            val parts = trimmedAfterPrefix.split(Regex("\\s+"))
            val cmdName = parts.firstOrNull()?.lowercase().orEmpty()
            val argText = trimmedAfterPrefix.drop(cmdName.length).trim()
            val commands = repository.getEnabledCommands(bot.id)
            val eligible = commands.filter {
                it.triggerType == CommandTriggerType.PREFIX.name || it.triggerType == CommandTriggerType.BOTH.name
            }
            val cmd = findCommandByNameOrAlias(eligible, cmdName)
            if (cmd != null) {
                val allowedChannels = cmd.allowedChannelIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                if (allowedChannels.isNotEmpty() && channelId !in allowedChannels) return
                val allowedRoles = cmd.allowedRoleIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                if (allowedRoles.isNotEmpty() && memberRoleIds.none { it in allowedRoles }) return

                val remainingSec = checkAndSetCooldown(bot.id, cmd.name, userId, cmd.cooldownSeconds)
                if (remainingSec == 0L) {
                    val startMs = System.currentTimeMillis()
                    val optionsMap = mutableMapOf<String, String>()
                    val declaredArgs = StudioJson.decodeArgs(cmd.argumentsJson)
                    if (declaredArgs.isNotEmpty() && argText.isNotEmpty()) {
                        optionsMap[declaredArgs.first().name] = argText
                    }
                    val ok = executeCommandLogic(
                        bot = bot,
                        cmd = cmd,
                        allCommands = commands,
                        rawToken = rawToken,
                        guildId = guildId,
                        channelId = channelId,
                        invokerId = userId,
                        invokerName = username,
                        invokerAvatar = author.optString("avatar", ""),
                        memberRoleIds = memberRoleIds,
                        options = optionsMap,
                        resolvedUsers = null,
                        gatewayLatencyMs = gatewayLatencyMs,
                        startedAtMs = startedAtMs,
                        interactionAppId = null,
                        interactionToken = null,
                        replyHandler = { text, embed, components, _ ->
                            when (val res = restClient.sendChannelMessage(rawToken, channelId, text, embed, components)) {
                                is DiscordApiResult.Success -> {
                                    if (cmd.autoDeleteSeconds > 0 && res.data.isNotBlank()) {
                                        val sentMsgId = res.data
                                        val delayMs = cmd.autoDeleteSeconds.coerceIn(2, 300) * 1000L
                                        autoDeleteScope.launch {
                                            delay(delayMs)
                                            restClient.deleteMessage(rawToken, channelId, sentMsgId)
                                        }
                                    }
                                    DiscordApiResult.Success(Unit)
                                }
                                is DiscordApiResult.Failure -> res
                            }
                        }
                    )
                    repository.recordAnalytics(
                        AnalyticsEventEntity(
                            botId = bot.id,
                            serverId = guildId.ifBlank { null },
                            eventType = if (ok) "COMMAND_EXECUTED" else "ERROR",
                            commandName = cmd.name,
                            userIdHash = PasswordHasher.hashUserIdForAnalytics(userId),
                            success = ok,
                            latencyMs = System.currentTimeMillis() - startMs
                        )
                    )
                }
            }
        }

        // 3. Automation Triggers for MESSAGE_SENT
        if (bot.automationsEnabled && (server == null || server.automationsModuleEnabled)) {
            triggerAutomations(
                bot = bot,
                rawToken = rawToken,
                trigger = AutomationTriggerType.MESSAGE_SENT,
                guildId = guildId,
                channelId = channelId,
                messageId = messageId,
                userId = userId,
                username = username,
                matchContent = content
            )
        }
    }

    suspend fun handleMemberJoin(bot: BotProjectEntity, rawToken: String, payload: JSONObject) {
        val guildId = payload.optString("guild_id", "")
        val user = payload.optJSONObject("user") ?: return
        val userId = user.optString("id", "")
        val username = user.optString("username", "New Member")
        val server = if (guildId.isNotEmpty()) repository.getServer(bot.id, guildId) else null
        val serverName = server?.name ?: "this server"

        // Anti-Raid & Suspicious New Account Detection (#10, #18)
        if (bot.moderationEnabled) {
            val mod = repository.getModerationConfig(bot.id)
            if (mod != null && mod.minAccountAgeDays > 0 && userId.isNotBlank() && mod.logChannelId.isNotBlank()) {
                val ageDays = AdvancedModulesRepository.discordAccountAgeDaysFromSnowflake(userId)
                if (ageDays < mod.minAccountAgeDays) {
                    val alert = JSONObject().apply {
                        put("title", "Suspicious New Account Joined")
                        put("description", "<@$userId> (`$username`) joined **$serverName** with an account age of **$ageDays day(s)** (minimum configured: ${mod.minAccountAgeDays} days).")
                        put("color", 0xF0B232)
                    }
                    restClient.sendChannelMessage(rawToken, mod.logChannelId, embed = alert)
                    repository.logActivity(bot.id, "WARN", "MODERATION", "Suspicious account alert: $username (${ageDays}d old) joined $serverName")
                }
            }
            if (mod != null && mod.antiRaidEnabled && guildId.isNotEmpty()) {
                val now = System.currentTimeMillis()
                val list = raidJoinBuckets.getOrPut("${bot.id}:$guildId") { mutableListOf() }
                val joinsInMinute = synchronized(list) {
                    list.removeAll { now - it > 60_000L }
                    list.add(now)
                    list.size
                }
                if (joinsInMinute >= mod.raidJoinThresholdPerMinute && mod.logChannelId.isNotBlank()) {
                    val alert = JSONObject().apply {
                        put("title", "Anti-Raid Alert Triggered")
                        put("description", "$joinsInMinute members joined **$serverName** within 60 seconds. Review invite links immediately.")
                        put("color", 0xF23F43)
                    }
                    restClient.sendChannelMessage(rawToken, mod.logChannelId, embed = alert)
                    repository.logActivity(bot.id, "WARN", "MODERATION", "Anti-raid threshold triggered in $serverName ($joinsInMinute joins/min)")
                }
            }
        }

        // Welcome Module
        if (bot.welcomeEnabled && (server == null || server.welcomeModuleEnabled)) {
            val welcome = repository.getWelcomeConfig(bot.id)
            if (welcome != null) {
                if (welcome.autoRoleId.isNotBlank() && guildId.isNotEmpty() && userId.isNotEmpty()) {
                    restClient.assignRole(rawToken, guildId, userId, welcome.autoRoleId)
                }
                if (welcome.channelId.isNotBlank()) {
                    val rendered = welcome.messageTemplate
                        .replace("{user}", "<@$userId>")
                        .replace("{username}", username)
                        .replace("{server}", serverName)
                        .replace("{memberCount}", ((server?.memberCount ?: 0) + 1).toString())
                    if (welcome.useEmbed) {
                        val embed = JSONObject().apply {
                            put("title", welcome.embedTitle.ifBlank { "Welcome!" })
                            put("description", rendered)
                            put("color", DiscordRestClient.parseHexColorInt(welcome.embedColorHex))
                            EncryptedTokenVault.validateHttpsUrl(welcome.welcomeImageUrl)?.let {
                                put("image", JSONObject().put("url", it))
                            }
                        }
                        restClient.sendChannelMessage(rawToken, welcome.channelId, embed = embed)
                    } else {
                        restClient.sendChannelMessage(rawToken, welcome.channelId, content = rendered)
                    }
                    repository.logActivity(bot.id, "INFO", "AUTOMATION", "Sent welcome greeting for $username in $serverName")
                }
            }
        }

        if (bot.automationsEnabled && (server == null || server.automationsModuleEnabled)) {
            triggerAutomations(bot, rawToken, AutomationTriggerType.MEMBER_JOIN, guildId, "", "", userId, username, username)
        }
    }

    suspend fun handleMemberLeave(bot: BotProjectEntity, rawToken: String, payload: JSONObject) {
        val guildId = payload.optString("guild_id", "")
        val user = payload.optJSONObject("user") ?: return
        val userId = user.optString("id", "")
        val username = user.optString("username", "Member")
        val server = if (guildId.isNotEmpty()) repository.getServer(bot.id, guildId) else null

        if (bot.welcomeEnabled && (server == null || server.welcomeModuleEnabled)) {
            val welcome = repository.getWelcomeConfig(bot.id)
            if (welcome != null && welcome.goodbyeEnabled && welcome.channelId.isNotBlank()) {
                val msg = welcome.goodbyeMessage
                    .replace("{user}", username)
                    .replace("{server}", server?.name ?: "the server")
                restClient.sendChannelMessage(rawToken, welcome.channelId, content = msg)
            }
        }
        if (bot.automationsEnabled) {
            triggerAutomations(bot, rawToken, AutomationTriggerType.MEMBER_LEAVE, guildId, "", "", userId, username, username)
        }
    }

    suspend fun handleGatewayAutomationEvent(
        bot: BotProjectEntity,
        rawToken: String,
        trigger: AutomationTriggerType,
        payload: JSONObject
    ) {
        if (!bot.automationsEnabled) return
        val guildId = payload.optString("guild_id", "")
        val channelId = payload.optString("channel_id", "")
        val messageId = payload.optString("id", payload.optString("message_id", ""))
        val user = payload.optJSONObject("user")
        val userId = user?.optString("id") ?: payload.optString("user_id", "")
        val username = user?.optString("username", "Member") ?: "Member"
        val matchHint = payload.optString("nick", payload.optJSONObject("emoji")?.optString("name", "") ?: "")
        triggerAutomations(bot, rawToken, trigger, guildId, channelId, messageId, userId, username, matchHint)
    }

    suspend fun triggerScheduledAutomations(bot: BotProjectEntity, rawToken: String) {
        if (!bot.automationsEnabled) return
        val now = System.currentTimeMillis()
        val workflows = repository.getEnabledAutomations(bot.id)
            .filter { it.triggerType == AutomationTriggerType.SCHEDULED_EVENT.name }
        for (wf in workflows) {
            val intervalMs = wf.intervalMinutes.coerceAtLeast(1) * 60_000L
            val last = wf.lastExecutedAt ?: 0L
            if (now - last >= intervalMs) {
                executeWorkflowSteps(bot, rawToken, wf.id, wf.name, wf.actionsJson, wf.serverId.orEmpty(), "", "", "", bot.name)
            }
        }
    }

    private suspend fun executeCommandLogic(
        bot: BotProjectEntity,
        cmd: BotCommandEntity,
        allCommands: List<BotCommandEntity>,
        rawToken: String,
        guildId: String,
        channelId: String,
        invokerId: String,
        invokerName: String,
        invokerAvatar: String?,
        memberRoleIds: List<String>,
        options: Map<String, String>,
        resolvedUsers: JSONObject?,
        gatewayLatencyMs: Long,
        startedAtMs: Long,
        interactionAppId: String? = null,
        interactionToken: String? = null,
        replyHandler: suspend (String?, JSONObject?, JSONArray?, Boolean) -> DiscordApiResult<Unit>
    ): Boolean {
        val uptimeSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceAtLeast(0L)
        val uptimeLabel = "${uptimeSec / 3600}h ${(uptimeSec % 3600) / 60}m ${uptimeSec % 60}s"

        // Evaluate Visual Command Pipeline Conditions (TRIGGER -> CONDITIONS -> ACTIONS -> RESPONSE)
        val pipeline = StudioJson.decodePipeline(cmd.pipelineJson)
        for (cond in pipeline.conditions) {
            val passed = when (cond.conditionType) {
                "HAS_ROLE" -> cond.targetValue.isBlank() || cond.targetValue in memberRoleIds
                "IN_CHANNEL" -> cond.targetValue.isBlank() || cond.targetValue == channelId
                "MESSAGE_CONTAINS" -> cond.targetValue.isBlank() || options.values.any { it.contains(cond.targetValue, ignoreCase = true) }
                else -> true
            }
            if (!passed) {
                replyHandler("Condition `${cond.conditionType}` was not met for `/${cmd.name}`.", null, null, true)
                return false
            }
        }
        // Execute configured pipeline actions
        for (act in pipeline.actions) {
            when (act.actionType) {
                "ASSIGN_ROLE" -> if (guildId.isNotBlank() && act.targetValue.isNotBlank()) {
                    restClient.assignRole(rawToken, guildId, invokerId, act.targetValue)
                }
                "REMOVE_ROLE" -> if (guildId.isNotBlank() && act.targetValue.isNotBlank()) {
                    restClient.removeRole(rawToken, guildId, invokerId, act.targetValue)
                }
                "LOG_EVENT" -> repository.logActivity(bot.id, "INFO", "COMMAND", "Pipeline action [${cmd.name}]: ${act.targetValue.ifBlank { "Triggered by $invokerName" }}")
            }
        }

        // Delegate to Advanced Router (ReXTer 90+ commands, AI, Economy, Games, Music, Tickets, Leveling)
        val advOutcome = advancedRouter.tryHandleAdvancedCommand(
            bot = bot,
            cmd = cmd,
            rawToken = rawToken,
            guildId = guildId,
            channelId = channelId,
            invokerId = invokerId,
            invokerName = invokerName,
            memberRoleIds = memberRoleIds,
            options = options,
            gatewayLatencyMs = gatewayLatencyMs,
            startedAtMs = startedAtMs,
            interactionAppId = interactionAppId,
            interactionToken = interactionToken,
            replyHandler = replyHandler
        )
        if (advOutcome != null) return advOutcome

        val result: DiscordApiResult<Unit> = when (cmd.name.trim().lowercase()) {
            "ping" -> {
                val embed = JSONObject().apply {
                    put("title", "Pong! Bot Online")
                    put("description", "Gateway Heartbeat: **${if (gatewayLatencyMs > 0) "${gatewayLatencyMs}ms" else "Connected"}**\nSession Uptime: **$uptimeLabel**")
                    put("color", 0x23A55A)
                }
                replyHandler(null, embed, null, false)
            }
            "help" -> {
                val listText = allCommands.filter { it.enabled }.joinToString("\n") {
                    "• `/${it.name}` — ${it.description.take(80)}"
                }
                val embed = JSONObject().apply {
                    put("title", "${bot.name} — Available Commands")
                    put("description", listText.ifBlank { "No commands enabled." }.take(3900))
                    put("color", 0x5865F2)
                }
                replyHandler(null, embed, null, false)
            }
            "userinfo" -> {
                val targetId = options["target"]?.takeIf { it.isNotBlank() } ?: invokerId
                val resolved = resolvedUsers?.optJSONObject(targetId)
                val targetName = resolved?.optString("username") ?: invokerName
                val embed = JSONObject().apply {
                    put("title", "User Info — $targetName")
                    put("description", "**User ID:** `$targetId`\n**Mention:** <@$targetId>")
                    put("color", 0x5865F2)
                }
                replyHandler(null, embed, null, false)
            }
            "serverinfo" -> {
                var server = if (guildId.isNotEmpty()) repository.getServer(bot.id, guildId) else null
                val live = if (guildId.isNotEmpty() && (server == null || server.memberCount <= 0)) {
                    restClient.fetchGuildLiveDetails(rawToken, guildId)
                } else null
                if (live != null) {
                    val refreshed = (server ?: com.example.data.local.DiscordServerEntity(
                        botId = bot.id,
                        guildId = guildId,
                        name = live.name
                    )).copy(
                        name = live.name,
                        iconUrl = live.iconUrl ?: server?.iconUrl,
                        memberCount = if (live.memberCount > 0) live.memberCount else (server?.memberCount ?: 0),
                        channelsJson = if (live.channels.isNotEmpty()) StudioJson.encodeChannels(live.channels) else (server?.channelsJson ?: "[]"),
                        rolesJson = if (live.roles.isNotEmpty()) StudioJson.encodeRoles(live.roles) else (server?.rolesJson ?: "[]"),
                        lastSyncedAt = System.currentTimeMillis()
                    )
                    repository.updateServer(refreshed)
                    server = refreshed
                }
                val channelsCount = server?.let { StudioJson.decodeChannels(it.channelsJson).size } ?: 0
                val rolesCount = server?.let { StudioJson.decodeRoles(it.rolesJson).size } ?: 0
                val memberText = server?.memberCount?.takeIf { it > 0 }?.toString() ?: "Live"
                val embed = JSONObject().apply {
                    put("title", server?.name ?: "Discord Server Info")
                    put("description", "**Server ID:** `$guildId`\n**Members:** $memberText\n**Text Channels:** $channelsCount\n**Roles:** $rolesCount")
                    if (!server?.iconUrl.isNullOrBlank()) {
                        put("thumbnail", JSONObject().put("url", server?.iconUrl))
                    }
                    put("color", DiscordRestClient.parseHexColorInt(bot.embedColorHex.ifBlank { "#00FFFF" }))
                    put("footer", JSONObject().put("text", bot.embedFooterText.ifBlank { "Made by ReXTer" }))
                }
                replyHandler(null, embed, null, false)
            }
            "avatar" -> {
                val targetId = options["target"]?.takeIf { it.isNotBlank() } ?: invokerId
                val resolved = resolvedUsers?.optJSONObject(targetId)
                val avatarHash = resolved?.optString("avatar") ?: invokerAvatar.orEmpty()
                val targetName = resolved?.optString("username") ?: invokerName
                val url = if (avatarHash.isNotEmpty()) {
                    "https://cdn.discordapp.com/avatars/$targetId/$avatarHash.png?size=512"
                } else {
                    "https://cdn.discordapp.com/embed/avatars/0.png"
                }
                val embed = JSONObject().apply {
                    put("title", "$targetName's Avatar")
                    put("image", JSONObject().put("url", url))
                    put("color", 0x5865F2)
                }
                replyHandler(null, embed, null, false)
            }
            "clear" -> {
                val amount = options["amount"]?.toIntOrNull()?.coerceIn(1, 100) ?: 5
                when (val purgeRes = restClient.purgeMessages(rawToken, channelId, amount)) {
                    is DiscordApiResult.Success -> replyHandler("Purged **${purgeRes.data}** messages.", null, null, true)
                    is DiscordApiResult.Failure -> replyHandler("Unable to purge messages: ${purgeRes.message}", null, null, true)
                }
            }
            "kick" -> {
                val targetId = options["target"].orEmpty()
                val reason = options["reason"] ?: "Kicked via ${bot.name}"
                if (targetId.isBlank() || guildId.isBlank()) {
                    replyHandler("Please specify a valid member to kick.", null, null, true)
                } else {
                    when (val res = restClient.kickMember(rawToken, guildId, targetId, reason)) {
                        is DiscordApiResult.Success -> {
                            logModerationAction(bot, rawToken, "Member Kicked", "<@$targetId> kicked by $invokerName. Reason: $reason")
                            replyHandler("Kicked <@$targetId>. Reason: $reason", null, null, false)
                        }
                        is DiscordApiResult.Failure -> replyHandler("Kick failed: ${res.message}", null, null, true)
                    }
                }
            }
            "ban" -> {
                val targetId = options["target"].orEmpty()
                val reason = options["reason"] ?: "Banned via ${bot.name}"
                if (targetId.isBlank() || guildId.isBlank()) {
                    replyHandler("Please specify a valid member to ban.", null, null, true)
                } else {
                    when (val res = restClient.banMember(rawToken, guildId, targetId, reason)) {
                        is DiscordApiResult.Success -> {
                            logModerationAction(bot, rawToken, "Member Banned", "<@$targetId> banned by $invokerName. Reason: $reason")
                            replyHandler("Banned <@$targetId>. Reason: $reason", null, null, false)
                        }
                        is DiscordApiResult.Failure -> replyHandler("Ban failed: ${res.message}", null, null, true)
                    }
                }
            }
            "timeout" -> {
                val targetId = options["target"].orEmpty()
                val minutes = options["minutes"]?.toIntOrNull()?.coerceIn(1, 40320) ?: 10
                val reason = options["reason"] ?: "Timed out via ${bot.name}"
                if (targetId.isBlank() || guildId.isBlank()) {
                    replyHandler("Please specify a valid member to time out.", null, null, true)
                } else {
                    when (val res = restClient.timeoutMember(rawToken, guildId, targetId, minutes, reason)) {
                        is DiscordApiResult.Success -> {
                            logModerationAction(bot, rawToken, "Member Timed Out", "<@$targetId> muted for ${minutes}m by $invokerName. Reason: $reason")
                            replyHandler("Timed out <@$targetId> for **$minutes minutes**.", null, null, false)
                        }
                        is DiscordApiResult.Failure -> replyHandler("Timeout failed: ${res.message}", null, null, true)
                    }
                }
            }
            "poll" -> {
                val question = options["question"] ?: "Community Poll"
                val optA = options["option_a"] ?: "Yes"
                val optB = options["option_b"] ?: "No"
                val embed = JSONObject().apply {
                    put("title", "Poll: $question")
                    put("description", "1️⃣  $optA\n\n2️⃣  $optB")
                    put("footer", JSONObject().put("text", "Poll started by $invokerName"))
                    put("color", 0x5865F2)
                }
                val sent = restClient.sendChannelMessage(rawToken, channelId, embed = embed)
                if (sent is DiscordApiResult.Success && sent.data.isNotEmpty()) {
                    restClient.addReaction(rawToken, channelId, sent.data, "1️⃣")
                    restClient.addReaction(rawToken, channelId, sent.data, "2️⃣")
                    replyHandler("Poll published!", null, null, true)
                } else {
                    replyHandler(null, embed, null, false)
                }
            }
            "say" -> {
                val msg = options["message"]?.takeIf { it.isNotBlank() } ?: "Hello from ${bot.name}!"
                replyHandler(msg, null, null, false)
            }
            "embed" -> {
                val title = options["title"] ?: bot.name
                val desc = options["description"] ?: "Custom embed message"
                val color = DiscordRestClient.parseHexColorInt(options["color"] ?: "#5865F2")
                val embed = JSONObject().apply {
                    put("title", title)
                    put("description", desc)
                    put("color", color)
                }
                replyHandler(null, embed, null, false)
            }
            else -> {
                // Custom visual command built in Command Builder
                val interpolated = interpolateTemplate(cmd.responseBody, invokerId, invokerName, gatewayLatencyMs, uptimeLabel, options)
                val componentsSpec = StudioJson.decodeComponents(cmd.componentsJson)
                val componentsArr = DiscordRestClient.buildComponentsJson(componentsSpec)
                when (cmd.responseType) {
                    CommandResponseType.EMBED.name -> {
                        val embed = JSONObject().apply {
                            put("title", cmd.embedTitle.ifBlank { "/${cmd.name}" })
                            put("description", interpolated.ifBlank { cmd.description })
                            put("color", DiscordRestClient.parseHexColorInt(cmd.embedColorHex))
                        }
                        replyHandler(null, embed, componentsArr.takeIf { it.length() > 0 }, false)
                    }
                    CommandResponseType.INTERACTIVE.name -> {
                        val embed = if (cmd.embedTitle.isNotBlank()) {
                            JSONObject().apply {
                                put("title", cmd.embedTitle)
                                put("description", interpolated)
                                put("color", DiscordRestClient.parseHexColorInt(cmd.embedColorHex))
                            }
                        } else null
                        replyHandler(if (embed == null) interpolated else null, embed, componentsArr, false)
                    }
                    else -> replyHandler(interpolated.ifBlank { "Command executed." }, null, componentsArr.takeIf { it.length() > 0 }, false)
                }
            }
        }
        return result is DiscordApiResult.Success
    }

    private suspend fun runModerationShield(
        bot: BotProjectEntity,
        rawToken: String,
        guildId: String,
        channelId: String,
        messageId: String,
        userId: String,
        username: String,
        content: String
    ): Boolean {
        val mod = repository.getModerationConfig(bot.id) ?: return false
        val msgKey = "${bot.id}:$guildId:$userId"
        val prevMsg = lastMessageNormalized[msgKey]
        val normalized = content.trim().lowercase().replace(Regex("\\s+"), " ")

        val violation = AutoModInspector.inspectMessage(mod, content, prevMsg)
        lastMessageNormalized[msgKey] = normalized

        if (violation != null) {
            restClient.deleteMessage(rawToken, channelId, messageId)
            applyConfiguredPunishment(bot, mod, rawToken, guildId, userId, username, violation.reason)
            return true
        }

        // Anti-spam burst check (#9)
        if (mod.antiSpamEnabled) {
            val now = System.currentTimeMillis()
            val bucket = spamBuckets.getOrPut(msgKey) { mutableListOf() }
            val recentCount = synchronized(bucket) {
                bucket.removeAll { now - it > 5_000L }
                bucket.add(now)
                bucket.size
            }
            if (recentCount > mod.maxMessagesPerFiveSeconds.coerceAtLeast(2)) {
                restClient.deleteMessage(rawToken, channelId, messageId)
                applyConfiguredPunishment(bot, mod, rawToken, guildId, userId, username, "Anti-spam flood protection")
                return true
            }
        }
        return false
    }

    private suspend fun applyConfiguredPunishment(
        bot: BotProjectEntity,
        mod: com.example.data.local.ModerationConfigEntity,
        rawToken: String,
        guildId: String,
        userId: String,
        username: String,
        reason: String
    ) {
        val totalWarnings = repository.addWarning(
            ModerationWarningEntity(
                botId = bot.id,
                guildId = guildId,
                targetUserId = userId,
                targetUsername = username,
                moderatorName = "${bot.name} AutoMod",
                reason = reason
            )
        )
        repository.recordAnalytics(
            AnalyticsEventEntity(
                botId = bot.id,
                serverId = guildId.ifBlank { null },
                eventType = "MODERATION_ACTION",
                commandName = reason,
                userIdHash = PasswordHasher.hashUserIdForAnalytics(userId),
                success = true
            )
        )
        if (guildId.isNotEmpty()) {
            when (mod.punishmentAction) {
                "TIMEOUT" -> restClient.timeoutMember(rawToken, guildId, userId, 10, "AutoMod: $reason")
                "KICK" -> restClient.kickMember(rawToken, guildId, userId, "AutoMod: $reason")
                "BAN" -> restClient.banMember(rawToken, guildId, userId, "AutoMod: $reason")
                else -> {
                    if (totalWarnings >= mod.warnThresholdForTimeout.coerceAtLeast(1)) {
                        restClient.timeoutMember(rawToken, guildId, userId, 10, "Reached $totalWarnings moderation warnings")
                    }
                }
            }
        }
        logModerationAction(bot, rawToken, "Auto-Moderation (${mod.punishmentAction})", "<@$userId> flagged ($reason). Total warnings: $totalWarnings")
    }

    private suspend fun logModerationAction(
        bot: BotProjectEntity,
        rawToken: String,
        title: String,
        description: String
    ) {
        val mod = repository.getModerationConfig(bot.id) ?: return
        if (mod.logChannelId.isNotBlank()) {
            val embed = JSONObject().apply {
                put("title", title)
                put("description", description)
                put("color", 0xF0B232)
            }
            restClient.sendChannelMessage(rawToken, mod.logChannelId, embed = embed)
        }
    }

    private suspend fun triggerAutomations(
        bot: BotProjectEntity,
        rawToken: String,
        trigger: AutomationTriggerType,
        guildId: String,
        channelId: String,
        messageId: String,
        userId: String,
        username: String,
        matchContent: String
    ) {
        val workflows = repository.getEnabledAutomations(bot.id)
            .filter { it.triggerType == trigger.name }
            .filter { it.serverId.isNullOrBlank() || it.serverId == guildId }
            .filter { it.triggerFilterText.isBlank() || matchContent.contains(it.triggerFilterText, ignoreCase = true) }

        for (wf in workflows) {
            executeWorkflowSteps(bot, rawToken, wf.id, wf.name, wf.actionsJson, guildId, channelId, messageId, userId, username)
        }
    }

    private suspend fun executeWorkflowSteps(
        bot: BotProjectEntity,
        rawToken: String,
        workflowId: Long,
        workflowName: String,
        actionsJson: String,
        guildId: String,
        eventChannelId: String,
        messageId: String,
        userId: String,
        username: String
    ) {
        val steps = StudioJson.decodeActions(actionsJson)
        for (step in steps) {
            val targetChannel = step.channelId.ifBlank { eventChannelId }
            val text = step.messageTemplate
                .replace("{user}", if (userId.isNotBlank()) "<@$userId>" else username)
                .replace("{username}", username)
                .replace("{bot}", bot.name)

            when (step.actionType) {
                AutomationActionType.SEND_MESSAGE.name,
                AutomationActionType.SEND_WELCOME.name,
                AutomationActionType.SEND_GOODBYE.name -> {
                    if (targetChannel.isNotBlank() && text.isNotBlank()) {
                        restClient.sendChannelMessage(rawToken, targetChannel, content = text)
                    }
                }
                AutomationActionType.SEND_EMBED.name -> {
                    if (targetChannel.isNotBlank()) {
                        val embed = JSONObject().apply {
                            put("title", step.embedTitle.ifBlank { workflowName })
                            put("description", text.ifBlank { "Automation executed." })
                            put("color", DiscordRestClient.parseHexColorInt(step.embedColorHex))
                        }
                        restClient.sendChannelMessage(rawToken, targetChannel, embed = embed)
                    }
                }
                AutomationActionType.ASSIGN_ROLE.name -> {
                    if (guildId.isNotBlank() && userId.isNotBlank() && step.roleId.isNotBlank()) {
                        restClient.assignRole(rawToken, guildId, userId, step.roleId)
                    }
                }
                AutomationActionType.REMOVE_ROLE.name -> {
                    if (guildId.isNotBlank() && userId.isNotBlank() && step.roleId.isNotBlank()) {
                        restClient.removeRole(rawToken, guildId, userId, step.roleId)
                    }
                }
                AutomationActionType.DELETE_MESSAGE.name -> {
                    if (eventChannelId.isNotBlank() && messageId.isNotBlank()) {
                        restClient.deleteMessage(rawToken, eventChannelId, messageId)
                    }
                }
                AutomationActionType.LOG_EVENT.name -> {
                    repository.logActivity(bot.id, "INFO", "AUTOMATION", "[$workflowName] ${text.ifBlank { "Triggered for $username" }}")
                }
            }
        }
        repository.recordAutomationRun(workflowId)
        repository.recordAnalytics(
            AnalyticsEventEntity(
                botId = bot.id,
                serverId = guildId.ifBlank { null },
                eventType = "AUTOMATION_FIRED",
                commandName = workflowName,
                userIdHash = if (userId.isNotBlank()) PasswordHasher.hashUserIdForAnalytics(userId) else null,
                success = true
            )
        )
    }

    private fun interpolateTemplate(
        template: String,
        userId: String,
        username: String,
        latencyMs: Long,
        uptimeLabel: String,
        options: Map<String, String>
    ): String {
        var out = template
            .replace("{user}", "<@$userId>")
            .replace("{username}", username)
            .replace("{latency}", latencyMs.toString())
            .replace("{uptime}", uptimeLabel)
        options.forEach { (k, v) -> out = out.replace("{$k}", v) }
        return out
    }

    private fun hasRequiredDiscordPermission(required: String, memberPerms: Long): Boolean {
        if (required == "EVERYONE" || required.isBlank()) return true
        val adminBit = 1L shl 3
        if ((memberPerms and adminBit) != 0L) return true
        val flag = runCatching { DiscordPermissionFlag.valueOf(required) }.getOrNull() ?: return true
        return (memberPerms and flag.bit) != 0L
    }

    private fun extractRoleIds(memberObj: JSONObject?): List<String> {
        val arr = memberObj?.optJSONArray("roles") ?: return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            arr.optString(i).takeIf { it.isNotBlank() }?.let { list.add(it) }
        }
        return list
    }

    private fun findCommandByNameOrAlias(commands: List<BotCommandEntity>, query: String): BotCommandEntity? {
        if (query.isBlank()) return null
        commands.firstOrNull { it.name.equals(query, ignoreCase = true) }?.let { return it }
        return commands.firstOrNull { cmd ->
            StudioJson.decodePipeline(cmd.pipelineJson).aliases.any { it.equals(query, ignoreCase = true) }
        }
    }

    private fun checkAndSetCooldown(botId: Long, cmdName: String, userId: String, cooldownSec: Int): Long {
        if (cooldownSec <= 0 || userId.isBlank()) return 0L
        val key = "$botId:$cmdName:$userId"
        val now = System.currentTimeMillis()
        val last = cooldowns[key] ?: 0L
        val remainingMs = (cooldownSec * 1000L) - (now - last)
        if (remainingMs > 0L) return (remainingMs / 1000L) + 1L
        cooldowns[key] = now
        return 0L
    }
}
