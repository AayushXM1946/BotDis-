package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class CommandUsageCount(
    val commandName: String,
    val count: Int
)

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE lower(email) = lower(:email) LIMIT 1")
    suspend fun findByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<UserEntity?>

    @Query("SELECT COUNT(*) FROM users")
    suspend fun countUsers(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity): Long
}

@Dao
interface BotProjectDao {
    @Query("SELECT * FROM bot_projects WHERE ownerUserId = :userId ORDER BY updatedAt DESC")
    fun observeByOwner(userId: Long): Flow<List<BotProjectEntity>>

    @Query("SELECT * FROM bot_projects WHERE ownerUserId = :userId ORDER BY updatedAt DESC")
    suspend fun getByOwnerSnapshot(userId: Long): List<BotProjectEntity>

    @Query("SELECT * FROM bot_projects WHERE id = :botId LIMIT 1")
    fun observeById(botId: Long): Flow<BotProjectEntity?>

    @Query("SELECT * FROM bot_projects WHERE id = :botId LIMIT 1")
    suspend fun getById(botId: Long): BotProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bot: BotProjectEntity): Long

    @Update
    suspend fun update(bot: BotProjectEntity)

    @Query("DELETE FROM bot_projects WHERE id = :botId")
    suspend fun deleteById(botId: Long)
}

@Dao
interface BotCredentialDao {
    @Query("SELECT * FROM bot_credentials WHERE botId = :botId LIMIT 1")
    fun observeByBotId(botId: Long): Flow<BotCredentialEntity?>

    @Query("SELECT * FROM bot_credentials WHERE botId = :botId LIMIT 1")
    suspend fun getByBotId(botId: Long): BotCredentialEntity?

    @Query("SELECT * FROM bot_credentials")
    fun observeAll(): Flow<List<BotCredentialEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(credential: BotCredentialEntity)

    @Query("DELETE FROM bot_credentials WHERE botId = :botId")
    suspend fun deleteByBotId(botId: Long)
}

@Dao
interface DiscordServerDao {
    @Query("SELECT * FROM connected_servers WHERE botId = :botId ORDER BY name ASC")
    fun observeByBotId(botId: Long): Flow<List<DiscordServerEntity>>

    @Query("SELECT * FROM connected_servers WHERE botId = :botId")
    suspend fun getByBotId(botId: Long): List<DiscordServerEntity>

    @Query("SELECT * FROM connected_servers WHERE botId = :botId AND guildId = :guildId LIMIT 1")
    suspend fun getOne(botId: Long, guildId: String): DiscordServerEntity?

