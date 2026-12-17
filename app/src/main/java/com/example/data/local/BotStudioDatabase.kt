package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserEntity::class,
        BotProjectEntity::class,
        BotCredentialEntity::class,
        DiscordServerEntity::class,
        BotCommandEntity::class,
        AutomationWorkflowEntity::class,
        WelcomeConfigEntity::class,
        ModerationConfigEntity::class,
        ModerationWarningEntity::class,
        EmbedTemplateEntity::class,
        AnalyticsEventEntity::class,
        ActivityLogEntity::class,
        RolePanelEntity::class,
        AutoresponderEntity::class,
        LevelingConfigEntity::class,
        MemberXpEntity::class,
        LoggingConfigEntity::class,
        MusicConfigEntity::class,
        MusicPlaylistEntity::class,
        TicketConfigEntity::class,
        TicketEntity::class,
        GiveawayEntity::class,
        PollEntity::class,
        SuggestionEntity::class,
        PermissionProfileEntity::class,
        ServerModuleConfigEntity::class,
        TempBanEntity::class,
        RewardProgressEntity::class,
        ConfigBackupEntity::class,
        HostingPlanEntity::class,
        VipSubscriptionEntity::class,
        CloudDeploymentEntity::class,
        StudioApiKeyEntity::class,
        BotTemplateEntity::class,
        EconomyAccountEntity::class,
        AfkStatusEntity::class,
        BotReminderEntity::class,
        StickyMessageEntity::class,
        BlockedTargetEntity::class,
        ModReportEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class BotStudioDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun botProjectDao(): BotProjectDao
    abstract fun botCredentialDao(): BotCredentialDao
    abstract fun discordServerDao(): DiscordServerDao
    abstract fun botCommandDao(): BotCommandDao
    abstract fun automationDao(): AutomationDao
    abstract fun welcomeModerationDao(): WelcomeModerationDao
    abstract fun embedTemplateDao(): EmbedTemplateDao
    abstract fun analyticsDao(): AnalyticsDao
    abstract fun rolePanelDao(): RolePanelDao
    abstract fun autoresponderDao(): AutoresponderDao
    abstract fun levelingDao(): LevelingDao
    abstract fun loggingDao(): LoggingDao
    abstract fun musicDao(): MusicDao
    abstract fun ticketDao(): TicketDao
    abstract fun engagementDao(): EngagementDao
    abstract fun permissionModuleDao(): PermissionModuleDao
    abstract fun tempBanDao(): TempBanDao
    abstract fun rewardProgressDao(): RewardProgressDao
    abstract fun configBackupDao(): ConfigBackupDao
    abstract fun hostingAndVipDao(): HostingAndVipDao
    abstract fun studioApiKeyDao(): StudioApiKeyDao
    abstract fun rexterTemplateDao(): ReXTerTemplateDao
    abstract fun economyAndUtilityDao(): EconomyAndUtilityDao
    abstract fun adminModerationDao(): AdminModerationDao

    companion object {
        private const val DATABASE_NAME = "discord_bot_studio.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bot_commands ADD COLUMN pipelineJson TEXT NOT NULL DEFAULT '{}'")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS role_panels (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        channelId TEXT NOT NULL,
                        publishedMessageId TEXT,
                        panelType TEXT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        colorHex TEXT NOT NULL,
                        itemsJson TEXT NOT NULL,
                        allowMultiple INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_role_panels_botId ON role_panels(botId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_role_panels_guildId ON role_panels(guildId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS autoresponders (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        triggerText TEXT NOT NULL,
                        matchMode TEXT NOT NULL,
                        responseText TEXT NOT NULL,
                        useEmbed INTEGER NOT NULL,
                        embedColorHex TEXT NOT NULL,
                        reactionEmoji TEXT NOT NULL,
                        requiredRoleId TEXT NOT NULL,
                        cooldownSeconds INTEGER NOT NULL,
                        enabled INTEGER NOT NULL,
                        triggerCount INTEGER NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_autoresponders_botId ON autoresponders(botId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS leveling_configs (
                        botId INTEGER PRIMARY KEY NOT NULL,
                        enabled INTEGER NOT NULL,
                        xpPerMessageMin INTEGER NOT NULL,
                        xpPerMessageMax INTEGER NOT NULL,
                        xpCooldownSeconds INTEGER NOT NULL,
                        xpMultiplier REAL NOT NULL,
                        announceLevelUp INTEGER NOT NULL,
                        levelUpChannelId TEXT NOT NULL,
                        levelUpMessage TEXT NOT NULL,
                        excludedChannelIdsCsv TEXT NOT NULL,
                        excludedRoleIdsCsv TEXT NOT NULL,
                        levelRewardsJson TEXT NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS member_xp (
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        userId TEXT NOT NULL,
                        username TEXT NOT NULL,
                        xp INTEGER NOT NULL,
                        level INTEGER NOT NULL,
                        messageCount INTEGER NOT NULL,
                        bio TEXT NOT NULL,
                        lastXpGrantMs INTEGER NOT NULL,
                        PRIMARY KEY(botId, guildId, userId),
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_member_xp_botId ON member_xp(botId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_member_xp_guildId ON member_xp(guildId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS logging_configs (
                        botId INTEGER PRIMARY KEY NOT NULL,
                        defaultLogChannelId TEXT NOT NULL,
                        logMessageEdits INTEGER NOT NULL,
                        logMessageDeletes INTEGER NOT NULL,
                        logMemberJoins INTEGER NOT NULL,
                        logMemberLeaves INTEGER NOT NULL,
                        logRoleChanges INTEGER NOT NULL,
                        logNicknameChanges INTEGER NOT NULL,
                        logChannelChanges INTEGER NOT NULL,
                        logVoiceActivity INTEGER NOT NULL,
                        logModerationActions INTEGER NOT NULL,
                        serverRulesText TEXT NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS music_configs (
                        botId INTEGER PRIMARY KEY NOT NULL,
                        enabled INTEGER NOT NULL,
                        defaultVolume INTEGER NOT NULL,
                        djRoleId TEXT NOT NULL,
                        idleDisconnectMinutes INTEGER NOT NULL,
                        autoplayEnabled INTEGER NOT NULL,
                        defaultFilter TEXT NOT NULL,
                        announceNowPlaying INTEGER NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS music_playlists (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        botId INTEGER NOT NULL,
                        ownerName TEXT NOT NULL,
                        name TEXT NOT NULL,
                        tracksJson TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_music_playlists_botId ON music_playlists(botId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS ticket_configs (
                        botId INTEGER PRIMARY KEY NOT NULL,
                        enabled INTEGER NOT NULL,
                        panelChannelId TEXT NOT NULL,
                        categoryChannelId TEXT NOT NULL,
                        logChannelId TEXT NOT NULL,
                        supportRoleIdsCsv TEXT NOT NULL,
                        panelTitle TEXT NOT NULL,
                        panelDescription TEXT NOT NULL,
                        categoriesJson TEXT NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS tickets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        channelId TEXT NOT NULL,
                        openerUserId TEXT NOT NULL,
                        openerUsername TEXT NOT NULL,
                        category TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        assignedStaffName TEXT NOT NULL,
                        status TEXT NOT NULL,
                        transcriptText TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        closedAt INTEGER,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tickets_botId ON tickets(botId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tickets_guildId ON tickets(guildId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS giveaways (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        channelId TEXT NOT NULL,
                        messageId TEXT,
                        prize TEXT NOT NULL,
                        winnerCount INTEGER NOT NULL,
                        durationMinutes INTEGER NOT NULL,
                        requiredRoleId TEXT NOT NULL,
                        minAccountAgeDays INTEGER NOT NULL,
                        entrantsJson TEXT NOT NULL,
                        winnersJson TEXT NOT NULL,
                        auditSeedHex TEXT NOT NULL,
                        status TEXT NOT NULL,
                        endsAt INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_giveaways_botId ON giveaways(botId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS polls (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        channelId TEXT NOT NULL,
                        messageId TEXT,
                        question TEXT NOT NULL,
                        optionsJson TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_polls_botId ON polls(botId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS suggestions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        channelId TEXT NOT NULL,
                        authorUsername TEXT NOT NULL,
                        content TEXT NOT NULL,
                        status TEXT NOT NULL,
                        staffNote TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_suggestions_botId ON suggestions(botId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS permission_profiles (
                        botId INTEGER PRIMARY KEY NOT NULL,
                        adminRoleIdsCsv TEXT NOT NULL,
                        moderatorRoleIdsCsv TEXT NOT NULL,
                        djRoleIdsCsv TEXT NOT NULL,
                        supportRoleIdsCsv TEXT NOT NULL,
                        customRoleRulesJson TEXT NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS server_module_configs (
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        enabledModulesJson TEXT NOT NULL,
                        PRIMARY KEY(botId, guildId),
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_server_module_configs_botId ON server_module_configs(botId)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bot_projects ADD COLUMN bannerUri TEXT")
                db.execSQL("ALTER TABLE bot_projects ADD COLUMN uptimeAlertEnabled INTEGER NOT NULL DEFAULT 1")

                db.execSQL("ALTER TABLE moderation_configs ADD COLUMN antiInviteEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE moderation_configs ADD COLUMN maxMentionsPerMessage INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE moderation_configs ADD COLUMN antiDuplicateEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE moderation_configs ADD COLUMN antiCapsEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE moderation_configs ADD COLUMN capsThresholdPercent INTEGER NOT NULL DEFAULT 75")
                db.execSQL("ALTER TABLE moderation_configs ADD COLUMN antiEmojiSpamEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE moderation_configs ADD COLUMN maxEmojisPerMessage INTEGER NOT NULL DEFAULT 10")
                db.execSQL("ALTER TABLE moderation_configs ADD COLUMN minAccountAgeDays INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE moderation_configs ADD COLUMN punishmentAction TEXT NOT NULL DEFAULT 'DELETE_WARN'")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS temp_bans (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        targetUserId TEXT NOT NULL,
                        targetUsername TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        expiresAt INTEGER NOT NULL,
                        unbanned INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_temp_bans_botId ON temp_bans(botId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_temp_bans_expiresAt ON temp_bans(expiresAt)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS reward_progress (
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        userId TEXT NOT NULL,
                        username TEXT NOT NULL,
                        coins INTEGER NOT NULL,
                        streakDays INTEGER NOT NULL,
                        lastDailyClaimMs INTEGER NOT NULL,
                        lastWeeklyClaimMs INTEGER NOT NULL,
                        badgesCsv TEXT NOT NULL,
                        PRIMARY KEY(botId, guildId, userId),
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_reward_progress_botId ON reward_progress(botId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS config_backups (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        botId INTEGER NOT NULL,
                        reason TEXT NOT NULL,
                        snapshotJson TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_config_backups_botId ON config_backups(botId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_config_backups_createdAt ON config_backups(createdAt)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS hosting_plans (
                        tierCode TEXT PRIMARY KEY NOT NULL,
                        displayName TEXT NOT NULL,
                        monthlyPriceUsd REAL NOT NULL,
                        maxBots INTEGER NOT NULL,
                        cpuMillis INTEGER NOT NULL,
                        ramMb INTEGER NOT NULL,
                        storageMb INTEGER NOT NULL,
                        networkBandwidthMb INTEGER NOT NULL,
                        apiDailyLimit INTEGER NOT NULL,
                        cloud24x7Included INTEGER NOT NULL,
                        customBrandingIncluded INTEGER NOT NULL,
                        prioritySupport INTEGER NOT NULL
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS vip_subscriptions (
                        ownerUserId INTEGER PRIMARY KEY NOT NULL,
                        planTier TEXT NOT NULL,
                        status TEXT NOT NULL,
                        expiresAt INTEGER,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(ownerUserId) REFERENCES users(id) ON DELETE CASCADE
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS cloud_deployments (
                        botId INTEGER PRIMARY KEY NOT NULL,
                        hostingEndpointUrl TEXT NOT NULL,
                        encryptedApiSecretBase64 TEXT NOT NULL,
                        apiSecretIvBase64 TEXT NOT NULL,
                        maskedApiSecret TEXT NOT NULL,
                        remoteDeploymentId TEXT NOT NULL,
                        region TEXT NOT NULL,
                        planTier TEXT NOT NULL,
                        status TEXT NOT NULL,
                        cpuUsagePercent REAL NOT NULL,
                        ramUsageMb INTEGER NOT NULL,
                        storageUsageMb INTEGER NOT NULL,
                        networkUsageMb INTEGER NOT NULL,
                        autoRecoveryEnabled INTEGER NOT NULL,
                        maxRestartsPerHour INTEGER NOT NULL,
                        restartCount INTEGER NOT NULL,
                        lastRestartAt INTEGER,
                        restartHistoryJson TEXT NOT NULL,
                        healthCheckUrl TEXT NOT NULL,
                        envVarsJson TEXT NOT NULL,
                        lastError TEXT,
                        lastSyncedAt INTEGER,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS studio_api_keys (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        ownerUserId INTEGER NOT NULL,
                        label TEXT NOT NULL,
                        keyPrefix TEXT NOT NULL,
                        keyHashSha256 TEXT NOT NULL,
                        scopesCsv TEXT NOT NULL,
                        hourlyLimit INTEGER NOT NULL,
                        usedThisHour INTEGER NOT NULL,
                        windowStartMs INTEGER NOT NULL,
                        revoked INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(ownerUserId) REFERENCES users(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_studio_api_keys_ownerUserId ON studio_api_keys(ownerUserId)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_studio_api_keys_keyHashSha256 ON studio_api_keys(keyHashSha256)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN isGuest INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE bot_projects ADD COLUMN style TEXT NOT NULL DEFAULT 'ALL_IN_ONE'")
                db.execSQL("ALTER TABLE bot_projects ADD COLUMN embedColorHex TEXT NOT NULL DEFAULT '#00FFFF'")
                db.execSQL("ALTER TABLE bot_projects ADD COLUMN embedFooterText TEXT NOT NULL DEFAULT 'Made by ReXTer'")
                db.execSQL("ALTER TABLE bot_projects ADD COLUMN rexAvatarId TEXT NOT NULL DEFAULT 'rex_cyber'")
                db.execSQL("ALTER TABLE bot_projects ADD COLUMN aiGeneratedCode TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE bot_commands ADD COLUMN category TEXT NOT NULL DEFAULT 'General'")
                db.execSQL("ALTER TABLE bot_commands ADD COLUMN allowedChannelIdsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bot_commands ADD COLUMN allowedRoleIdsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE bot_commands ADD COLUMN autoDeleteSeconds INTEGER NOT NULL DEFAULT 0")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS bot_templates (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        makerName TEXT NOT NULL,
                        style TEXT NOT NULL,
                        description TEXT NOT NULL,
                        avatarPresetId TEXT NOT NULL,
                        prefix TEXT NOT NULL,
                        commandsCsv TEXT NOT NULL,
                        likesCount INTEGER NOT NULL,
                        usesCount INTEGER NOT NULL,
                        isFeatured INTEGER NOT NULL,
                        isBuiltIn INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                """.trimIndent())

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS economy_accounts (
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        userId TEXT NOT NULL,
                        username TEXT NOT NULL,
                        wallet INTEGER NOT NULL,
                        bank INTEGER NOT NULL,
                        inventoryJson TEXT NOT NULL,
                        lastWorkMs INTEGER NOT NULL,
                        lastBegMs INTEGER NOT NULL,
                        lastRobMs INTEGER NOT NULL,
                        PRIMARY KEY(botId, guildId, userId),
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_economy_accounts_botId ON economy_accounts(botId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS afk_statuses (
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        userId TEXT NOT NULL,
                        username TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        sinceMs INTEGER NOT NULL,
                        PRIMARY KEY(botId, guildId, userId),
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_afk_statuses_botId ON afk_statuses(botId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS bot_reminders (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        channelId TEXT NOT NULL,
                        userId TEXT NOT NULL,
                        message TEXT NOT NULL,
                        triggerAtMs INTEGER NOT NULL,
                        fired INTEGER NOT NULL,
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bot_reminders_botId ON bot_reminders(botId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bot_reminders_triggerAtMs ON bot_reminders(triggerAtMs)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS sticky_messages (
                        botId INTEGER NOT NULL,
                        guildId TEXT NOT NULL,
                        channelId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        content TEXT NOT NULL,
                        lastMessageId TEXT,
                        enabled INTEGER NOT NULL,
                        PRIMARY KEY(botId, channelId),
                        FOREIGN KEY(botId) REFERENCES bot_projects(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sticky_messages_botId ON sticky_messages(botId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS blocked_targets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        targetType TEXT NOT NULL,
                        targetId TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_blocked_targets_targetType_targetId ON blocked_targets(targetType, targetId)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS mod_reports (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        botId INTEGER,
                        reporterName TEXT NOT NULL,
                        subject TEXT NOT NULL,
                        details TEXT NOT NULL,
                        status TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }

        @Volatile
        private var INSTANCE: BotStudioDatabase? = null

        fun getInstance(context: Context): BotStudioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BotStudioDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
