package com.example.ui

import com.example.data.local.GiveawayEntity
import com.example.data.local.PollEntity
import com.example.data.local.RolePanelEntity
import com.example.data.local.TicketConfigEntity
import com.example.data.local.TicketEntity
import com.example.data.model.StudioJson
import com.example.data.repository.AdvancedModulesRepository
import com.example.data.repository.BotStudioRepository
import com.example.discord.DiscordApiResult
import com.example.discord.DiscordRestClient
import com.example.runtime.LegalMusicPlayerEngine
import org.json.JSONArray
import org.json.JSONObject

/**
 * Coordinates live Discord REST v10 publishing for advanced modules:
 * Role Panels (Reaction/Button/Select), Server Rules, Ticket Panels + Transcripts,
 * Giveaways (Enter/Leave + SecureRandom draw/reroll), Polls, Announcements, and Now Playing cards.
 */
class AdvancedStudioActions(
    private val baseRepo: BotStudioRepository,
    private val advRepo: AdvancedModulesRepository,
    private val restClient: DiscordRestClient,
    private val musicEngine: LegalMusicPlayerEngine
) {
    suspend fun publishRolePanelLive(panel: RolePanelEntity): Pair<String, Boolean> {
        val token = baseRepo.decryptBotToken(panel.botId)
            ?: return Pair("Connect a verified Discord bot token first.", false)
        if (panel.channelId.isBlank()) {
            return Pair("Select or enter a target Discord channel ID first.", false)
        }
        val items = StudioJson.decodeRolePanelItems(panel.itemsJson)
        if (items.isEmpty()) {
            return Pair("Add at least one role mapping before publishing.", false)
        }

        val descBuilder = StringBuilder(panel.description.ifBlank { "Pick your roles below:" }).append("\n\n")
        items.forEach { item ->
            descBuilder.append("${item.emoji.ifBlank { "•" }} **${item.label.ifBlank { item.roleName }}** — <@&${item.roleId}>\n")
        }
        val embed = JSONObject().apply {
            put("title", panel.title.ifBlank { "Self-Assignable Roles" })
            put("description", descBuilder.toString().take(3800))
            put("color", DiscordRestClient.parseHexColorInt(panel.colorHex))
        }

        val components: JSONArray? = when (panel.panelType) {
            "BUTTON" -> {
                val rows = JSONArray()
                items.chunked(5).take(5).forEach { chunk ->
                    val btnRow = JSONArray()
                    chunk.forEach { item ->
                        btnRow.put(JSONObject().apply {
                            put("type", 2)
                            put("style", item.buttonStyle.coerceIn(1, 4))
                            put("label", item.label.ifBlank { item.roleName }.take(80))
                            put("custom_id", "studio_role_btn:${item.roleId}")
                        })
                    }
                    rows.put(JSONObject().put("type", 1).put("components", btnRow))
                }
                rows
            }
            "SELECT" -> {
                val opts = JSONArray()
                items.take(25).forEach { item ->
                    opts.put(JSONObject().apply {
                        put("label", item.label.ifBlank { item.roleName }.take(80))
                        put("value", item.roleId)
                        put("description", "Toggle ${item.roleName.ifBlank { "role" }}".take(90))
                    })
                }
                val selectObj = JSONObject().apply {
                    put("type", 3)
                    put("custom_id", "studio_role_select:${panel.id}")
                    put("placeholder", "Choose a role to add or remove...")
                    put("options", opts)
                }
                JSONArray().put(JSONObject().put("type", 1).put("components", JSONArray().put(selectObj)))
            }
            else -> null
        }

        return when (val sent = restClient.sendChannelMessage(token, panel.channelId.trim(), embed = embed, components = components)) {
            is DiscordApiResult.Success -> {
                val msgId = sent.data
                if (panel.panelType == "REACTION" && msgId.isNotBlank()) {
                    items.forEach { item ->
                        if (item.emoji.isNotBlank()) {
                            restClient.addReaction(token, panel.channelId.trim(), msgId, item.emoji.trim())
                        }
                    }
                }
                advRepo.saveRolePanel(panel.copy(publishedMessageId = msgId))
                baseRepo.logActivity(panel.botId, "INFO", "ROLES", "Published ${panel.panelType} role panel '${panel.title}' (msg=$msgId)")
                Pair("Published ${panel.panelType.lowercase()} role panel live to Discord!", true)
            }
            is DiscordApiResult.Failure -> Pair("Publish failed: ${sent.message}", false)
        }
    }

    suspend fun publishServerRulesLive(botId: Long, channelId: String, rulesText: String): Pair<String, Boolean> {
        val token = baseRepo.decryptBotToken(botId)
            ?: return Pair("Connect a verified Discord bot token first.", false)
        if (channelId.isBlank()) return Pair("Select a target channel first.", false)
        val embed = JSONObject().apply {
            put("title", "📜 Server Rules & Guidelines")
            put("description", rulesText.ifBlank { "Be respectful and follow Discord's Community Guidelines." }.take(3900))
            put("color", 0x5865F2)
        }
        return when (val res = restClient.sendChannelMessage(token, channelId.trim(), embed = embed)) {
            is DiscordApiResult.Success -> {
                baseRepo.logActivity(botId, "INFO", "LOGGING", "Published custom server rules to channel #$channelId")
                Pair("Server rules published live to Discord!", true)
            }
            is DiscordApiResult.Failure -> Pair("Rules publish failed: ${res.message}", false)
        }
    }

    suspend fun sendNowPlayingToDiscord(botId: Long, guildId: String, channelId: String): Pair<String, Boolean> {
        val token = baseRepo.decryptBotToken(botId)
            ?: return Pair("Connect a verified Discord bot token first.", false)
        if (channelId.isBlank()) return Pair("Select a Discord channel first.", false)
        val state = musicEngine.getState(guildId)
        val (embed, comps) = LegalMusicPlayerEngine.buildNowPlayingEmbedAndButtons(state)
        return when (val res = restClient.sendChannelMessage(token, channelId.trim(), embed = embed, components = comps)) {
            is DiscordApiResult.Success -> {
                baseRepo.logActivity(botId, "INFO", "MUSIC", "Sent interactive Now Playing controller to channel #$channelId")
                Pair("Now Playing controller posted to Discord!", true)
            }
            is DiscordApiResult.Failure -> Pair("Post failed: ${res.message}", false)
        }
    }

    suspend fun publishTicketPanelLive(cfg: TicketConfigEntity): Pair<String, Boolean> {
        val token = baseRepo.decryptBotToken(cfg.botId)
            ?: return Pair("Connect a verified Discord bot token first.", false)
        if (cfg.panelChannelId.isBlank()) return Pair("Select a Ticket Panel channel first.", false)

        val categories = StudioJson.decodeStringList(cfg.categoriesJson).take(5)
            .ifEmpty { listOf("General Support") }
        val btnRow = JSONArray()
        categories.forEach { cat ->
            btnRow.put(JSONObject().apply {
                put("type", 2)
                put("style", 1)
                put("label", "Open: $cat".take(80))
                put("custom_id", "studio_ticket_open:$cat")
            })
        }
        val embed = JSONObject().apply {
            put("title", "🎫 ${cfg.panelTitle.ifBlank { "Support Tickets" }}")
            put("description", cfg.panelDescription.ifBlank { "Click a button below to open a private support channel." })
            put("color", 0x5865F2)
        }
        val comps = JSONArray().put(JSONObject().put("type", 1).put("components", btnRow))
        return when (val res = restClient.sendChannelMessage(token, cfg.panelChannelId.trim(), embed = embed, components = comps)) {
            is DiscordApiResult.Success -> {
                advRepo.saveTicketConfig(cfg)
                baseRepo.logActivity(cfg.botId, "INFO", "TICKETS", "Published ticket panel with ${categories.size} categories")
                Pair("Ticket panel published live to Discord!", true)
            }
            is DiscordApiResult.Failure -> Pair("Ticket panel publish failed: ${res.message}", false)
        }
    }

    suspend fun closeOrReopenTicket(ticket: TicketEntity, close: Boolean, staffName: String): Pair<String, Boolean> {
        val token = baseRepo.decryptBotToken(ticket.botId)
        val transcript = if (close && !token.isNullOrBlank() && ticket.channelId.isNotBlank()) {
            when (val res = restClient.fetchChannelMessages(token, ticket.channelId, 40)) {
                is DiscordApiResult.Success -> res.data.ifBlank { ticket.transcriptText.ifBlank { "No messages found." } }
                is DiscordApiResult.Failure -> ticket.transcriptText.ifBlank { "Transcript unavailable: ${res.message}" }
            }
        } else ticket.transcriptText

        val updated = ticket.copy(
            status = if (close) "CLOSED" else "OPEN",
            transcriptText = transcript,
            closedAt = if (close) System.currentTimeMillis() else null
        )
        advRepo.saveTicket(updated)
        if (!token.isNullOrBlank() && ticket.channelId.isNotBlank()) {
            val statusMsg = if (close) "Ticket #${ticket.id} closed by **$staffName** (transcript archived)."
            else "Ticket #${ticket.id} reopened by **$staffName**."
            restClient.sendChannelMessage(token, ticket.channelId, content = statusMsg)
        }
        baseRepo.logActivity(ticket.botId, "INFO", "TICKETS", "${if (close) "Closed" else "Reopened"} ticket #${ticket.id}")
        return Pair(if (close) "Ticket #${ticket.id} closed & transcript archived." else "Ticket #${ticket.id} reopened.", true)
    }

    suspend fun publishGiveawayLive(giveaway: GiveawayEntity): Pair<String, Boolean> {
        val savedId = advRepo.saveGiveaway(giveaway)
        val token = baseRepo.decryptBotToken(giveaway.botId)
            ?: return Pair("Giveaway saved locally. Connect a Discord token to publish live.", true)
        if (giveaway.channelId.isBlank()) {
            return Pair("Giveaway saved. Select a Discord channel to publish it live.", true)
        }
        val endsUnix = giveaway.endsAt / 1000L
        val reqLine = buildString {
            if (giveaway.requiredRoleId.isNotBlank()) append("\n**Required Role:** <@&${giveaway.requiredRoleId}>")
            if (giveaway.minAccountAgeDays > 0) append("\n**Min Account Age:** ${giveaway.minAccountAgeDays} days")
        }
        val embed = JSONObject().apply {
            put("title", "🎉 GIVEAWAY: ${giveaway.prize}")
            put("description", "Click **Enter Giveaway** below for a chance to win!\n\n**Winners:** ${giveaway.winnerCount}\n**Ends:** <t:$endsUnix:R>$reqLine")
            put("color", 0x5865F2)
        }
        val btnRow = JSONArray().apply {
            put(JSONObject().put("type", 2).put("style", 3).put("label", "🎉 Enter Giveaway").put("custom_id", "studio_gw_enter:$savedId"))
            put(JSONObject().put("type", 2).put("style", 2).put("label", "Leave").put("custom_id", "studio_gw_leave:$savedId"))
        }
        val comps = JSONArray().put(JSONObject().put("type", 1).put("components", btnRow))
        return when (val res = restClient.sendChannelMessage(token, giveaway.channelId.trim(), embed = embed, components = comps)) {
            is DiscordApiResult.Success -> {
                advRepo.saveGiveaway(giveaway.copy(id = savedId, messageId = res.data))
                baseRepo.logActivity(giveaway.botId, "INFO", "GIVEAWAY", "Published live giveaway '${giveaway.prize}' (id=$savedId)")
                Pair("Giveaway published live to Discord with Enter/Leave buttons!", true)
            }
            is DiscordApiResult.Failure -> Pair("Saved locally, Discord post failed: ${res.message}", false)
        }
    }

    suspend fun finishOrRerollGiveaway(giveaway: GiveawayEntity, isReroll: Boolean): Pair<String, Boolean> {
        val entrants = StudioJson.decodeStringList(giveaway.entrantsJson)
        val draw = advRepo.drawAuditableWinners(entrants, giveaway.winnerCount)
        val updated = giveaway.copy(
            winnersJson = StudioJson.encodeStringList(draw.winners),
            auditSeedHex = draw.auditSeedHex,
            status = "ENDED"
        )
        advRepo.saveGiveaway(updated)
        val token = baseRepo.decryptBotToken(giveaway.botId)
        if (!token.isNullOrBlank() && giveaway.channelId.isNotBlank()) {
            val winnersText = if (draw.winners.isEmpty()) "No valid entrants." else draw.winners.joinToString(", ") { "<@$it>" }
            val embed = JSONObject().apply {
                put("title", if (isReroll) "🔁 Giveaway Rerolled: ${giveaway.prize}" else "🏆 Giveaway Ended: ${giveaway.prize}")
                put("description", "**Winner(s):** $winnersText\n**Entrants:** ${entrants.size}\n**Cryptographic Audit Proof:** `${draw.auditSeedHex}`")
                put("color", 0x23A55A)
            }
            restClient.sendChannelMessage(token, giveaway.channelId, embed = embed)
        }
        baseRepo.logActivity(giveaway.botId, "AUDIT", "GIVEAWAY", "${if (isReroll) "Rerolled" else "Ended"} giveaway '${giveaway.prize}' (proof=${draw.auditSeedHex})")
        val summary = if (draw.winners.isEmpty()) "Giveaway ended with 0 entrants (proof ${draw.auditSeedHex.take(10)})."
        else "${if (isReroll) "Rerolled" else "Selected"} ${draw.winners.size} winner(s) via SecureRandom (proof ${draw.auditSeedHex.take(10)})."
        return Pair(summary, true)
    }

    suspend fun publishPollLive(poll: PollEntity): Pair<String, Boolean> {
        val options = StudioJson.decodeStringList(poll.optionsJson).take(6)
        if (options.size < 2) return Pair("Provide at least 2 poll options.", false)
        val emojis = listOf("1️⃣", "2️⃣", "3️⃣", "4️⃣", "5️⃣", "6️⃣")
        val savedId = advRepo.savePoll(poll)
        val token = baseRepo.decryptBotToken(poll.botId)
            ?: return Pair("Poll saved. Connect a Discord token to publish live.", true)
        if (poll.channelId.isBlank()) return Pair("Poll saved. Select a channel to publish live.", true)

        val body = options.mapIndexed { i, opt -> "${emojis[i]}  $opt" }.joinToString("\n\n")
        val embed = JSONObject().apply {
            put("title", "📊 Poll: ${poll.question}")
            put("description", body)
            put("footer", JSONObject().put("text", "React below to vote!"))
            put("color", 0x5865F2)
        }
        return when (val res = restClient.sendChannelMessage(token, poll.channelId.trim(), embed = embed)) {
            is DiscordApiResult.Success -> {
                val msgId = res.data
                if (msgId.isNotBlank()) {
                    options.indices.forEach { i -> restClient.addReaction(token, poll.channelId.trim(), msgId, emojis[i]) }
                }
                advRepo.savePoll(poll.copy(id = savedId, messageId = msgId))
                baseRepo.logActivity(poll.botId, "INFO", "POLL", "Published poll '${poll.question}' to channel #${poll.channelId}")
                Pair("Poll published live with vote reactions!", true)
            }
            is DiscordApiResult.Failure -> Pair("Poll post failed: ${res.message}", false)
        }
    }

    suspend fun publishAnnouncementLive(botId: Long, channelId: String, title: String, message: String, colorHex: String): Pair<String, Boolean> {
        val token = baseRepo.decryptBotToken(botId)
            ?: return Pair("Connect a verified Discord bot token first.", false)
        if (channelId.isBlank()) return Pair("Select a Discord channel first.", false)
        val embed = JSONObject().apply {
            put("title", "📢 ${title.ifBlank { "Announcement" }}")
            put("description", message.take(3900))
            put("color", DiscordRestClient.parseHexColorInt(colorHex))
        }
        return when (val res = restClient.sendChannelMessage(token, channelId.trim(), embed = embed)) {
            is DiscordApiResult.Success -> {
                baseRepo.logActivity(botId, "INFO", "ANNOUNCEMENT", "Sent announcement '$title' to channel #$channelId")
                Pair("Announcement published live to Discord!", true)
            }
            is DiscordApiResult.Failure -> Pair("Announcement failed: ${res.message}", false)
        }
    }
}
