package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReXTerTemplateDao {
    @Query("SELECT * FROM bot_templates ORDER BY isFeatured DESC, likesCount DESC, usesCount DESC")
    fun observeAllTemplates(): Flow<List<BotTemplateEntity>>

    @Query("SELECT COUNT(*) FROM bot_templates")
    suspend fun countTemplates(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(templates: List<BotTemplateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplate(template: BotTemplateEntity): Long

    @Query("UPDATE bot_templates SET likesCount = likesCount + 1 WHERE id = :id")
    suspend fun incrementLikes(id: Long)

    @Query("UPDATE bot_templates SET usesCount = usesCount + 1 WHERE id = :id")
    suspend fun incrementUses(id: Long)

    @Query("UPDATE bot_templates SET isFeatured = :featured WHERE id = :id")
    suspend fun setFeatured(id: Long, featured: Boolean)

    @Query("DELETE FROM bot_templates WHERE id = :id")
    suspend fun deleteTemplate(id: Long)
}

@Dao
interface EconomyAndUtilityDao {
    @Query("SELECT * FROM economy_accounts WHERE botId = :botId AND guildId = :guildId AND userId = :userId LIMIT 1")
    suspend fun getEconomyAccount(botId: Long, guildId: String, userId: String): EconomyAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEconomyAccount(account: EconomyAccountEntity)

    @Query("SELECT * FROM economy_accounts WHERE botId = :botId ORDER BY (wallet + bank) DESC LIMIT 20")
    fun observeRichList(botId: Long): Flow<List<EconomyAccountEntity>>

    @Query("SELECT * FROM afk_statuses WHERE botId = :botId AND guildId = :guildId AND userId = :userId LIMIT 1")
    suspend fun getAfk(botId: Long, guildId: String, userId: String): AfkStatusEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAfk(afk: AfkStatusEntity)

    @Query("DELETE FROM afk_statuses WHERE botId = :botId AND guildId = :guildId AND userId = :userId")
    suspend fun clearAfk(botId: Long, guildId: String, userId: String)

    @Query("SELECT * FROM bot_reminders WHERE botId = :botId AND fired = 0 AND triggerAtMs <= :nowMs")
    suspend fun getDueReminders(botId: Long, nowMs: Long): List<BotReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: BotReminderEntity): Long

    @Query("UPDATE bot_reminders SET fired = 1 WHERE id = :id")
    suspend fun markReminderFired(id: Long)

    @Query("SELECT * FROM sticky_messages WHERE botId = :botId AND channelId = :channelId AND enabled = 1 LIMIT 1")
    suspend fun getStickyMessage(botId: Long, channelId: String): StickyMessageEntity?

    @Query("SELECT * FROM sticky_messages WHERE botId = :botId")
    fun observeStickyMessages(botId: Long): Flow<List<StickyMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStickyMessage(sticky: StickyMessageEntity)

    @Query("DELETE FROM sticky_messages WHERE botId = :botId AND channelId = :channelId")
    suspend fun deleteStickyMessage(botId: Long, channelId: String)
}

@Dao
interface AdminModerationDao {
    @Query("SELECT * FROM blocked_targets ORDER BY createdAt DESC")
    fun observeBlockedTargets(): Flow<List<BlockedTargetEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM blocked_targets WHERE targetType = :type AND targetId = :targetId)")
    suspend fun isBlocked(type: String, targetId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun blockTarget(target: BlockedTargetEntity): Long

    @Query("DELETE FROM blocked_targets WHERE id = :id")
    suspend fun unblockTarget(id: Long)

    @Query("SELECT * FROM mod_reports ORDER BY createdAt DESC")
    fun observeReports(): Flow<List<ModReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: ModReportEntity): Long

    @Query("UPDATE mod_reports SET status = :status WHERE id = :id")
    suspend fun updateReportStatus(id: Long, status: String)

    @Query("DELETE FROM users WHERE id = :userId")
    suspend fun deleteUserById(userId: Long)
}
