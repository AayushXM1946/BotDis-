package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 1. Reaction Roles, Button Roles & Select-Menu Role Panels
 */
@Entity(
    tableName = "role_panels",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId"), Index("guildId")]
)
data class RolePanelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val guildId: String = "",
    val channelId: String = "",
    val publishedMessageId: String? = null,
    val panelType: String, // REACTION, BUTTON, SELECT_MENU
    val title: String,
    val description: String = "",
    val colorHex: String = "#5865F2",
    val itemsJson: String = "[]", // List<RolePanelItemSpec>
    val allowMultiple: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 2. Custom Autoresponders (Sapphire & nQN style)
 */
@Entity(
    tableName = "autoresponders",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId")]
)
data class AutoresponderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val guildId: String = "",
    val triggerText: String,
    val matchMode: String = "CONTAINS", // EXACT, CONTAINS, STARTS_WITH, REGEX
    val responseText: String,
    val useEmbed: Boolean = false,
    val embedColorHex: String = "#5865F2",
    val reactionEmoji: String = "",
    val requiredRoleId: String = "",
    val cooldownSeconds: Int = 3,
    val enabled: Boolean = true,
    val triggerCount: Int = 0
)

/**
 * 3. Leveling & XP Configuration + Real Member XP Ledger (ProBot & Sapphire style)
 */
@Entity(
    tableName = "leveling_configs",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)]
)
data class LevelingConfigEntity(
    @PrimaryKey val botId: Long,
    val enabled: Boolean = true,
    val xpPerMessageMin: Int = 15,
    val xpPerMessageMax: Int = 25,
    val xpCooldownSeconds: Int = 45,
    val xpMultiplier: Float = 1.0f,
    val announceLevelUp: Boolean = true,
    val levelUpChannelId: String = "",
    val levelUpMessage: String = "GG {user}! You reached **Level {level}**!",
    val excludedChannelIdsCsv: String = "",
    val excludedRoleIdsCsv: String = "",
    val levelRewardsJson: String = "[]" // List<LevelRewardSpec>
)

@Entity(
    tableName = "member_xp",
    primaryKeys = ["botId", "guildId", "userId"],
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId"), Index("guildId")]
)
data class MemberXpEntity(
    val botId: Long,
    val guildId: String,
    val userId: String,
    val username: String,
    val xp: Long = 0L,
    val level: Int = 0,
    val messageCount: Int = 0,
    val bio: String = "",
    val lastXpGrantMs: Long = 0L
)

/**
 * 4. Granular Server Event Logging Configuration
 */
@Entity(
    tableName = "logging_configs",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)]
)
data class LoggingConfigEntity(
    @PrimaryKey val botId: Long,
    val defaultLogChannelId: String = "",
    val logMessageEdits: Boolean = true,
    val logMessageDeletes: Boolean = true,
    val logMemberJoins: Boolean = true,
    val logMemberLeaves: Boolean = true,
    val logRoleChanges: Boolean = true,
    val logNicknameChanges: Boolean = true,
    val logChannelChanges: Boolean = true,
    val logVoiceActivity: Boolean = true,
    val logModerationActions: Boolean = true,
    val serverRulesText: String = "1. Be respectful.\n2. No spam or unauthorized links.\n3. Follow Discord Community Guidelines."
)

/**
 * 5. Legal Music Bot Configuration, Per-Server Queues & Personal Playlists
 */
@Entity(
    tableName = "music_configs",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)]
)
data class MusicConfigEntity(
    @PrimaryKey val botId: Long,
    val enabled: Boolean = true,
    val defaultVolume: Int = 75,
    val djRoleId: String = "",
    val idleDisconnectMinutes: Int = 5,
    val autoplayEnabled: Boolean = false,
    val defaultFilter: String = "NONE", // NONE, BASSBOOST, NIGHTCORE, VAPORWAVE, LOFI
    val announceNowPlaying: Boolean = true
)

@Entity(
    tableName = "music_playlists",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId")]
)
data class MusicPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val ownerName: String,
    val name: String,
    val tracksJson: String = "[]", // List<MusicTrackSpec>
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 6. Advanced Support Ticket System
 */
@Entity(
    tableName = "ticket_configs",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)]
)
data class TicketConfigEntity(
    @PrimaryKey val botId: Long,
    val enabled: Boolean = true,
    val panelChannelId: String = "",
    val categoryChannelId: String = "",
    val logChannelId: String = "",
    val supportRoleIdsCsv: String = "",
    val panelTitle: String = "Support Ticket Center",
    val panelDescription: String = "Select a category below to open a private ticket with our support team.",
    val categoriesJson: String = "[\"General Support\",\"Bug Report\",\"Billing / Perks\",\"Report Member\"]"
)

@Entity(
    tableName = "tickets",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId"), Index("guildId")]
)
data class TicketEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val guildId: String,
    val channelId: String = "",
    val openerUserId: String,
    val openerUsername: String,
    val category: String,
    val reason: String = "",
    val assignedStaffName: String = "",
    val status: String = "OPEN", // OPEN, CLOSED
    val transcriptText: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val closedAt: Long? = null
)

/**
 * 7. Auditable Giveaway System
 */
@Entity(
    tableName = "giveaways",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId")]
)
data class GiveawayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val guildId: String = "",
    val channelId: String = "",
    val messageId: String? = null,
    val prize: String,
    val winnerCount: Int = 1,
    val durationMinutes: Int = 60,
    val requiredRoleId: String = "",
    val minAccountAgeDays: Int = 0,
    val entrantsJson: String = "[]", // List<String> userIds
    val winnersJson: String = "[]", // List<String> userIds
    val auditSeedHex: String = "",
    val status: String = "ACTIVE", // ACTIVE, ENDED
    val endsAt: Long = System.currentTimeMillis() + 3_600_000L,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 8. Polls & Suggestions Engagement Modules
 */
@Entity(
    tableName = "polls",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId")]
)
data class PollEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val guildId: String = "",
    val channelId: String = "",
    val messageId: String? = null,
    val question: String,
    val optionsJson: String = "[]", // List<String>
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "suggestions",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId")]
)
data class SuggestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val guildId: String = "",
    val channelId: String = "",
    val authorUsername: String,
    val content: String,
    val status: String = "PENDING", // PENDING, APPROVED, DENIED, IMPLEMENTED
    val staffNote: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 9. Advanced Permission System (Admin, Moderator, DJ, Support Staff, Custom Roles, Module & Command Overrides)
 */
@Entity(
    tableName = "permission_profiles",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)]
)
data class PermissionProfileEntity(
    @PrimaryKey val botId: Long,
    val adminRoleIdsCsv: String = "",
    val moderatorRoleIdsCsv: String = "",
    val djRoleIdsCsv: String = "",
    val supportRoleIdsCsv: String = "",
    val customRoleRulesJson: String = "[]" // List<CustomPermissionRuleSpec>
)

/**
 * 10. Per-Server Module Enablement Matrix (independent module toggles per Discord server)
 */
@Entity(
    tableName = "server_module_configs",
    primaryKeys = ["botId", "guildId"],
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId")]
)
data class ServerModuleConfigEntity(
    val botId: Long,
    val guildId: String,
    val enabledModulesJson: String = "{}" // Map<String, Boolean> keyed by StudioModuleKey
)
