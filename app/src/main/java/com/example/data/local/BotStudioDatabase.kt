package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
        ActivityLogEntity::class
    ],
    version = 1,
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

    companion object {
        private const val DATABASE_NAME = "discord_bot_studio.db"

        @Volatile
        private var INSTANCE: BotStudioDatabase? = null

        fun getInstance(context: Context): BotStudioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BotStudioDatabase::class.java,
                    DATABASE_NAME
                ).build().also { INSTANCE = it }
            }
        }
    }
}
