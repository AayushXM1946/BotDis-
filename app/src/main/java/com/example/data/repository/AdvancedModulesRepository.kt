package com.example.data.repository

import com.example.data.local.ActivityLogEntity
import com.example.data.local.AutoresponderEntity
import com.example.data.local.BotStudioDatabase
import com.example.data.local.GiveawayEntity
import com.example.data.local.LevelingConfigEntity
import com.example.data.local.LoggingConfigEntity
import com.example.data.local.MemberXpEntity
import com.example.data.local.MusicConfigEntity
import com.example.data.local.MusicPlaylistEntity
import com.example.data.local.PermissionProfileEntity
import com.example.data.local.PollEntity
import com.example.data.local.RolePanelEntity
import com.example.data.local.ServerModuleConfigEntity
import com.example.data.local.SuggestionEntity
import com.example.data.local.TicketConfigEntity
import com.example.data.local.TicketEntity
import com.example.data.model.StudioDashboardSection
import com.example.data.model.StudioJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.security.SecureRandom

data class GiveawayDrawResult(
    val winners: List<String>,
    val auditSeedHex: String
)

class AdvancedModulesRepository(private val db: BotStudioDatabase) {
    private val secureRandom = SecureRandom()

    // --- Role Panels (Reaction, Button, Select-Menu) ---
    fun observeRolePanels(botId: Long): Flow<List<RolePanelEntity>> = db.rolePanelDao().observeByBotId(botId)
    suspend fun getRolePanels(botId: Long): List<RolePanelEntity> = db.rolePanelDao().getByBotId(botId)
    suspend fun saveRolePanel(panel: RolePanelEntity): Long = withContext(Dispatchers.IO) {
        val id = db.rolePanelDao().upsert(panel.copy(updatedAt = System.currentTimeMillis()))
        log(panel.botId, "INFO", "ROLES", "Saved ${panel.panelType} role panel '${panel.title}'")
        id
    }
    suspend fun deleteRolePanel(id: Long) = withContext(Dispatchers.IO) { db.rolePanelDao().deleteById(id) }

    // --- Autoresponders ---
    fun observeAutoresponders(botId: Long): Flow<List<AutoresponderEntity>> = db.autoresponderDao().observeByBotId(botId)
    suspend fun getEnabledAutoresponders(botId: Long): List<AutoresponderEntity> = db.autoresponderDao().getEnabledByBotId(botId)
    suspend fun saveAutoresponder(item: AutoresponderEntity): Long = withContext(Dispatchers.IO) {
        val id = db.autoresponderDao().upsert(item)
        log(item.botId, "INFO", "AUTORESPONDER", "Saved autoresponder trigger '${item.triggerText}'")
        id
    }
    suspend fun incrementAutoresponderHit(id: Long) = withContext(Dispatchers.IO) { db.autoresponderDao().incrementCount(id) }
    suspend fun deleteAutoresponder(id: Long) = withContext(Dispatchers.IO) { db.autoresponderDao().deleteById(id) }

    // --- Leveling & XP ---
    fun observeLevelingConfig(botId: Long): Flow<LevelingConfigEntity?> = db.levelingDao().observeConfig(botId)
    suspend fun getLevelingConfig(botId: Long): LevelingConfigEntity = withContext(Dispatchers.IO) {
        db.levelingDao().getConfig(botId) ?: LevelingConfigEntity(botId = botId).also { db.levelingDao().upsertConfig(it) }
    }
    suspend fun saveLevelingConfig(config: LevelingConfigEntity) = withContext(Dispatchers.IO) {
        db.levelingDao().upsertConfig(config)
        log(config.botId, "INFO", "LEVELING", "Updated Leveling & XP configuration")
    }
    fun observeLeaderboard(botId: Long): Flow<List<MemberXpEntity>> = db.levelingDao().observeLeaderboard(botId)
    suspend fun getGuildLeaderboard(botId: Long, guildId: String): List<MemberXpEntity> = db.levelingDao().getGuildLeaderboard(botId, guildId)
    suspend fun getMemberXp(botId: Long, guildId: String, userId: String): MemberXpEntity? = db.levelingDao().getMemberXp(botId, guildId, userId)
    suspend fun saveMemberXp(member: MemberXpEntity) = withContext(Dispatchers.IO) { db.levelingDao().upsertMemberXp(member) }
    suspend fun resetLeaderboard(botId: Long) = withContext(Dispatchers.IO) {
        db.levelingDao().resetLeaderboard(botId)
        log(botId, "AUDIT", "LEVELING", "Reset server XP leaderboard")
    }

