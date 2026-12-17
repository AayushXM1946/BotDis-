package com.example.runtime

import com.example.ai.ReXTerAiService
import com.example.data.local.BotCommandEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.MemberXpEntity
import com.example.data.local.ModerationWarningEntity
import com.example.data.local.SuggestionEntity
import com.example.data.local.TicketEntity
import com.example.data.model.MusicFilterPreset
import com.example.data.model.StudioDashboardSection
import com.example.data.model.StudioJson
import com.example.data.repository.AdvancedModulesRepository
import com.example.data.repository.BotStudioRepository
import com.example.data.repository.ReXTerRepository
import com.example.data.repository.UltimateFeaturesRepository
import com.example.discord.DiscordApiResult
import com.example.discord.DiscordRestClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * Handles all advanced Sapphire, ProBot, nQN, Music, Ticket, Giveaway, Leveling, Logging,
 * Autoresponder, Role Panel, TempBan, Economy, AFK, Sticky, Ghost Ping & AI interactions.
 */
class AdvancedEventRouter(
    private val baseRepo: BotStudioRepository,
    private val advRepo: AdvancedModulesRepository,
    private val ultimateRepo: UltimateFeaturesRepository,
    private val rexterRepo: ReXTerRepository,
    private val aiService: ReXTerAiService,
    private val restClient: DiscordRestClient,
    val musicEngine: LegalMusicPlayerEngine
) {
    private val autoresponderCooldowns = ConcurrentHashMap<String, Long>()
    private val stickyCooldowns = ConcurrentHashMap<String, Long>()
    private val rexterCommandHandlers = ReXTerCommandHandlers(baseRepo, advRepo, rexterRepo, aiService, restClient)

    suspend fun isBlocked(guildId: String, userId: String): Boolean =
        rexterRepo.isTargetBlocked(guildId, userId)

    // --- 1. Message-driven XP Leveling + Autoresponders + AFK + Sticky ---
    suspend fun onMessageReceived(
        bot: BotProjectEntity,
        rawToken: String,
        guildId: String,
        channelId: String,
        messageId: String,
        userId: String,
        username: String,
        memberRoleIds: List<String>,
        content: String,
        mentionedUserIds: List<String> = emptyList()
    ) {
        if (guildId.isBlank() || userId.isBlank()) return

        // Clear AFK if author speaks (unless they just ran afk)
        if (!content.lowercase().contains("afk")) {
            val authorAfk = rexterRepo.getAfk(bot.id, guildId, userId)
            if (authorAfk != null) {
                rexterRepo.clearAfk(bot.id, guildId, userId)
                restClient.sendChannelMessage(rawToken, channelId, content = "👋 Welcome back <@$userId>, I removed your AFK status.")
            }
        }
        // Notify when an AFK member is pinged
        for (mentionedId in mentionedUserIds.distinct().take(3)) {
            val afk = rexterRepo.getAfk(bot.id, guildId, mentionedId)
            if (afk != null) {
                restClient.sendChannelMessage(rawToken, channelId, content = "💤 **${afk.username}** is currently AFK: *${afk.reason}*")
            }
        }

        // Leveling & XP system
        if (advRepo.isModuleEnabledForServer(bot.id, guildId, StudioDashboardSection.LEVELING)) {
            processMessageXp(bot, rawToken, guildId, channelId, userId, username, memberRoleIds)
        }

        // Custom Autoresponders
        if (advRepo.isModuleEnabledForServer(bot.id, guildId, StudioDashboardSection.AUTORESPONDER)) {
            processAutoresponders(bot, rawToken, guildId, channelId, messageId, userId, username, memberRoleIds, content)
        }

        // Sticky Message re-post (debounced per channel to avoid HTTP 429 during rapid chat bursts)
        val sticky = rexterRepo.getStickyMessage(bot.id, channelId)
        if (sticky != null) {
            val now = System.currentTimeMillis()
            val lastPosted = stickyCooldowns[channelId] ?: 0L
            if (now - lastPosted >= 4_000L) {
                stickyCooldowns[channelId] = now
                sticky.lastMessageId?.takeIf { it.isNotBlank() }?.let { prevId ->
                    restClient.deleteMessage(rawToken, channelId, prevId)
                }
                val stickyEmbed = JSONObject().apply {
                    put("title", "📌 ${sticky.title.ifBlank { "Sticky Note" }}")
                    put("description", sticky.content)
                    put("color", DiscordRestClient.parseHexColorInt(bot.embedColorHex))
                    put("footer", JSONObject().put("text", bot.embedFooterText.ifBlank { "Made by ReXTer" }))
                }
                val posted = restClient.sendChannelMessage(rawToken, channelId, embed = stickyEmbed)
                if (posted is DiscordApiResult.Success && posted.data.isNotBlank()) {
                    rexterRepo.saveStickyMessage(sticky.copy(lastMessageId = posted.data))
                }
            }
        }
    }

    private suspend fun processMessageXp(
        bot: BotProjectEntity,
        rawToken: String,
        guildId: String,
        channelId: String,
        userId: String,
        username: String,
        memberRoleIds: List<String>
    ) {
        val cfg = advRepo.getLevelingConfig(bot.id)
        if (!cfg.enabled) return

        val excludedChannels = cfg.excludedChannelIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (channelId in excludedChannels) return
        val excludedRoles = cfg.excludedRoleIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (memberRoleIds.any { it in excludedRoles }) return

        val now = System.currentTimeMillis()
        val prev = advRepo.getMemberXp(bot.id, guildId, userId)
        if (prev != null && now - prev.lastXpGrantMs < cfg.xpCooldownSeconds.coerceAtLeast(5) * 1000L) {
            return
        }

        val minXp = cfg.xpPerMessageMin.coerceAtLeast(1)
        val maxXp = cfg.xpPerMessageMax.coerceAtLeast(minXp)
        val gained = (Random.nextInt(minXp, maxXp + 1) * cfg.xpMultiplier.coerceIn(0.1f, 10f)).toLong().coerceAtLeast(1L)
        val newXp = (prev?.xp ?: 0L) + gained
        val oldLevel = prev?.level ?: 0
        val newLevel = AdvancedModulesRepository.levelForTotalXp(newXp)

        advRepo.saveMemberXp(
            MemberXpEntity(
                botId = bot.id,
                guildId = guildId,
                userId = userId,
                username = username,
                xp = newXp,
                level = newLevel,
                messageCount = (prev?.messageCount ?: 0) + 1,
                bio = prev?.bio.orEmpty(),
                lastXpGrantMs = now
            )
        )

        if (newLevel > oldLevel) {
            // Assign configured level role rewards
            val rewards = StudioJson.decodeLevelRewards(cfg.levelRewardsJson)
            rewards.filter { it.level == newLevel && it.roleId.isNotBlank() }.forEach { reward ->
                restClient.assignRole(rawToken, guildId, userId, reward.roleId)
            }
            if (cfg.announceLevelUp) {
                val targetCh = cfg.levelUpChannelId.ifBlank { channelId }
                val text = cfg.levelUpMessage
                    .replace("{user}", "<@$userId>")
                    .replace("{username}", username)
                    .replace("{level}", newLevel.toString())
                    .replace("{xp}", newXp.toString())
                restClient.sendChannelMessage(rawToken, targetCh, content = text)
            }
            baseRepo.logActivity(bot.id, "INFO", "LEVELING", "$username leveled up to Level $newLevel ($newXp XP)")
        }
    }

    private suspend fun processAutoresponders(
        bot: BotProjectEntity,
        rawToken: String,
        guildId: String,
        channelId: String,
        messageId: String,
        userId: String,
        username: String,
        memberRoleIds: List<String>,
        content: String
    ) {
        val list = advRepo.getEnabledAutoresponders(bot.id)
        val now = System.currentTimeMillis()
        for (ar in list) {
            if (ar.guildId.isNotBlank() && ar.guildId != guildId) continue
            if (ar.requiredRoleId.isNotBlank() && ar.requiredRoleId !in memberRoleIds) continue

            val matched = when (ar.matchMode) {
                "EXACT" -> content.equals(ar.triggerText, ignoreCase = true)
                "STARTS_WITH" -> content.startsWith(ar.triggerText, ignoreCase = true)
                "REGEX" -> runCatching { Regex(ar.triggerText, RegexOption.IGNORE_CASE).containsMatchIn(content) }.getOrDefault(false)
                else -> content.contains(ar.triggerText, ignoreCase = true)
            }
            if (!matched) continue

            val key = "${ar.id}:$channelId"
            val last = autoresponderCooldowns[key] ?: 0L
            if (now - last < ar.cooldownSeconds * 1000L) continue
            autoresponderCooldowns[key] = now

            val reply = ar.responseText
                .replace("{user}", "<@$userId>")
                .replace("{username}", username)
            if (ar.useEmbed) {
                val embed = JSONObject().apply {
                    put("description", reply)
                    put("color", DiscordRestClient.parseHexColorInt(ar.embedColorHex))
                }
                restClient.sendChannelMessage(rawToken, channelId, embed = embed)
            } else {
                restClient.sendChannelMessage(rawToken, channelId, content = reply)
            }
            if (ar.reactionEmoji.isNotBlank() && messageId.isNotBlank()) {
                restClient.addReaction(rawToken, channelId, messageId, ar.reactionEmoji.trim())
            }
            advRepo.incrementAutoresponderHit(ar.id)
            break
        }
    }

    // --- 2. Reaction Roles (REACTION_ADD / REACTION_REMOVE) ---
    suspend fun onReactionEvent(
        bot: BotProjectEntity,
        rawToken: String,
        payload: JSONObject,
        isAdd: Boolean
    ) {
        val guildId = payload.optString("guild_id", "")
        val messageId = payload.optString("message_id", "")
        val userId = payload.optString("user_id", "")
        val emojiName = payload.optJSONObject("emoji")?.optString("name", "").orEmpty()
        if (guildId.isBlank() || messageId.isBlank() || userId.isBlank() || emojiName.isBlank()) return
        if (!advRepo.isModuleEnabledForServer(bot.id, guildId, StudioDashboardSection.REACTION_ROLES)) return

        val panels = advRepo.getRolePanels(bot.id).filter { it.publishedMessageId == messageId && it.panelType == "REACTION" }
        for (panel in panels) {
            val item = StudioJson.decodeRolePanelItems(panel.itemsJson)
                .firstOrNull { it.emoji == emojiName } ?: continue
            if (isAdd) {
                restClient.assignRole(rawToken, guildId, userId, item.roleId)
            } else {
                restClient.removeRole(rawToken, guildId, userId, item.roleId)
            }
            baseRepo.logActivity(bot.id, "INFO", "ROLES", "${if (isAdd) "Assigned" else "Removed"} reaction role ${item.roleName.ifBlank { item.roleId }} for user $userId")
        }
    }

    // --- 3. Interactive Component Handler (Button Roles, Select Roles, Tickets, Giveaways, Music Controls) ---
    suspend fun handleAdvancedComponentInteraction(
        bot: BotProjectEntity,
        rawToken: String,
        interactionId: String,
        interactionToken: String,
        guildId: String,
        channelId: String,
        userId: String,
        username: String,
        memberRoleIds: List<String>,
        customId: String,
        selectedValues: List<String>
    ): Boolean {
        // Button Roles
        if (customId.startsWith("studio_role_btn:")) {
            val roleId = customId.removePrefix("studio_role_btn:")
            val hasRole = roleId in memberRoleIds
            val res = if (hasRole) restClient.removeRole(rawToken, guildId, userId, roleId)
            else restClient.assignRole(rawToken, guildId, userId, roleId)
            val msg = when (res) {
                is DiscordApiResult.Success -> if (hasRole) "Removed role <@&$roleId>." else "Assigned role <@&$roleId>!"
                is DiscordApiResult.Failure -> "Unable to update role: ${res.message}"
            }
            restClient.respondToInteraction(interactionId, interactionToken, content = msg, ephemeral = true)
            return true
        }

        // Select-Menu Roles
        if (customId.startsWith("studio_role_select:")) {
            val chosen = selectedValues.firstOrNull().orEmpty()
            if (chosen.isNotBlank()) {
                val hasRole = chosen in memberRoleIds
                val res = if (hasRole) restClient.removeRole(rawToken, guildId, userId, chosen)
                else restClient.assignRole(rawToken, guildId, userId, chosen)
                val msg = when (res) {
                    is DiscordApiResult.Success -> if (hasRole) "Removed role <@&$chosen>." else "Assigned role <@&$chosen>!"
                    is DiscordApiResult.Failure -> "Role update failed: ${res.message}"
                }
                restClient.respondToInteraction(interactionId, interactionToken, content = msg, ephemeral = true)
            }
            return true
        }

        // Ticket Panel Open Button
        if (customId.startsWith("studio_ticket_open:")) {
            val category = customId.removePrefix("studio_ticket_open:")
            openLiveTicket(bot, rawToken, guildId, userId, username, category, "Opened via Ticket Panel", interactionId, interactionToken)
            return true
        }

        // Ticket Claim / Close / Reopen Buttons
        if (customId.startsWith("studio_ticket_claim:")) {
            val ticketId = customId.removePrefix("studio_ticket_claim:").toLongOrNull() ?: return false
            val ticket = advRepo.getTicket(ticketId) ?: return false
            advRepo.saveTicket(ticket.copy(assignedStaffName = username))
            restClient.respondToInteraction(interactionId, interactionToken, content = "Ticket #$ticketId claimed by **$username**.", ephemeral = false)
            return true
        }
        if (customId.startsWith("studio_ticket_close:")) {
            val ticketId = customId.removePrefix("studio_ticket_close:").toLongOrNull() ?: return false
            val ticket = advRepo.getTicket(ticketId) ?: return false
            val transcript = buildLiveTranscript(rawToken, ticket.channelId)
            advRepo.saveTicket(ticket.copy(status = "CLOSED", transcriptText = transcript, closedAt = System.currentTimeMillis()))
            val cfg = advRepo.getTicketConfig(bot.id)
            if (cfg.logChannelId.isNotBlank()) {
                val logEmbed = JSONObject().apply {
                    put("title", "Ticket #$ticketId Closed")
                    put("description", "**Category:** ${ticket.category}\n**Opened by:** ${ticket.openerUsername}\n**Closed by:** $username\n\n**Transcript Preview:**\n```${transcript.take(900)}```")
                    put("color", 0xF0B232)
                }
                restClient.sendChannelMessage(rawToken, cfg.logChannelId, embed = logEmbed)
            }
            restClient.respondToInteraction(interactionId, interactionToken, content = "Ticket #$ticketId closed and transcript saved.", ephemeral = false)
            return true
        }

        // Giveaway Enter / Leave Buttons
        if (customId.startsWith("studio_gw_enter:") || customId.startsWith("studio_gw_leave:")) {
            val isEnter = customId.startsWith("studio_gw_enter:")
            val gwId = customId.substringAfter(":").toLongOrNull() ?: return false
            val gw = advRepo.getGiveaway(gwId)
            if (gw == null || gw.status != "ACTIVE") {
                restClient.respondToInteraction(interactionId, interactionToken, content = "This giveaway has already ended.", ephemeral = true)
                return true
            }
            if (isEnter) {
                if (gw.requiredRoleId.isNotBlank() && gw.requiredRoleId !in memberRoleIds) {
                    restClient.respondToInteraction(interactionId, interactionToken, content = "You need the required role <@&${gw.requiredRoleId}> to enter.", ephemeral = true)
                    return true
                }
                if (gw.minAccountAgeDays > 0) {
                    val ageDays = AdvancedModulesRepository.discordAccountAgeDaysFromSnowflake(userId)
                    if (ageDays < gw.minAccountAgeDays) {
                        restClient.respondToInteraction(interactionId, interactionToken, content = "Your Discord account must be at least ${gw.minAccountAgeDays} days old to enter.", ephemeral = true)
                        return true
                    }
                }
            }
            val entrants = StudioJson.decodeStringList(gw.entrantsJson).toMutableList()
            val reply = if (isEnter) {
                if (userId in entrants) "You are already entered in **${gw.prize}**! (${entrants.size} entrants)"
                else {
                    entrants.add(userId)
                    advRepo.saveGiveaway(gw.copy(entrantsJson = StudioJson.encodeStringList(entrants)))
                    "Entered giveaway **${gw.prize}**! Total entrants: **${entrants.size}**."
                }
            } else {
                entrants.remove(userId)
                advRepo.saveGiveaway(gw.copy(entrantsJson = StudioJson.encodeStringList(entrants)))
                "You left the giveaway **${gw.prize}**. Total entrants: **${entrants.size}**."
            }
            restClient.respondToInteraction(interactionId, interactionToken, content = reply, ephemeral = true)
            return true
        }

        // Interactive Music Controls
        if (customId.startsWith("studio_music_")) {
            val action = customId.substringAfter("studio_music_").substringBefore(":")
            val targetGuild = customId.substringAfter(":").ifBlank { guildId }
            val msg = when (action) {
                "pause" -> if (musicEngine.pause(targetGuild)) "⏸ Playback paused by $username." else "Nothing is actively playing."
                "resume" -> if (musicEngine.resume(targetGuild)) "▶️ Playback resumed by $username." else "Nothing to resume."
                "skip" -> musicEngine.skip(targetGuild)?.let { "⏭ Skipped to **${it.title}**." } ?: "⏹ Reached end of queue."
                "stop" -> { musicEngine.stop(targetGuild); "⏹ Music stopped and queue cleared by $username." }
                "loop" -> "🔁 Loop mode set to **${musicEngine.cycleOrSetLoop(targetGuild).label}**."
                else -> "Control processed."
            }
            restClient.respondToInteraction(interactionId, interactionToken, content = msg, ephemeral = false)
            return true
        }

        return false
    }

    // --- 4. Granular Server Event Logging ---
    suspend fun logGatewayServerEvent(bot: BotProjectEntity, rawToken: String, eventName: String, payload: JSONObject) {
        val guildId = payload.optString("guild_id", "")
        if (guildId.isNotBlank() && !advRepo.isModuleEnabledForServer(bot.id, guildId, StudioDashboardSection.LOGGING)) return
        val cfg = advRepo.getLoggingConfig(bot.id)
        if (cfg.defaultLogChannelId.isBlank()) return

        val (enabled, title, desc, color) = when (eventName) {
            "MESSAGE_UPDATE" -> Quad(cfg.logMessageEdits, "Message Edited", "Channel <#${payload.optString("channel_id")}>\nNew content: ${payload.optString("content", "(embed/attachment)").take(500)}", 0xF0B232)
            "MESSAGE_DELETE" -> {
                val mentions = payload.optJSONArray("mentions")
                val ghostNotice = if (mentions != null && mentions.length() > 0) {
                    val target = mentions.optJSONObject(0)?.optString("id", "").orEmpty()
                    "\n👻 **Ghost Ping Detected!** Mentioned ${if (target.isNotBlank()) "<@$target>" else "a member"} before deletion."
                } else ""
                Quad(cfg.logMessageDeletes, if (ghostNotice.isNotBlank()) "👻 Ghost Ping / Message Deleted" else "Message Deleted", "Message `${payload.optString("id")}` deleted in <#${payload.optString("channel_id")}>$ghostNotice", 0xF23F43)
            }
            "GUILD_MEMBER_ADD" -> Quad(cfg.logMemberJoins, "Member Joined", "<@${payload.optJSONObject("user")?.optString("id")}> joined the server.", 0x23A55A)
            "GUILD_MEMBER_REMOVE" -> Quad(cfg.logMemberLeaves, "Member Left", "**${payload.optJSONObject("user")?.optString("username", "Member")}** left the server.", 0xF23F43)
            "GUILD_MEMBER_UPDATE" -> Quad(cfg.logRoleChanges || cfg.logNicknameChanges, "Member Updated", "<@${payload.optJSONObject("user")?.optString("id")}> roles or nickname updated (`nick=${payload.optString("nick", "unchanged")}`).", 0x00FFFF)
            "CHANNEL_CREATE", "CHANNEL_DELETE", "CHANNEL_UPDATE" -> Quad(cfg.logChannelChanges, "Channel Event ($eventName)", "Channel **#${payload.optString("name", payload.optString("id"))}** updated.", 0x00FFFF)
            "VOICE_STATE_UPDATE" -> Quad(cfg.logVoiceActivity, "Voice Activity", "<@${payload.optString("user_id")}> updated voice channel (<#${payload.optString("channel_id", "disconnected")}>).", 0x00A8FC)
            else -> Quad(false, "", "", 0)
        }
        if (!enabled) return

        val embed = JSONObject().apply {
            put("title", title)
            put("description", desc)
            put("color", color)
            put("footer", JSONObject().put("text", bot.embedFooterText.ifBlank { "Made by ReXTer" }))
        }
        restClient.sendChannelMessage(rawToken, cfg.defaultLogChannelId, embed = embed)
    }

    // --- 5. Periodic Giveaway Auto-Ender ---
    suspend fun checkAndFinishExpiredGiveaways(bot: BotProjectEntity, rawToken: String) {
        val now = System.currentTimeMillis()
        val active = advRepo.getActiveGiveaways(bot.id)
        for (gw in active) {
            if (now >= gw.endsAt) {
                val entrants = StudioJson.decodeStringList(gw.entrantsJson)
                val draw = advRepo.drawAuditableWinners(entrants, gw.winnerCount)
                val updated = gw.copy(
                    winnersJson = StudioJson.encodeStringList(draw.winners),
                    auditSeedHex = draw.auditSeedHex,
                    status = "ENDED"
                )
                advRepo.saveGiveaway(updated)
                if (gw.channelId.isNotBlank()) {
                    val winnerText = if (draw.winners.isEmpty()) "No valid entrants." else draw.winners.joinToString(", ") { "<@$it>" }
                    val embed = JSONObject().apply {
                        put("title", "🎉 Giveaway Ended: ${gw.prize}")
                        put("description", "**Winner(s):** $winnerText\n**Total Entrants:** ${entrants.size}\n**Audit Proof ID:** `${draw.auditSeedHex}`")
                        put("color", 0x23A55A)
                    }
                    restClient.sendChannelMessage(rawToken, gw.channelId, embed = embed)
                }
                baseRepo.logActivity(bot.id, "AUDIT", "GIVEAWAY", "Auto-ended giveaway '${gw.prize}' (${draw.winners.size} winner(s), proof=${draw.auditSeedHex})")
            }
        }
    }

    // --- 6. Execute Advanced Built-In Commands (Music 17 + ProBot/nQN Utilities + Tickets) ---
    suspend fun tryHandleAdvancedCommand(
        bot: BotProjectEntity,
        cmd: BotCommandEntity,
        rawToken: String,
        guildId: String,
        channelId: String,
        invokerId: String,
        invokerName: String,
        memberRoleIds: List<String>,
        options: Map<String, String>,
        gatewayLatencyMs: Long,
        startedAtMs: Long,
        interactionAppId: String? = null,
        interactionToken: String? = null,
        replyHandler: suspend (String?, JSONObject?, JSONArray?, Boolean) -> DiscordApiResult<Unit>
    ): Boolean? {
        val rexHandled = rexterCommandHandlers.handle(
            bot = bot,
            cmd = cmd,
            rawToken = rawToken,
            guildId = guildId,
            channelId = channelId,
            invokerId = invokerId,
            invokerName = invokerName,
            options = options,
            gatewayLatencyMs = gatewayLatencyMs,
            startedAtMs = startedAtMs,
            interactionAppId = interactionAppId,
            interactionToken = interactionToken,
            replyHandler = replyHandler
        )
        if (rexHandled != null) return rexHandled

        val name = cmd.name.trim().lowercase()
        val botAccentColor = DiscordRestClient.parseHexColorInt(bot.embedColorHex.ifBlank { "#00FFFF" })
        val footerText = bot.embedFooterText.ifBlank { "Made by ReXTer" }
        val res: DiscordApiResult<Unit> = when (name) {
            "banner" -> {
                val targetId = options["target"]?.ifBlank { invokerId } ?: invokerId
                val profile = restClient.fetchUserProfile(rawToken, targetId)
                val embed = JSONObject().apply {
                    put("title", "${profile?.username ?: invokerName}'s Banner")
                    if (!profile?.bannerUrl.isNullOrBlank()) {
                        put("image", JSONObject().put("url", profile!!.bannerUrl))
                    } else {
                        put("description", "This user does not have a custom Discord banner set.")
                    }
                    put("color", 0x5865F2)
                }
                replyHandler(null, embed, null, false)
            }
            "roleinfo" -> {
                val roleId = options["role"].orEmpty()
                val (srv, _) = resolveLiveServer(bot.id, rawToken, guildId)
                val role = srv?.let { StudioJson.decodeRoles(it.rolesJson).firstOrNull { r -> r.id == roleId } }
                val embed = JSONObject().apply {
                    put("title", "Role Info — ${role?.name ?: roleId}")
                    put("description", "**Role ID:** `$roleId`\n**Mention:** <@&$roleId>\n**Color Int:** `#${Integer.toHexString(role?.colorInt ?: 0)}`")
                    put("color", role?.colorInt?.takeIf { it > 0 } ?: botAccentColor)
                    put("footer", JSONObject().put("text", footerText))
                }
                replyHandler(null, embed, null, false)
            }
            "channelinfo" -> {
                val targetCh = options["channel"]?.ifBlank { channelId } ?: channelId
                val (srv, _) = resolveLiveServer(bot.id, rawToken, guildId)
                val ch = srv?.let { StudioJson.decodeChannels(it.channelsJson).firstOrNull { c -> c.id == targetCh } }
                val typeLabel = when (ch?.type) {
                    2 -> "Voice Channel"
                    13 -> "Stage Channel"
                    5 -> "Announcement"
                    else -> "Text Channel"
                }
                val embed = JSONObject().apply {
                    put("title", "Channel Info — #${ch?.name ?: targetCh}")
                    put("description", "**Channel ID:** `$targetCh`\n**Mention:** <#$targetCh>\n**Type:** $typeLabel")
                    put("color", botAccentColor)
                    put("footer", JSONObject().put("text", footerText))
                }
                replyHandler(null, embed, null, false)
            }
            "botinfo" -> {
                val uptimeSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceAtLeast(0L)
                val srvCount = baseRepo.getServers(bot.id).size
                val cmdCount = baseRepo.getEnabledCommands(bot.id).size
                val embed = JSONObject().apply {
                    put("title", "${bot.name} — Bot Info")
                    put("description", "**Servers:** $srvCount\n**Enabled Commands:** $cmdCount\n**Gateway Ping:** ${gatewayLatencyMs}ms\n**Uptime:** ${uptimeSec / 3600}h ${(uptimeSec % 3600) / 60}m")
                    put("color", botAccentColor)
                    put("footer", JSONObject().put("text", footerText))
                }
                replyHandler(null, embed, null, false)
            }
            "serverstats", "membercount" -> {
                val (srv, live) = resolveLiveServer(bot.id, rawToken, guildId)
                val serverTitle = srv?.name?.takeIf { it.isNotBlank() } ?: "Discord Server"
                val memberCount = live?.memberCount?.takeIf { it > 0 } ?: srv?.memberCount?.takeIf { it > 0 }
                val onlineCount = live?.onlineCount?.takeIf { it > 0 }
                val chCount = srv?.let { StudioJson.decodeChannels(it.channelsJson).size } ?: live?.channels?.size ?: 0
                val roleCount = srv?.let { StudioJson.decodeRoles(it.rolesJson).size } ?: live?.roles?.size ?: 0
                val desc = buildString {
                    append("**Total Members:** ${memberCount ?: "Unavailable"}\n")
                    if (onlineCount != null) {
                        append("**Online Now:** $onlineCount\n")
                    }
                    if (name == "serverstats" || chCount > 0 || roleCount > 0) {
                        append("**Text Channels:** $chCount\n")
                        append("**Roles:** $roleCount")
                    }
                }.trim()
                val embed = JSONObject().apply {
                    put("title", if (name == "membercount") "👥 $serverTitle — Member Count" else "📊 $serverTitle — Live Statistics")
                    put("description", desc)
                    if (!srv?.iconUrl.isNullOrBlank()) {
                        put("thumbnail", JSONObject().put("url", srv?.iconUrl))
                    }
                    put("color", 0x23A55A)
                    put("footer", JSONObject().put("text", footerText))
                }
                replyHandler(null, embed, null, false)
            }
            "profile", "rank" -> {
                val targetId = options["target"]?.ifBlank { invokerId } ?: invokerId
                val xp = advRepo.getMemberXp(bot.id, guildId, targetId)
                val rewards = ultimateRepo.getMemberRewards(bot.id, guildId, targetId)
                val nextLvlXp = AdvancedModulesRepository.xpRequiredForLevel((xp?.level ?: 0) + 1)
                val badgesLabel = rewards?.badgesCsv?.takeIf { it.isNotBlank() } ?: "None yet (try /daily)"
                val embed = JSONObject().apply {
                    put("title", "XP Rank & Profile — ${xp?.username ?: invokerName}")
                    put(
                        "description",
                        "**Level:** ${xp?.level ?: 0}\n**Total XP:** ${xp?.xp ?: 0} / $nextLvlXp\n" +
                            "**Messages Sent:** ${xp?.messageCount ?: 0}\n" +
                            "**Coins:** ${rewards?.coins ?: 0} • **Streak:** ${rewards?.streakDays ?: 0}d\n" +
                            "**Badges:** $badgesLabel"
                    )
                    put("color", 0x5865F2)
                }
                replyHandler(null, embed, null, false)
            }
            "leaderboard" -> {
                val top = advRepo.getGuildLeaderboard(bot.id, guildId).take(10)
                val desc = if (top.isEmpty()) "No XP recorded in this server yet." else {
                    top.mapIndexed { i, m -> "**#${i + 1}** <@${m.userId}> — Level **${m.level}** (${m.xp} XP)" }.joinToString("\n")
                }
                val embed = JSONObject().apply {
                    put("title", "🏆 Server XP Leaderboard")
                    put("description", desc)
                    put("color", 0xF0B232)
                }
                replyHandler(null, embed, null, false)
            }
            "warn" -> {
                val targetId = options["target"].orEmpty()
                val reason = options["reason"] ?: "Rule violation"
                val total = baseRepo.addWarning(
                    ModerationWarningEntity(botId = bot.id, guildId = guildId, targetUserId = targetId, targetUsername = targetId, moderatorName = invokerName, reason = reason)
                )
                replyHandler("Warned <@$targetId> (**$total** total warnings). Reason: $reason", null, null, false)
            }
            "warnings" -> {
                val targetId = options["target"].orEmpty()
                replyHandler("Checking moderation ledger for <@$targetId> — inspect full history inside Discord Bot Studio → Moderation.", null, null, true)
            }
            "tempban" -> {
                val targetId = options["target"].orEmpty()
                val hours = options["hours"]?.toIntOrNull()?.coerceIn(1, 720) ?: 24
                val reason = "${options["reason"] ?: "Tempban"} (${hours}h)"
                when (val banRes = restClient.banMember(rawToken, guildId, targetId, reason)) {
                    is DiscordApiResult.Success -> {
                        ultimateRepo.recordTempBan(bot.id, guildId, targetId, targetId, reason, hours)
                        replyHandler("Temporarily banned <@$targetId> for **$hours hours** (automatic unban scheduled). Reason: $reason", null, null, false)
                    }
                    is DiscordApiResult.Failure -> replyHandler("Tempban failed: ${banRes.message}", null, null, true)
                }
            }
            "unban" -> {
                val targetId = options["user_id"].orEmpty().trim()
                when (val res = restClient.unbanMember(rawToken, guildId, targetId, "Unbanned by $invokerName")) {
                    is DiscordApiResult.Success -> replyHandler("Unbanned user ID `$targetId`.", null, null, false)
                    is DiscordApiResult.Failure -> replyHandler("Unban failed: ${res.message}", null, null, true)
                }
            }
            "slowmode" -> {
                val seconds = options["seconds"]?.toIntOrNull()?.coerceIn(0, 21600) ?: 5
                when (val res = restClient.updateChannelSlowmode(rawToken, channelId, seconds)) {
                    is DiscordApiResult.Success -> replyHandler(
                        if (seconds == 0) "⏱ Slowmode disabled for <#$channelId>."
                        else "⏱ Channel slowmode set to **${seconds}s** for <#$channelId>.",
                        null, null, false
                    )
                    is DiscordApiResult.Failure -> replyHandler("Slowmode update failed: ${res.message}", null, null, true)
                }
            }
            "lock" -> {
                when (val res = restClient.lockOrUnlockChannel(rawToken, channelId, guildId, locked = true)) {
                    is DiscordApiResult.Success -> replyHandler("🔒 Locked <#$channelId> for `@everyone`.", null, null, false)
                    is DiscordApiResult.Failure -> replyHandler("Lock failed: ${res.message}", null, null, true)
                }
            }
            "unlock" -> {
                when (val res = restClient.lockOrUnlockChannel(rawToken, channelId, guildId, locked = false)) {
                    is DiscordApiResult.Success -> replyHandler("🔓 Unlocked <#$channelId> for `@everyone`.", null, null, false)
                    is DiscordApiResult.Failure -> replyHandler("Unlock failed: ${res.message}", null, null, true)
                }
            }
            "daily" -> {
                val claim = ultimateRepo.claimDaily(bot.id, guildId.ifBlank { "global" }, invokerId, invokerName)
                if (!claim.granted) {
                    val hrs = (claim.remainingMillis / 3_600_000L).coerceAtLeast(1L)
                    replyHandler("⏳ Daily reward already claimed! Come back in ~**${hrs}h**.", null, null, true)
                } else {
                    val embed = JSONObject().apply {
                        put("title", "🎁 Daily Reward Claimed!")
                        put(
                            "description",
                            "**+${claim.coinsEarned} Coins** & **${claim.streakDays}-Day Streak**!\n" +
                                if (claim.newBadges.isNotEmpty()) "**Unlocked Badges:** ${claim.newBadges.joinToString(", ")}" else ""
                        )
                        put("color", 0x23A55A)
                    }
                    replyHandler(null, embed, null, false)
                }
            }
            "weekly" -> {
                val claim = ultimateRepo.claimWeekly(bot.id, guildId.ifBlank { "global" }, invokerId, invokerName)
                if (!claim.granted) {
                    val days = (claim.remainingMillis / 86_400_000L).coerceAtLeast(1L)
                    replyHandler("⏳ Weekly chest already claimed! Available again in ~**${days}d**.", null, null, true)
                } else {
                    val embed = JSONObject().apply {
                        put("title", "💎 Weekly Reward Chest!")
                        put("description", "**+${claim.coinsEarned} Coins** added to your balance!")
                        put("color", 0x5865F2)
                    }
                    replyHandler(null, embed, null, false)
                }
            }
            "badges" -> {
                val rewards = ultimateRepo.getMemberRewards(bot.id, guildId.ifBlank { "global" }, invokerId)
                val list = rewards?.badgesCsv?.takeIf { it.isNotBlank() } ?: "No badges unlocked yet. Claim `/daily` or `/weekly`!"
                val embed = JSONObject().apply {
                    put("title", "🏅 Achievement Badges — $invokerName")
                    put("description", "**Earned Badges:** $list\n**Coins Balance:** ${rewards?.coins ?: 0}")
                    put("color", 0xF0B232)
                }
                replyHandler(null, embed, null, false)
            }
            "backup" -> {
                val label = options["note"].orEmpty().ifBlank { "Slash Backup by $invokerName" }
                val snap = ultimateRepo.createBotBackupSnapshot(bot.id, label)
                replyHandler(
                    if (snap != null) "💾 Configuration backup **#${snap.id}** saved (`$label`)." else "Unable to create backup.",
                    null, null, true
                )
            }
            "suggest" -> {
                val idea = options["idea"].orEmpty()
                advRepo.saveSuggestion(SuggestionEntity(botId = bot.id, guildId = guildId, channelId = channelId, authorUsername = invokerName, content = idea))
                val embed = JSONObject().apply {
                    put("title", "💡 New Community Suggestion")
                    put("description", idea)
                    put("footer", JSONObject().put("text", "Suggested by $invokerName • Status: Pending"))
                    put("color", 0x5865F2)
                }
                replyHandler(null, embed, null, false)
            }
            "announce" -> {
                val title = options["title"] ?: "Server Announcement"
                val body = options["message"] ?: ""
                val embed = JSONObject().apply {
                    put("title", "📢 $title")
                    put("description", body)
                    put("footer", JSONObject().put("text", "Announced by $invokerName"))
                    put("color", 0x5865F2)
                }
                replyHandler(null, embed, null, false)
            }
            "rules" -> {
                val logCfg = advRepo.getLoggingConfig(bot.id)
                val (srv, _) = resolveLiveServer(bot.id, rawToken, guildId)
                val serverLabel = srv?.name?.takeIf { it.isNotBlank() } ?: bot.name
                val rulesBody = logCfg.serverRulesText.trim().ifBlank {
                    "1. Be respectful to all members.\n2. No spam, scams, or unauthorized links.\n3. Follow Discord Community Guidelines."
                }
                val embed = JSONObject().apply {
                    put("title", "📜 $serverLabel — Server Rules")
                    put("description", rulesBody.take(4000))
                    put("color", botAccentColor)
                    put("footer", JSONObject().put("text", footerText))
                }
                replyHandler(null, embed, null, false)
            }
            "ticket" -> {
                val reason = options["reason"] ?: "Support request"
                openLiveTicket(bot, rawToken, guildId, invokerId, invokerName, "General Support", reason, null, null, replyHandler)
                DiscordApiResult.Success(Unit)
            }

            // --- ALL 17+ LEGAL DISCORD SERVER VOICE MUSIC COMMANDS ---
            "join" -> {
                val bridge = musicEngine.voiceBridge
                val targetVc = if (guildId.isNotBlank()) bridge?.getUserVoiceChannelId(guildId, invokerId) else null
                if (guildId.isBlank() || targetVc.isNullOrBlank()) {
                    replyHandler("🔊 Join a Voice Channel in this server first, then run `/join`!", null, null, true)
                } else {
                    when (val resVc = musicEngine.joinVoiceChannel(bot.id, guildId, targetVc)) {
                        is VoiceConnectOutcome.Connected -> replyHandler("🔊 Joined <#$targetVc> and ready to stream audio!", null, null, false)
                        is VoiceConnectOutcome.DaveRequired -> replyHandler("⚠️ ${resVc.message}", null, null, false)
                        is VoiceConnectOutcome.Failed -> replyHandler("❌ Could not join <#$targetVc>: ${resVc.message}", null, null, true)
                    }
                }
            }
            "leave", "disconnect" -> {
                musicEngine.leaveVoiceChannel(bot.id, guildId)
                replyHandler("👋 Left the voice channel and cleared the server music queue.", null, null, false)
            }
            "play" -> {
                val query = options["query"].orEmpty()
                val mCfg = advRepo.getMusicConfig(bot.id)
                val targetGuild = guildId.ifBlank { "default" }
                val bridge = musicEngine.voiceBridge
                val userVcId = if (guildId.isNotBlank()) bridge?.getUserVoiceChannelId(guildId, invokerId) else null
                val activeVcId = userVcId ?: musicEngine.getState(targetGuild).connectedVoiceChannelId

                if (guildId.isNotBlank() && activeVcId.isNullOrBlank()) {
                    replyHandler("🔊 Please join a Voice Channel in this server first, then run `/play <song or HTTPS audio URL>`!", null, null, true)
                } else {
                    when (val resolved = musicEngine.resolveLegalSource(query, invokerName)) {
                        is MusicSourceResolution.PlayableTrack -> {
                            if (resolved.track.sourceType == "YOUTUBE_EMBED") {
                                val ytEmbed = JSONObject().apply {
                                    put("title", "YouTube Link — ${resolved.track.title}")
                                    put(
                                        "description",
                                        "**Channel:** ${resolved.track.artist}\n" +
                                            "**Watch Link:** https://www.youtube.com/watch?v=${resolved.track.streamUrl}\n\n" +
                                            "ℹ️ YouTube streams cannot be extracted into Discord Voice Channels due to YouTube Terms of Service. " +
                                            "To play audio inside **<#${activeVcId ?: "your VC"}>**, run `/play <song name>` or paste a direct HTTPS `.mp3` / `.ogg` / `.m4a` / radio stream URL."
                                    )
                                    if (resolved.track.thumbnailUrl.isNotBlank()) {
                                        put("thumbnail", JSONObject().put("url", resolved.track.thumbnailUrl))
                                    }
                                    put("color", 0xFF0000)
                                    put("footer", JSONObject().put("text", "Requested by $invokerName"))
                                }
                                replyHandler(null, ytEmbed, null, false)
                            } else if (guildId.isNotBlank() && !activeVcId.isNullOrBlank()) {
                                when (val vcRes = musicEngine.enqueueAndPlayInDiscordVc(bot.id, targetGuild, activeVcId, resolved.track, mCfg.defaultVolume)) {
                                    is VcPlaybackResult.Streaming, is VcPlaybackResult.Queued -> {
                                        val st = musicEngine.getState(targetGuild)
                                        val (embed, comps) = LegalMusicPlayerEngine.buildNowPlayingEmbedAndButtons(st)
                                        replyHandler(null, embed, comps, false)
                                    }
                                    is VcPlaybackResult.DaveRequired -> {
                                        val errEmbed = JSONObject().apply {
                                            put("title", "Discord Voice E2EE (Code 4017)")
                                            put("description", vcRes.message)
                                            put("color", 0xF0B232)
                                        }
                                        replyHandler(null, errEmbed, null, false)
                                    }
                                    is VcPlaybackResult.Failed -> {
                                        replyHandler("❌ **Voice Playback Failed:** ${vcRes.message}", null, null, true)
                                    }
                                }
                            } else {
                                val state = musicEngine.enqueueAndPlay(targetGuild, resolved.track, mCfg.defaultVolume)
                                val (embed, comps) = LegalMusicPlayerEngine.buildNowPlayingEmbedAndButtons(state)
                                replyHandler(null, embed, comps, false)
                            }
                        }
                        is MusicSourceResolution.MetadataOnly -> {
                            val embed = JSONObject().apply {
                                put("title", "Spotify Metadata — ${resolved.track.title}")
                                put("description", "**Artist:** ${resolved.track.artist}\n\nℹ️ ${resolved.notice}")
                                if (resolved.track.thumbnailUrl.isNotBlank()) put("thumbnail", JSONObject().put("url", resolved.track.thumbnailUrl))
                                put("color", 0x1DB954)
                            }
                            replyHandler(null, embed, null, false)
                        }
                        is MusicSourceResolution.Unsupported -> {
                            replyHandler("❌ **Unsupported Audio Source:** ${resolved.reason}", null, null, true)
                        }
                    }
                }
            }
            "pause" -> replyHandler(if (musicEngine.pause(guildId)) "⏸ Playback paused." else "Nothing is actively playing.", null, null, false)
            "resume" -> replyHandler(if (musicEngine.resume(guildId)) "▶️ Playback resumed." else "No paused track to resume.", null, null, false)
            "skip" -> replyHandler(musicEngine.skip(guildId)?.let { "⏭ Skipped to **${it.title}**." } ?: "⏹ Queue ended.", null, null, false)
            "stop" -> { musicEngine.stop(guildId); replyHandler("⏹ Music stopped and server queue cleared.", null, null, false) }
            "queue" -> {
                val st = musicEngine.getState(guildId)
                val desc = buildString {
                    append("**Now Playing:** ${st.currentTrack?.title ?: "None"}\n\n")
                    if (st.queue.isEmpty()) append("No upcoming tracks in queue.")
                    else st.queue.take(15).forEachIndexed { idx, t -> append("`${idx + 1}.` **${t.title}** (${t.requestedBy})\n") }
                }
                replyHandler(null, JSONObject().put("title", "🎶 Server Music Queue").put("description", desc).put("color", 0x5865F2), null, false)
            }
            "nowplaying" -> {
                val (embed, comps) = LegalMusicPlayerEngine.buildNowPlayingEmbedAndButtons(musicEngine.getState(guildId))
                replyHandler(null, embed, comps, false)
            }
            "volume" -> {
                val lvl = options["level"]?.toIntOrNull() ?: 75
                val set = musicEngine.setVolume(guildId, lvl)
                replyHandler("🔊 Volume set to **$set%**.", null, null, false)
            }
            "loop" -> {
                val mode = musicEngine.cycleOrSetLoop(guildId, options["mode"])
                replyHandler("🔁 Loop mode is now **${mode.label}**.", null, null, false)
            }
            "shuffle" -> {
                val count = musicEngine.shuffleQueue(guildId)
                replyHandler("🔀 Shuffled **$count** upcoming track(s).", null, null, false)
            }
            "clearqueue" -> {
                val cleared = musicEngine.clearQueue(guildId)
                replyHandler("🧹 Cleared **$cleared** upcoming track(s) from this server's queue.", null, null, false)
            }
            "remove" -> {
                val pos = options["position"]?.toIntOrNull() ?: 1
                val removed = musicEngine.removeTrack(guildId, pos)
                replyHandler(removed?.let { "🗑 Removed **${it.title}** from position #$pos." } ?: "No track found at position #$pos.", null, null, true)
            }
            "jump" -> {
                val pos = options["position"]?.toIntOrNull() ?: 1
                val jumped = musicEngine.jumpToTrack(guildId, pos)
                replyHandler(jumped?.let { "⏩ Jumped directly to **${it.title}**." } ?: "No track found at position #$pos.", null, null, true)
            }
            "seek" -> {
                val sec = options["seconds"]?.toIntOrNull() ?: 0
                val ok = musicEngine.seekTo(guildId, sec)
                replyHandler(if (ok) "⏩ Seeked to **${LegalMusicPlayerEngine.formatTime(sec)}**." else "No active track to seek.", null, null, false)
            }
            "lyrics" -> {
                val st = musicEngine.getState(guildId)
                val title = options["query"]?.ifBlank { st.currentTrack?.title } ?: st.currentTrack?.title ?: "No active track"
                val snippet = st.currentTrack?.lyricsSnippet?.takeIf { it.isNotBlank() }
                    ?: "Licensed lyrics are not bundled for **$title**. Add custom track lyrics in the Music Playlist editor."
                replyHandler(null, JSONObject().put("title", "🎤 Lyrics — $title").put("description", snippet).put("color", 0x5865F2), null, false)
            }
            "filters" -> {
                val preset = musicEngine.setFilter(guildId, options["preset"] ?: MusicFilterPreset.NONE.name)
                replyHandler("🎛 Audio filter preset set to **${preset.label}**.", null, null, false)
            }
            "autoplay" -> {
                val on = musicEngine.toggleAutoplay(guildId)
                replyHandler("✨ Autoplay is now **${if (on) "Enabled" else "Disabled"}**.", null, null, false)
            }
            else -> return null // Fall through to original CommandAndAutomationProcessor
        }
        return res is DiscordApiResult.Success
    }

    private suspend fun openLiveTicket(
        bot: BotProjectEntity,
        rawToken: String,
        guildId: String,
        userId: String,
        username: String,
        category: String,
        reason: String,
        interactionId: String?,
        interactionToken: String?,
        replyHandler: (suspend (String?, JSONObject?, JSONArray?, Boolean) -> DiscordApiResult<Unit>)? = null
    ) {
        val cfg = advRepo.getTicketConfig(bot.id)
        val supportRoles = cfg.supportRoleIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val cleanChannelName = "ticket-${username.lowercase().filter { it.isLetterOrDigit() }.take(12)}-${System.currentTimeMillis() % 1000}"

        val createdChannelId = if (guildId.isNotBlank()) {
            when (val chRes = restClient.createPrivateTicketChannel(rawToken, guildId, cleanChannelName, cfg.categoryChannelId, userId, supportRoles)) {
                is DiscordApiResult.Success -> chRes.data
                is DiscordApiResult.Failure -> ""
            }
        } else ""

        val ticketId = advRepo.saveTicket(
            TicketEntity(
                botId = bot.id,
                guildId = guildId,
                channelId = createdChannelId,
                openerUserId = userId,
                openerUsername = username,
                category = category,
                reason = reason,
                status = "OPEN"
            )
        )

        if (createdChannelId.isNotBlank()) {
            val welcomeEmbed = JSONObject().apply {
                put("title", "🎫 Ticket #$ticketId — $category")
                put("description", "Opened by <@$userId>\n**Reason:** $reason\n\nSupport staff will be with you shortly.")
                put("color", 0x5865F2)
            }
            val btnRow = JSONArray().apply {
                put(JSONObject().put("type", 2).put("style", 1).put("label", "Claim Ticket").put("custom_id", "studio_ticket_claim:$ticketId"))
                put(JSONObject().put("type", 2).put("style", 4).put("label", "Close & Transcript").put("custom_id", "studio_ticket_close:$ticketId"))
            }
            val comps = JSONArray().put(JSONObject().put("type", 1).put("components", btnRow))
            restClient.sendChannelMessage(rawToken, createdChannelId, content = "<@$userId>", embed = welcomeEmbed, components = comps)
        }

        val confirmMsg = if (createdChannelId.isNotBlank()) "Created private support ticket <#$createdChannelId> (#$ticketId)."
        else "Ticket #$ticketId recorded (grant Manage Channels permission for automatic private channel creation)."

        if (interactionId != null && interactionToken != null) {
            restClient.respondToInteraction(interactionId, interactionToken, content = confirmMsg, ephemeral = true)
        } else {
            replyHandler?.invoke(confirmMsg, null, null, true)
        }
        baseRepo.logActivity(bot.id, "INFO", "TICKETS", "Opened ticket #$ticketId ($category) for $username")
    }

    private suspend fun buildLiveTranscript(rawToken: String, channelId: String): String {
        if (channelId.isBlank()) return "No channel transcript available."
        return when (val res = restClient.fetchChannelMessages(rawToken, channelId, 30)) {
            is DiscordApiResult.Success -> res.data.ifBlank { "No messages recorded in ticket." }
            is DiscordApiResult.Failure -> "Transcript unavailable: ${res.message}"
        }
    }

    private suspend fun resolveLiveServer(
        botId: Long,
        rawToken: String,
        guildId: String
    ): Pair<com.example.data.local.DiscordServerEntity?, com.example.discord.DiscordGuildLiveDetails?> {
        if (guildId.isBlank()) return null to null
        val cached = baseRepo.getServer(botId, guildId)
        val live = restClient.fetchGuildLiveDetails(rawToken, guildId)
        if (live != null) {
            val updated = (cached ?: com.example.data.local.DiscordServerEntity(
                botId = botId,
                guildId = guildId,
                name = live.name
            )).copy(
                name = live.name,
                iconUrl = live.iconUrl ?: cached?.iconUrl,
                memberCount = if (live.memberCount > 0) live.memberCount else (cached?.memberCount ?: 0),
                channelsJson = if (live.channels.isNotEmpty()) StudioJson.encodeChannels(live.channels) else (cached?.channelsJson ?: "[]"),
                rolesJson = if (live.roles.isNotEmpty()) StudioJson.encodeRoles(live.roles) else (cached?.rolesJson ?: "[]"),
                lastSyncedAt = System.currentTimeMillis()
            )
            baseRepo.updateServer(updated)
            return updated to live
        }
        return cached to null
    }

    private data class Quad(val enabled: Boolean, val title: String, val desc: String, val color: Int)
}
