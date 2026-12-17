package com.example.data.repository

import com.example.data.local.ActivityLogEntity
import com.example.data.local.AnalyticsEventEntity
import com.example.data.local.AutomationWorkflowEntity
import com.example.data.local.BotCommandEntity
import com.example.data.local.BotCredentialEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.BotStudioDatabase
import com.example.data.local.CommandUsageCount
import com.example.data.local.DiscordServerEntity
import com.example.data.local.EmbedTemplateEntity
import com.example.data.local.ModerationConfigEntity
import com.example.data.local.ModerationWarningEntity
import com.example.data.local.WelcomeConfigEntity
import com.example.data.model.BuiltInCommandsCatalog
import com.example.data.model.DiscordPermissionFlag
import com.example.data.model.StudioJson
import com.example.security.EncryptedTokenVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class BotStudioRepository(
    private val db: BotStudioDatabase,
    private val vault: EncryptedTokenVault
) {
    fun observeBots(ownerUserId: Long): Flow<List<BotProjectEntity>> =
        db.botProjectDao().observeByOwner(ownerUserId)

    fun observeBot(botId: Long): Flow<BotProjectEntity?> =
        db.botProjectDao().observeById(botId)

    suspend fun getBot(botId: Long): BotProjectEntity? =
        db.botProjectDao().getById(botId)

    fun observeAllCredentials(): Flow<List<BotCredentialEntity>> =
        db.botCredentialDao().observeAll()

    fun observeCredential(botId: Long): Flow<BotCredentialEntity?> =
        db.botCredentialDao().observeByBotId(botId)

    suspend fun getCredential(botId: Long): BotCredentialEntity? =
        db.botCredentialDao().getByBotId(botId)

    fun observeServers(botId: Long): Flow<List<DiscordServerEntity>> =
        db.discordServerDao().observeByBotId(botId)

    fun observeOwnerServerCount(ownerUserId: Long): Flow<Int> =
        db.discordServerDao().observeTotalServerCount(ownerUserId)

    fun observeCommands(botId: Long): Flow<List<BotCommandEntity>> =
        db.botCommandDao().observeByBotId(botId)

    fun observeAutomations(botId: Long): Flow<List<AutomationWorkflowEntity>> =
        db.automationDao().observeByBotId(botId)

    fun observeWelcome(botId: Long): Flow<WelcomeConfigEntity?> =
        db.welcomeModerationDao().observeWelcome(botId)

    fun observeModeration(botId: Long): Flow<ModerationConfigEntity?> =
        db.welcomeModerationDao().observeModeration(botId)

    fun observeWarnings(botId: Long): Flow<List<ModerationWarningEntity>> =
        db.welcomeModerationDao().observeWarnings(botId)

    fun observeEmbeds(botId: Long): Flow<List<EmbedTemplateEntity>> =
        db.embedTemplateDao().observeByBotId(botId)

    fun observeCommandExecutions(botId: Long): Flow<Int> =
        db.analyticsDao().observeCommandCount(botId)

    fun observeOwnerCommandExecutions(ownerUserId: Long): Flow<Int> =
        db.analyticsDao().observeTotalOwnerCommands(ownerUserId)

    fun observeErrorCount(botId: Long): Flow<Int> =
        db.analyticsDao().observeErrorCount(botId)

    fun observeActiveUserCount(botId: Long): Flow<Int> =
        db.analyticsDao().observeActiveUserCount(botId)

    fun observeTopCommands(botId: Long): Flow<List<CommandUsageCount>> =
        db.analyticsDao().observeTopCommands(botId)

    fun observeRecentAnalytics(botId: Long): Flow<List<AnalyticsEventEntity>> =
        db.analyticsDao().observeRecentEvents(botId)

    fun observeLogsForBot(botId: Long): Flow<List<ActivityLogEntity>> =
        db.analyticsDao().observeLogsForBot(botId)

    fun observeRecentGlobalLogs(): Flow<List<ActivityLogEntity>> =
        db.analyticsDao().observeRecentGlobalLogs()

    suspend fun createBotProject(
        ownerUserId: Long,
        name: String,
        description: String,
        prefix: String,
        style: String = "ALL_IN_ONE",
        rexAvatarId: String = "rex_cyber",
        templateCommandsCsv: String? = null
    ): Long = withContext(Dispatchers.IO) {
        val stylePreset = com.example.data.model.ReXTerPresets.botStyles.firstOrNull { it.key == style }
        val resolvedPrefix = prefix.trim().ifEmpty { stylePreset?.defaultPrefix ?: "!" }
        val embedColor = stylePreset?.embedColorHex ?: "#00FFFF"
        val botId = db.botProjectDao().insert(
            BotProjectEntity(
                ownerUserId = ownerUserId,
                name = name.trim(),
                description = description.trim(),
                commandPrefix = resolvedPrefix,
                style = stylePreset?.key ?: "ALL_IN_ONE",
                embedColorHex = embedColor,
                embedFooterText = "Made by ReXTer",
                rexAvatarId = rexAvatarId,
                avatarUri = "${com.example.data.model.ReXTerPresets.AVATAR_URI_PREFIX}$rexAvatarId",
                presenceStatus = com.example.data.model.BotPresenceStatus.ONLINE.apiValue,
                activityText = "Playing ReXTer • ${stylePreset?.label ?: "All-in-One"}",
                permissionsBitfield = DiscordPermissionFlag.defaultLeastPrivilegeBitfield(),
                welcomeEnabled = stylePreset?.welcomeEnabled ?: false,
                moderationEnabled = stylePreset?.moderationEnabled ?: false,
                wizardStepCompleted = 1
            )
        )
        val explicitFilter = templateCommandsCsv
            ?.split(",")
            ?.map { it.trim().lowercase() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
        val styleFilter = stylePreset?.starterCommands?.takeIf { it.isNotEmpty() }?.toSet()

        val builtInEntities = com.example.data.model.ReXTerCommandsCatalog.allWithCategory.map { spec ->
            val bp = spec.blueprint
            val isEnabled = when {
                explicitFilter != null -> bp.name.lowercase() in explicitFilter || bp.name in listOf("ping", "help")
                styleFilter != null -> bp.name.lowercase() in styleFilter || bp.name in listOf("ping", "help")
                else -> true
            }
            BotCommandEntity(
                botId = botId,
                name = bp.name,
                description = bp.description,
                category = spec.category,
                triggerType = bp.triggerType.name,
                argumentsJson = StudioJson.encodeArgs(bp.arguments),
                requiredPermission = bp.requiredPermission,
                cooldownSeconds = bp.cooldownSeconds,
                responseType = bp.responseType.name,
                responseBody = bp.responseTemplate,
                embedTitle = "/${bp.name}",
                embedColorHex = embedColor,
                isBuiltIn = true,
                enabled = isEnabled
            )
        }
        db.botCommandDao().insertAll(builtInEntities)
        db.welcomeModerationDao().upsertWelcome(WelcomeConfigEntity(botId = botId, embedColorHex = embedColor))
        db.welcomeModerationDao().upsertModeration(ModerationConfigEntity(botId = botId))
        logActivity(botId, "AUDIT", "RUNTIME", "Created ReXTer project '${name.trim()}' (${stylePreset?.label ?: style}) with ${builtInEntities.size} categorized commands")
        botId
    }

    suspend fun updateBot(bot: BotProjectEntity) = withContext(Dispatchers.IO) {
        db.botProjectDao().update(bot.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteBot(botId: Long) = withContext(Dispatchers.IO) {
        val existing = db.botProjectDao().getById(botId)
        db.botProjectDao().deleteById(botId)
        logActivity(null, "AUDIT", "RUNTIME", "Deleted bot project '${existing?.name ?: botId}'")
    }

    /**
     * Encrypts the raw Discord bot token using Android Keystore AES-256-GCM before storing in Room.
     */
    suspend fun saveEncryptedCredential(
        botId: Long,
        applicationId: String,
        rawBotToken: String,
        discordBotUserId: String?,
        verifiedUsername: String?,
        verifiedAvatarUrl: String?
    ): BotCredentialEntity = withContext(Dispatchers.IO) {
        val encrypted = vault.encrypt(rawBotToken)
        val entity = BotCredentialEntity(
            botId = botId,
            applicationId = applicationId.trim(),
            encryptedTokenBase64 = encrypted.ciphertextBase64,
            ivBase64 = encrypted.ivBase64,
            maskedPreview = encrypted.maskedPreview,
            discordBotUserId = discordBotUserId,
            verifiedUsername = verifiedUsername,
            verifiedAvatarUrl = verifiedAvatarUrl,
            lastVerifiedAt = if (verifiedUsername != null) System.currentTimeMillis() else null
        )
        db.botCredentialDao().upsert(entity)
        logActivity(
            botId,
            "AUDIT",
            "DISCORD_API",
            "Stored Keystore-encrypted bot token (${encrypted.maskedPreview}) for app ${entity.applicationId}"
        )
        entity
    }

    /**
     * Decrypts the stored Discord bot token strictly in memory for live Discord API / Gateway calls.
     */
    suspend fun decryptBotToken(botId: Long): String? = withContext(Dispatchers.IO) {
        val cred = db.botCredentialDao().getByBotId(botId) ?: return@withContext null
        runCatching { vault.decrypt(cred.encryptedTokenBase64, cred.ivBase64) }.getOrNull()
    }

    suspend fun removeCredential(botId: Long) = withContext(Dispatchers.IO) {
        db.botCredentialDao().deleteByBotId(botId)
        db.discordServerDao().deleteAllForBot(botId)
        logActivity(botId, "AUDIT", "DISCORD_API", "Revoked stored bot token and cleared cached servers")
    }

    suspend fun upsertCommand(command: BotCommandEntity): Long = withContext(Dispatchers.IO) {
        val resolved = if (command.id == 0L) {
            val existing = db.botCommandDao().getAllByBotId(command.botId)
                .firstOrNull { it.name.equals(command.name, ignoreCase = true) }
            if (existing != null) command.copy(id = existing.id, isBuiltIn = existing.isBuiltIn) else command
        } else {
            command
        }
        val id = db.botCommandDao().upsert(resolved.copy(updatedAt = System.currentTimeMillis()))
        logActivity(resolved.botId, "INFO", "COMMAND", "Saved command /${resolved.name}")
        id
    }

    suspend fun deleteCommand(botId: Long, commandId: Long, name: String) = withContext(Dispatchers.IO) {
        db.botCommandDao().deleteById(commandId)
        logActivity(botId, "AUDIT", "COMMAND", "Deleted command /$name")
    }

    suspend fun getEnabledCommands(botId: Long): List<BotCommandEntity> =
        db.botCommandDao().getEnabledByBotId(botId)

    suspend fun getAllCommands(botId: Long): List<BotCommandEntity> =
        db.botCommandDao().getAllByBotId(botId)

    suspend fun upsertAutomation(workflow: AutomationWorkflowEntity): Long = withContext(Dispatchers.IO) {
        val id = db.automationDao().upsert(workflow)
        logActivity(workflow.botId, "INFO", "AUTOMATION", "Saved automation '${workflow.name}'")
        id
    }

    suspend fun deleteAutomation(botId: Long, id: Long, name: String) = withContext(Dispatchers.IO) {
        db.automationDao().deleteById(id)
        logActivity(botId, "AUDIT", "AUTOMATION", "Deleted automation '$name'")
    }

    suspend fun getEnabledAutomations(botId: Long): List<AutomationWorkflowEntity> =
        db.automationDao().getEnabledByBotId(botId)

    suspend fun recordAutomationRun(id: Long) = withContext(Dispatchers.IO) {
        db.automationDao().incrementExecution(id, System.currentTimeMillis())
    }

    suspend fun saveWelcomeConfig(config: WelcomeConfigEntity) = withContext(Dispatchers.IO) {
        db.welcomeModerationDao().upsertWelcome(config)
        logActivity(config.botId, "INFO", "AUTOMATION", "Updated Welcome configuration")
    }

    suspend fun getWelcomeConfig(botId: Long): WelcomeConfigEntity? =
        db.welcomeModerationDao().getWelcome(botId)

    suspend fun saveModerationConfig(config: ModerationConfigEntity) = withContext(Dispatchers.IO) {
        db.welcomeModerationDao().upsertModeration(config)
        logActivity(config.botId, "INFO", "MODERATION", "Updated Moderation shield configuration")
    }

    suspend fun getModerationConfig(botId: Long): ModerationConfigEntity? =
        db.welcomeModerationDao().getModeration(botId)

    suspend fun addWarning(warning: ModerationWarningEntity): Int = withContext(Dispatchers.IO) {
        db.welcomeModerationDao().insertWarning(warning)
        logActivity(
            warning.botId,
            "WARN",
            "MODERATION",
            "Issued warning to ${warning.targetUsername}: ${warning.reason}"
        )
        db.welcomeModerationDao().countWarningsForUser(warning.botId, warning.guildId, warning.targetUserId)
    }

    suspend fun deleteWarning(warningId: Long) = withContext(Dispatchers.IO) {
        db.welcomeModerationDao().deleteWarning(warningId)
    }

    suspend fun saveEmbedTemplate(template: EmbedTemplateEntity): Long = withContext(Dispatchers.IO) {
        val id = db.embedTemplateDao().upsert(template.copy(updatedAt = System.currentTimeMillis()))
        logActivity(template.botId, "INFO", "DISCORD_API", "Saved embed template '${template.templateName}'")
        id
    }

    suspend fun deleteEmbedTemplate(id: Long) = withContext(Dispatchers.IO) {
        db.embedTemplateDao().deleteById(id)
    }

    suspend fun getEmbedTemplates(botId: Long): List<EmbedTemplateEntity> =
        db.embedTemplateDao().getByBotId(botId)

    suspend fun syncServersSnapshot(botId: Long, servers: List<DiscordServerEntity>) =
        withContext(Dispatchers.IO) {
            if (servers.isEmpty()) {
                db.discordServerDao().deleteAllForBot(botId)
            } else {
                db.discordServerDao().upsertAll(servers)
                db.discordServerDao().deleteRemovedGuilds(botId, servers.map { it.guildId })
            }
        }

    suspend fun updateServer(server: DiscordServerEntity) = withContext(Dispatchers.IO) {
        db.discordServerDao().upsert(server)
    }

    suspend fun getServer(botId: Long, guildId: String): DiscordServerEntity? =
        db.discordServerDao().getOne(botId, guildId)

    suspend fun getServers(botId: Long): List<DiscordServerEntity> =
        db.discordServerDao().getByBotId(botId)

    suspend fun recordAnalytics(event: AnalyticsEventEntity) = withContext(Dispatchers.IO) {
        db.analyticsDao().recordEvent(event)
    }

    suspend fun logActivity(botId: Long?, level: String, category: String, message: String) =
        withContext(Dispatchers.IO) {
            db.analyticsDao().insertLog(
                ActivityLogEntity(
                    botId = botId,
                    level = level,
                    category = category,
                    message = message
                )
            )
        }

    suspend fun clearBotLogs(botId: Long) = withContext(Dispatchers.IO) {
        db.analyticsDao().clearLogsForBot(botId)
    }
}