    @Query("SELECT COUNT(*) FROM connected_servers WHERE botId IN (SELECT id FROM bot_projects WHERE ownerUserId = :ownerUserId)")
    fun observeTotalServerCount(ownerUserId: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(servers: List<DiscordServerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(server: DiscordServerEntity)

    @Query("DELETE FROM connected_servers WHERE botId = :botId AND guildId NOT IN (:activeGuildIds)")
    suspend fun deleteRemovedGuilds(botId: Long, activeGuildIds: List<String>)

    @Query("DELETE FROM connected_servers WHERE botId = :botId")
    suspend fun deleteAllForBot(botId: Long)
}

@Dao
interface BotCommandDao {
    @Query("SELECT * FROM bot_commands WHERE botId = :botId ORDER BY isBuiltIn DESC, name ASC")
    fun observeByBotId(botId: Long): Flow<List<BotCommandEntity>>

    @Query("SELECT * FROM bot_commands WHERE botId = :botId AND enabled = 1")
    suspend fun getEnabledByBotId(botId: Long): List<BotCommandEntity>

    @Query("SELECT * FROM bot_commands WHERE botId = :botId")
    suspend fun getAllByBotId(botId: Long): List<BotCommandEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(commands: List<BotCommandEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(command: BotCommandEntity): Long

    @Query("DELETE FROM bot_commands WHERE id = :commandId")
    suspend fun deleteById(commandId: Long)
}

@Dao
interface AutomationDao {
    @Query("SELECT * FROM automation_workflows WHERE botId = :botId ORDER BY id DESC")
    fun observeByBotId(botId: Long): Flow<List<AutomationWorkflowEntity>>

    @Query("SELECT * FROM automation_workflows WHERE botId = :botId AND enabled = 1")
    suspend fun getEnabledByBotId(botId: Long): List<AutomationWorkflowEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(workflow: AutomationWorkflowEntity): Long

    @Query("UPDATE automation_workflows SET executionCount = executionCount + 1, lastExecutedAt = :timestamp WHERE id = :id")
    suspend fun incrementExecution(id: Long, timestamp: Long)

    @Query("DELETE FROM automation_workflows WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface WelcomeModerationDao {
    @Query("SELECT * FROM welcome_configs WHERE botId = :botId LIMIT 1")
    fun observeWelcome(botId: Long): Flow<WelcomeConfigEntity?>

    @Query("SELECT * FROM welcome_configs WHERE botId = :botId LIMIT 1")
    suspend fun getWelcome(botId: Long): WelcomeConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWelcome(config: WelcomeConfigEntity)

    @Query("SELECT * FROM moderation_configs WHERE botId = :botId LIMIT 1")
    fun observeModeration(botId: Long): Flow<ModerationConfigEntity?>

    @Query("SELECT * FROM moderation_configs WHERE botId = :botId LIMIT 1")
    suspend fun getModeration(botId: Long): ModerationConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModeration(config: ModerationConfigEntity)

    @Query("SELECT * FROM moderation_warnings WHERE botId = :botId ORDER BY createdAt DESC LIMIT 100")
    fun observeWarnings(botId: Long): Flow<List<ModerationWarningEntity>>

    @Query("SELECT COUNT(*) FROM moderation_warnings WHERE botId = :botId AND guildId = :guildId AND targetUserId = :targetUserId")
    suspend fun countWarningsForUser(botId: Long, guildId: String, targetUserId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWarning(warning: ModerationWarningEntity): Long

    @Query("DELETE FROM moderation_warnings WHERE id = :warningId")
    suspend fun deleteWarning(warningId: Long)
}

@Dao
interface EmbedTemplateDao {
    @Query("SELECT * FROM embed_templates WHERE botId = :botId ORDER BY updatedAt DESC")
    fun observeByBotId(botId: Long): Flow<List<EmbedTemplateEntity>>

    @Query("SELECT * FROM embed_templates WHERE botId = :botId ORDER BY updatedAt DESC")
    suspend fun getByBotId(botId: Long): List<EmbedTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(template: EmbedTemplateEntity): Long

    @Query("DELETE FROM embed_templates WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AnalyticsDao {
    @Insert
    suspend fun recordEvent(event: AnalyticsEventEntity)

    @Query("SELECT COUNT(*) FROM analytics_events WHERE botId = :botId AND eventType = 'COMMAND_EXECUTED'")
    fun observeCommandCount(botId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM analytics_events WHERE botId IN (SELECT id FROM bot_projects WHERE ownerUserId = :ownerUserId) AND eventType = 'COMMAND_EXECUTED'")
    fun observeTotalOwnerCommands(ownerUserId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM analytics_events WHERE botId = :botId AND (eventType = 'ERROR' OR success = 0)")
    fun observeErrorCount(botId: Long): Flow<Int>

    @Query("SELECT COUNT(DISTINCT userIdHash) FROM analytics_events WHERE botId = :botId AND userIdHash IS NOT NULL")
    fun observeActiveUserCount(botId: Long): Flow<Int>

    @Query(
        "SELECT commandName AS commandName, COUNT(*) AS count FROM analytics_events " +
            "WHERE botId = :botId AND eventType = 'COMMAND_EXECUTED' AND commandName IS NOT NULL " +
            "GROUP BY commandName ORDER BY count DESC LIMIT 10"
    )
    fun observeTopCommands(botId: Long): Flow<List<CommandUsageCount>>

    @Query("SELECT * FROM analytics_events WHERE botId = :botId ORDER BY timestamp DESC LIMIT 50")
    fun observeRecentEvents(botId: Long): Flow<List<AnalyticsEventEntity>>

    @Insert
    suspend fun insertLog(log: ActivityLogEntity)

    @Query("SELECT * FROM activity_logs WHERE botId = :botId OR botId IS NULL ORDER BY timestamp DESC LIMIT 200")
    fun observeLogsForBot(botId: Long): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeRecentGlobalLogs(): Flow<List<ActivityLogEntity>>

    @Query("DELETE FROM activity_logs WHERE botId = :botId")
    suspend fun clearLogsForBot(botId: Long)
}