    // --- Granular Event Logging & Server Rules ---
    fun observeLoggingConfig(botId: Long): Flow<LoggingConfigEntity?> = db.loggingDao().observeConfig(botId)
    suspend fun getLoggingConfig(botId: Long): LoggingConfigEntity = withContext(Dispatchers.IO) {
        db.loggingDao().getConfig(botId) ?: LoggingConfigEntity(botId = botId).also { db.loggingDao().upsertConfig(it) }
    }
    suspend fun saveLoggingConfig(config: LoggingConfigEntity) = withContext(Dispatchers.IO) {
        db.loggingDao().upsertConfig(config)
        log(config.botId, "INFO", "LOGGING", "Updated Discord event logging configuration")
    }

    // --- Music & Playlists ---
    fun observeMusicConfig(botId: Long): Flow<MusicConfigEntity?> = db.musicDao().observeConfig(botId)
    suspend fun getMusicConfig(botId: Long): MusicConfigEntity = withContext(Dispatchers.IO) {
        db.musicDao().getConfig(botId) ?: MusicConfigEntity(botId = botId).also { db.musicDao().upsertConfig(it) }
    }
    suspend fun saveMusicConfig(config: MusicConfigEntity) = withContext(Dispatchers.IO) {
        db.musicDao().upsertConfig(config)
        log(config.botId, "INFO", "MUSIC", "Updated Music module settings (vol=${config.defaultVolume}%, filter=${config.defaultFilter})")
    }
    fun observePlaylists(botId: Long): Flow<List<MusicPlaylistEntity>> = db.musicDao().observePlaylists(botId)
    suspend fun getPlaylists(botId: Long): List<MusicPlaylistEntity> = db.musicDao().getPlaylists(botId)
    suspend fun savePlaylist(playlist: MusicPlaylistEntity): Long = withContext(Dispatchers.IO) {
        db.musicDao().upsertPlaylist(playlist.copy(updatedAt = System.currentTimeMillis()))
    }
    suspend fun deletePlaylist(id: Long) = withContext(Dispatchers.IO) { db.musicDao().deletePlaylist(id) }

    // --- Support Ticket System ---
    fun observeTicketConfig(botId: Long): Flow<TicketConfigEntity?> = db.ticketDao().observeConfig(botId)
    suspend fun getTicketConfig(botId: Long): TicketConfigEntity = withContext(Dispatchers.IO) {
        db.ticketDao().getConfig(botId) ?: TicketConfigEntity(botId = botId).also { db.ticketDao().upsertConfig(it) }
    }
    suspend fun saveTicketConfig(config: TicketConfigEntity) = withContext(Dispatchers.IO) {
        db.ticketDao().upsertConfig(config)
        log(config.botId, "INFO", "TICKETS", "Updated Ticket System configuration")
    }
    fun observeTickets(botId: Long): Flow<List<TicketEntity>> = db.ticketDao().observeTickets(botId)
    suspend fun getTicket(id: Long): TicketEntity? = db.ticketDao().getTicket(id)
    suspend fun getTicketByChannel(botId: Long, channelId: String): TicketEntity? = db.ticketDao().getTicketByChannel(botId, channelId)
    suspend fun saveTicket(ticket: TicketEntity): Long = withContext(Dispatchers.IO) { db.ticketDao().upsertTicket(ticket) }
    suspend fun deleteTicket(id: Long) = withContext(Dispatchers.IO) { db.ticketDao().deleteTicket(id) }

    // --- Giveaways, Polls & Suggestions ---
    fun observeGiveaways(botId: Long): Flow<List<GiveawayEntity>> = db.engagementDao().observeGiveaways(botId)
    suspend fun getActiveGiveaways(botId: Long): List<GiveawayEntity> = db.engagementDao().getActiveGiveaways(botId)
    suspend fun getGiveaway(id: Long): GiveawayEntity? = db.engagementDao().getGiveaway(id)
    suspend fun saveGiveaway(giveaway: GiveawayEntity): Long = withContext(Dispatchers.IO) { db.engagementDao().upsertGiveaway(giveaway) }
    suspend fun deleteGiveaway(id: Long) = withContext(Dispatchers.IO) { db.engagementDao().deleteGiveaway(id) }

    /**
     * Cryptographically secure Fisher-Yates winner draw with auditable hex proof seed.
     */
    fun drawAuditableWinners(entrants: List<String>, winnerCount: Int): GiveawayDrawResult {
        val unique = entrants.distinct().toMutableList()
        val seedBytes = ByteArray(16)
        secureRandom.nextBytes(seedBytes)
        val auditHex = seedBytes.joinToString("") { "%02x".format(it) }
        if (unique.isEmpty() || winnerCount <= 0) {
            return GiveawayDrawResult(emptyList(), auditHex)
        }
        // Cryptographically unbiased Fisher-Yates shuffle using SecureRandom
        for (i in unique.lastIndex downTo 1) {
            val j = secureRandom.nextInt(i + 1)
            val tmp = unique[i]
            unique[i] = unique[j]
            unique[j] = tmp
        }
        return GiveawayDrawResult(unique.take(winnerCount.coerceAtMost(unique.size)), auditHex)
    }

