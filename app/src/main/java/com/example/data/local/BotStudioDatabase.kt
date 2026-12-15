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
        ServerModuleConfigEntity::class
    ],
    version = 2,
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

        @Volatile
        private var INSTANCE: BotStudioDatabase? = null

        fun getInstance(context: Context): BotStudioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BotStudioDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
