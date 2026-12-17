package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "bot_templates")
data class BotTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val makerName: String,
    val style: String, // GAMING, MUSIC, STUDY, COMMUNITY, FUN, MODERATION, ALL_IN_ONE
    val description: String,
    val avatarPresetId: String = "rex_cyber",
    val prefix: String = "!",
    val commandsCsv: String = "",
    val likesCount: Int = 0,
    val usesCount: Int = 0,
    val isFeatured: Boolean = false,
    val isBuiltIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "economy_accounts",
    primaryKeys = ["botId", "guildId", "userId"],
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId")]
)
data class EconomyAccountEntity(
    val botId: Long,
    val guildId: String,
    val userId: String,
    val username: String = "Member",
    val wallet: Long = 250L,
    val bank: Long = 0L,
    val inventoryJson: String = "[]",
    val lastWorkMs: Long = 0L,
    val lastBegMs: Long = 0L,
    val lastRobMs: Long = 0L
)

@Entity(
    tableName = "afk_statuses",
    primaryKeys = ["botId", "guildId", "userId"],
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId")]
)
data class AfkStatusEntity(
    val botId: Long,
    val guildId: String,
    val userId: String,
    val username: String,
    val reason: String = "AFK",
    val sinceMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bot_reminders",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId"), Index("triggerAtMs")]
)
data class BotReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val guildId: String,
    val channelId: String,
    val userId: String,
    val message: String,
    val triggerAtMs: Long,
    val fired: Boolean = false
)

@Entity(
    tableName = "sticky_messages",
    primaryKeys = ["botId", "channelId"],
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId")]
)
data class StickyMessageEntity(
    val botId: Long,
    val guildId: String,
    val channelId: String,
    val title: String,
    val content: String,
    val lastMessageId: String? = null,
    val enabled: Boolean = true
)

@Entity(tableName = "blocked_targets", indices = [Index(value = ["targetType", "targetId"], unique = true)])
data class BlockedTargetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetType: String, // SERVER or USER
    val targetId: String,
    val reason: String = "Blocked by workspace admin",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mod_reports")
data class ModReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long? = null,
    val reporterName: String,
    val subject: String,
    val details: String,
    val status: String = "OPEN", // OPEN or RESOLVED
    val createdAt: Long = System.currentTimeMillis()
)