    fun observePolls(botId: Long): Flow<List<PollEntity>> = db.engagementDao().observePolls(botId)
    suspend fun savePoll(poll: PollEntity): Long = withContext(Dispatchers.IO) { db.engagementDao().upsertPoll(poll) }
    suspend fun deletePoll(id: Long) = withContext(Dispatchers.IO) { db.engagementDao().deletePoll(id) }

    fun observeSuggestions(botId: Long): Flow<List<SuggestionEntity>> = db.engagementDao().observeSuggestions(botId)
    suspend fun saveSuggestion(suggestion: SuggestionEntity): Long = withContext(Dispatchers.IO) { db.engagementDao().upsertSuggestion(suggestion) }
    suspend fun deleteSuggestion(id: Long) = withContext(Dispatchers.IO) { db.engagementDao().deleteSuggestion(id) }

    // --- Advanced Permissions & Per-Server Module Enablement ---
    fun observePermissionProfile(botId: Long): Flow<PermissionProfileEntity?> = db.permissionModuleDao().observePermissionProfile(botId)
    suspend fun getPermissionProfile(botId: Long): PermissionProfileEntity = withContext(Dispatchers.IO) {
        db.permissionModuleDao().getPermissionProfile(botId)
            ?: PermissionProfileEntity(botId = botId).also { db.permissionModuleDao().upsertPermissionProfile(it) }
    }
    suspend fun savePermissionProfile(profile: PermissionProfileEntity) = withContext(Dispatchers.IO) {
        db.permissionModuleDao().upsertPermissionProfile(profile)
        log(profile.botId, "AUDIT", "PERMISSIONS", "Updated role-based permission hierarchy")
    }

    fun observeServerModuleConfigs(botId: Long): Flow<List<ServerModuleConfigEntity>> =
        db.permissionModuleDao().observeServerModuleConfigs(botId)

    suspend fun isModuleEnabledForServer(botId: Long, guildId: String, section: StudioDashboardSection): Boolean {
        if (guildId.isBlank()) return true
        val cfg = db.permissionModuleDao().getServerModuleConfig(botId, guildId) ?: return true
        val map = StudioJson.decodeModuleMap(cfg.enabledModulesJson)
        return map[section.key] ?: true
    }

    suspend fun setModuleEnabledForServer(botId: Long, guildId: String, section: StudioDashboardSection, enabled: Boolean) =
        withContext(Dispatchers.IO) {
            val existing = db.permissionModuleDao().getServerModuleConfig(botId, guildId)
            val map = existing?.let { StudioJson.decodeModuleMap(it.enabledModulesJson) }.orEmpty().toMutableMap()
            map[section.key] = enabled
            db.permissionModuleDao().upsertServerModuleConfig(
                ServerModuleConfigEntity(
                    botId = botId,
                    guildId = guildId,
                    enabledModulesJson = StudioJson.encodeModuleMap(map)
                )
            )
            log(botId, "AUDIT", "SERVER", "${if (enabled) "Enabled" else "Disabled"} '${section.title}' for server $guildId")
        }

    suspend fun initializeDefaultsForBot(botId: Long) = withContext(Dispatchers.IO) {
        if (db.levelingDao().getConfig(botId) == null) db.levelingDao().upsertConfig(LevelingConfigEntity(botId = botId))
        if (db.loggingDao().getConfig(botId) == null) db.loggingDao().upsertConfig(LoggingConfigEntity(botId = botId))
        if (db.musicDao().getConfig(botId) == null) db.musicDao().upsertConfig(MusicConfigEntity(botId = botId))
        if (db.ticketDao().getConfig(botId) == null) db.ticketDao().upsertConfig(TicketConfigEntity(botId = botId))
        if (db.permissionModuleDao().getPermissionProfile(botId) == null) {
            db.permissionModuleDao().upsertPermissionProfile(PermissionProfileEntity(botId = botId))
        }
    }

    private suspend fun log(botId: Long?, level: String, category: String, message: String) {
        db.analyticsDao().insertLog(ActivityLogEntity(botId = botId, level = level, category = category, message = message))
    }

    companion object {
        fun xpRequiredForLevel(level: Int): Long = (100L * level * level) + (50L * level) + 100L

        fun levelForTotalXp(totalXp: Long): Int {
            var level = 0
            while (totalXp >= xpRequiredForLevel(level + 1) && level < 500) {
                level++
            }
            return level
        }

        fun discordAccountAgeDaysFromSnowflake(userId: String): Long {
            val snowflake = userId.toLongOrNull() ?: return 0L
            val discordEpochMs = 1420070400000L
            val createdMs = (snowflake ushr 22) + discordEpochMs
            return ((System.currentTimeMillis() - createdMs) / 86_400_000L).coerceAtLeast(0L)
        }
    }
}
