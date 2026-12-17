package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.BotActivityType
import com.example.data.model.BotPresenceStatus
import com.example.data.model.CommandResponseType
import com.example.data.model.CommandTriggerType
import com.example.data.model.DiscordPermissionFlag

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val email: String,
    val displayName: String,
    val passwordHash: String,
    val passwordSalt: String,
    val isGuest: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bot_projects",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["ownerUserId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("ownerUserId")]
)
data class BotProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerUserId: Long,
    val name: String,
    val description: String = "",
    val avatarUri: String? = null,
    val bannerUri: String? = null,
    val commandPrefix: String = "!",
    val style: String = "ALL_IN_ONE",
    val embedColorHex: String = "#00FFFF",
    val embedFooterText: String = "Made by ReXTer",
    val rexAvatarId: String = "rex_cyber",
    val aiGeneratedCode: String = "",
    val presenceStatus: String = BotPresenceStatus.ONLINE.apiValue,
    val activityType: Int = BotActivityType.PLAYING.apiCode,
    val activityText: String = "Made with ReXTer",
    val permissionsBitfield: Long = DiscordPermissionFlag.defaultLeastPrivilegeBitfield(),
    val welcomeEnabled: Boolean = false,
    val moderationEnabled: Boolean = false,
    val automationsEnabled: Boolean = true,
    val uptimeAlertEnabled: Boolean = true,
    val wizardStepCompleted: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bot_credentials",
    foreignKeys = [
        ForeignKey(
            entity = BotProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["botId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class BotCredentialEntity(
    @PrimaryKey val botId: Long,
    val applicationId: String,
    val encryptedTokenBase64: String,
    val ivBase64: String,
    val maskedPreview: String,
    val discordBotUserId: String? = null,
    val verifiedUsername: String? = null,
    val verifiedAvatarUrl: String? = null,
    val lastVerifiedAt: Long? = null
)

@Entity(
    tableName = "connected_servers",
    primaryKeys = ["botId", "guildId"],
    foreignKeys = [
        ForeignKey(
            entity = BotProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["botId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("botId")]
)
data class DiscordServerEntity(
    val botId: Long,
    val guildId: String,
    val name: String,
    val iconUrl: String? = null,
    val memberCount: Int = 0,
    val isOwner: Boolean = false,
    val permissionsRaw: String = "0",
    val channelsJson: String = "[]",
    val rolesJson: String = "[]",
    val welcomeModuleEnabled: Boolean = true,
    val moderationModuleEnabled: Boolean = true,
    val automationsModuleEnabled: Boolean = true,
    val prefixOverride: String? = null,
    val lastSyncedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bot_commands",
    foreignKeys = [
        ForeignKey(
            entity = BotProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["botId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("botId"), Index(value = ["botId", "name"], unique = true)]
)
data class BotCommandEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val name: String,
    val description: String,
    val category: String = "General",
    val triggerType: String = CommandTriggerType.SLASH.name,
    val argumentsJson: String = "[]",
    val requiredPermission: String = "EVERYONE",
    val allowedChannelIdsCsv: String = "",
    val allowedRoleIdsCsv: String = "",
    val autoDeleteSeconds: Int = 0,
    val cooldownSeconds: Int = 3,
    val responseType: String = CommandResponseType.TEXT.name,
    val responseBody: String = "",
    val embedTitle: String = "",
    val embedColorHex: String = "#00FFFF",
    val componentsJson: String = "{}",
    val pipelineJson: String = "{}",
    val isBuiltIn: Boolean = false,
    val enabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "automation_workflows",
    foreignKeys = [
        ForeignKey(
            entity = BotProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["botId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("botId")]
)
data class AutomationWorkflowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val serverId: String? = null,
    val name: String,
    val triggerType: String,
    val triggerFilterText: String = "",
    val intervalMinutes: Int = 60,
    val actionsJson: String = "[]",
    val enabled: Boolean = true,
    val executionCount: Int = 0,
    val lastExecutedAt: Long? = null
)

@Entity(
    tableName = "welcome_configs",
    foreignKeys = [
        ForeignKey(
            entity = BotProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["botId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class WelcomeConfigEntity(
    @PrimaryKey val botId: Long,
    val channelId: String = "",
    val channelName: String = "",
    val messageTemplate: String = "Welcome {user} to **{server}**! You are member #{memberCount}.",
    val useEmbed: Boolean = true,
    val embedTitle: String = "Welcome Aboard!",
    val embedColorHex: String = "#5865F2",
    val welcomeImageUrl: String = "",
    val autoRoleId: String = "",
    val autoRoleName: String = "",
    val goodbyeEnabled: Boolean = false,
    val goodbyeMessage: String = "{user} has left {server}."
)

@Entity(
    tableName = "moderation_configs",
    foreignKeys = [
        ForeignKey(
            entity = BotProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["botId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ModerationConfigEntity(
    @PrimaryKey val botId: Long,
    val logChannelId: String = "",
    val logChannelName: String = "",
    val antiSpamEnabled: Boolean = false,
    val maxMessagesPerFiveSeconds: Int = 5,
    val antiLinkEnabled: Boolean = false,
    val antiInviteEnabled: Boolean = false,
    val antiRaidEnabled: Boolean = false,
    val raidJoinThresholdPerMinute: Int = 10,
    val wordFilterEnabled: Boolean = false,
    val filteredWordsCsv: String = "",
    val maxMentionsPerMessage: Int = 0, // 0 = disabled, >=2 active
    val antiDuplicateEnabled: Boolean = false,
    val antiCapsEnabled: Boolean = false,
    val capsThresholdPercent: Int = 75,
    val antiEmojiSpamEnabled: Boolean = false,
    val maxEmojisPerMessage: Int = 10,
    val minAccountAgeDays: Int = 0,
    val punishmentAction: String = "DELETE_WARN", // DELETE_WARN, TIMEOUT, KICK, BAN
    val moderatorRoleIdsCsv: String = "",
    val warnThresholdForTimeout: Int = 3
)

@Entity(
    tableName = "moderation_warnings",
    foreignKeys = [
        ForeignKey(
            entity = BotProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["botId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("botId"), Index("guildId")]
)
data class ModerationWarningEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val guildId: String,
    val targetUserId: String,
    val targetUsername: String,
    val moderatorName: String,
    val reason: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "embed_templates",
    foreignKeys = [
        ForeignKey(
            entity = BotProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["botId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("botId")]
)
data class EmbedTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val templateName: String,
    val title: String = "",
    val description: String = "",
    val colorHex: String = "#5865F2",
    val authorName: String = "",
    val authorIconUrl: String = "",
    val thumbnailUrl: String = "",
    val imageUrl: String = "",
    val footerText: String = "",
    val showTimestamp: Boolean = true,
    val fieldsJson: String = "[]",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "analytics_events",
    foreignKeys = [
        ForeignKey(
            entity = BotProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["botId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("botId"), Index("timestamp")]
)
data class AnalyticsEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val serverId: String? = null,
    val eventType: String, // COMMAND_EXECUTED, AUTOMATION_FIRED, MODERATION_ACTION, ERROR
    val commandName: String? = null,
    val userIdHash: String? = null,
    val success: Boolean = true,
    val latencyMs: Long = 0,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "activity_logs",
    indices = [Index("botId"), Index("timestamp")]
)
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long? = null,
    val level: String, // INFO, WARN, ERROR, GATEWAY, AUDIT
    val category: String, // AUTH, RUNTIME, COMMAND, AUTOMATION, MODERATION, DISCORD_API, EXPORT
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)
