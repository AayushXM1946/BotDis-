package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RolePanelDao {
    @Query("SELECT * FROM role_panels WHERE botId = :botId ORDER BY updatedAt DESC")
    fun observeByBotId(botId: Long): Flow<List<RolePanelEntity>>

    @Query("SELECT * FROM role_panels WHERE botId = :botId")
    suspend fun getByBotId(botId: Long): List<RolePanelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(panel: RolePanelEntity): Long

    @Query("DELETE FROM role_panels WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AutoresponderDao {
    @Query("SELECT * FROM autoresponders WHERE botId = :botId ORDER BY id DESC")
    fun observeByBotId(botId: Long): Flow<List<AutoresponderEntity>>

    @Query("SELECT * FROM autoresponders WHERE botId = :botId AND enabled = 1")
    suspend fun getEnabledByBotId(botId: Long): List<AutoresponderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: AutoresponderEntity): Long

    @Query("UPDATE autoresponders SET triggerCount = triggerCount + 1 WHERE id = :id")
    suspend fun incrementCount(id: Long)

    @Query("DELETE FROM autoresponders WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface LevelingDao {
    @Query("SELECT * FROM leveling_configs WHERE botId = :botId LIMIT 1")
    fun observeConfig(botId: Long): Flow<LevelingConfigEntity?>

    @Query("SELECT * FROM leveling_configs WHERE botId = :botId LIMIT 1")
    suspend fun getConfig(botId: Long): LevelingConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: LevelingConfigEntity)

    @Query("SELECT * FROM member_xp WHERE botId = :botId ORDER BY xp DESC LIMIT 50")
    fun observeLeaderboard(botId: Long): Flow<List<MemberXpEntity>>

    @Query("SELECT * FROM member_xp WHERE botId = :botId AND guildId = :guildId ORDER BY xp DESC LIMIT 20")
    suspend fun getGuildLeaderboard(botId: Long, guildId: String): List<MemberXpEntity>

    @Query("SELECT * FROM member_xp WHERE botId = :botId AND guildId = :guildId AND userId = :userId LIMIT 1")
    suspend fun getMemberXp(botId: Long, guildId: String, userId: String): MemberXpEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemberXp(member: MemberXpEntity)

    @Query("DELETE FROM member_xp WHERE botId = :botId")
    suspend fun resetLeaderboard(botId: Long)
}

@Dao
interface LoggingDao {
    @Query("SELECT * FROM logging_configs WHERE botId = :botId LIMIT 1")
    fun observeConfig(botId: Long): Flow<LoggingConfigEntity?>

    @Query("SELECT * FROM logging_configs WHERE botId = :botId LIMIT 1")
    suspend fun getConfig(botId: Long): LoggingConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: LoggingConfigEntity)
}

@Dao
interface MusicDao {
    @Query("SELECT * FROM music_configs WHERE botId = :botId LIMIT 1")
    fun observeConfig(botId: Long): Flow<MusicConfigEntity?>

    @Query("SELECT * FROM music_configs WHERE botId = :botId LIMIT 1")
    suspend fun getConfig(botId: Long): MusicConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: MusicConfigEntity)

    @Query("SELECT * FROM music_playlists WHERE botId = :botId ORDER BY updatedAt DESC")
    fun observePlaylists(botId: Long): Flow<List<MusicPlaylistEntity>>

    @Query("SELECT * FROM music_playlists WHERE botId = :botId")
    suspend fun getPlaylists(botId: Long): List<MusicPlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: MusicPlaylistEntity): Long

    @Query("DELETE FROM music_playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)
}

@Dao
interface TicketDao {
    @Query("SELECT * FROM ticket_configs WHERE botId = :botId LIMIT 1")
    fun observeConfig(botId: Long): Flow<TicketConfigEntity?>

    @Query("SELECT * FROM ticket_configs WHERE botId = :botId LIMIT 1")
    suspend fun getConfig(botId: Long): TicketConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: TicketConfigEntity)

    @Query("SELECT * FROM tickets WHERE botId = :botId ORDER BY createdAt DESC LIMIT 100")
    fun observeTickets(botId: Long): Flow<List<TicketEntity>>

    @Query("SELECT * FROM tickets WHERE id = :id LIMIT 1")
    suspend fun getTicket(id: Long): TicketEntity?

    @Query("SELECT * FROM tickets WHERE botId = :botId AND channelId = :channelId LIMIT 1")
    suspend fun getTicketByChannel(botId: Long, channelId: String): TicketEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTicket(ticket: TicketEntity): Long

    @Query("DELETE FROM tickets WHERE id = :id")
    suspend fun deleteTicket(id: Long)
}

@Dao
interface EngagementDao {
    @Query("SELECT * FROM giveaways WHERE botId = :botId ORDER BY createdAt DESC LIMIT 50")
    fun observeGiveaways(botId: Long): Flow<List<GiveawayEntity>>

    @Query("SELECT * FROM giveaways WHERE botId = :botId AND status = 'ACTIVE'")
    suspend fun getActiveGiveaways(botId: Long): List<GiveawayEntity>

    @Query("SELECT * FROM giveaways WHERE id = :id LIMIT 1")
    suspend fun getGiveaway(id: Long): GiveawayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGiveaway(giveaway: GiveawayEntity): Long

    @Query("DELETE FROM giveaways WHERE id = :id")
    suspend fun deleteGiveaway(id: Long)

    @Query("SELECT * FROM polls WHERE botId = :botId ORDER BY createdAt DESC LIMIT 50")
    fun observePolls(botId: Long): Flow<List<PollEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPoll(poll: PollEntity): Long

    @Query("DELETE FROM polls WHERE id = :id")
    suspend fun deletePoll(id: Long)

    @Query("SELECT * FROM suggestions WHERE botId = :botId ORDER BY createdAt DESC LIMIT 100")
    fun observeSuggestions(botId: Long): Flow<List<SuggestionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSuggestion(suggestion: SuggestionEntity): Long

    @Query("DELETE FROM suggestions WHERE id = :id")
    suspend fun deleteSuggestion(id: Long)
}

@Dao
interface PermissionModuleDao {
    @Query("SELECT * FROM permission_profiles WHERE botId = :botId LIMIT 1")
    fun observePermissionProfile(botId: Long): Flow<PermissionProfileEntity?>

    @Query("SELECT * FROM permission_profiles WHERE botId = :botId LIMIT 1")
    suspend fun getPermissionProfile(botId: Long): PermissionProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPermissionProfile(profile: PermissionProfileEntity)

    @Query("SELECT * FROM server_module_configs WHERE botId = :botId")
    fun observeServerModuleConfigs(botId: Long): Flow<List<ServerModuleConfigEntity>>

    @Query("SELECT * FROM server_module_configs WHERE botId = :botId AND guildId = :guildId LIMIT 1")
    suspend fun getServerModuleConfig(botId: Long, guildId: String): ServerModuleConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertServerModuleConfig(config: ServerModuleConfigEntity)
}
