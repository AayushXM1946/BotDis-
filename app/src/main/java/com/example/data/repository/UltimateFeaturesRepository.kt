package com.example.data.repository

import com.example.data.local.ActivityLogEntity
import com.example.data.local.BotStudioDatabase
import com.example.data.local.CloudDeploymentEntity
import com.example.data.local.ConfigBackupEntity
import com.example.data.local.HostingPlanEntity
import com.example.data.local.RewardProgressEntity
import com.example.data.local.StudioApiKeyEntity
import com.example.data.local.TempBanEntity
import com.example.data.local.VipSubscriptionEntity
import com.example.security.EncryptedTokenVault
import com.example.security.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class DailyWeeklyClaimResult(
    val granted: Boolean,
    val coinsEarned: Int,
    val xpEarned: Int,
    val streakDays: Int,
    val newBadges: List<String>,
    val remainingMillis: Long
)

data class GeneratedApiKeyResult(
    val entity: StudioApiKeyEntity,
    val plaintextKeyShownOnce: String
)

class UltimateFeaturesRepository(
    private val db: BotStudioDatabase,
    private val vault: EncryptedTokenVault
) {
    // --- 1. Temp Bans & Automatic Unbans ---
    fun observeTempBans(botId: Long): Flow<List<TempBanEntity>> = db.tempBanDao().observeByBot(botId)

    suspend fun recordTempBan(
        botId: Long,
        guildId: String,
        targetUserId: String,
        targetUsername: String,
        reason: String,
        durationHours: Int
    ): Long = withContext(Dispatchers.IO) {
        val expiresAt = System.currentTimeMillis() + durationHours.coerceIn(1, 720) * 3_600_000L
        db.tempBanDao().insert(
            TempBanEntity(
                botId = botId,
                guildId = guildId,
                targetUserId = targetUserId,
                targetUsername = targetUsername,
                reason = reason,
                expiresAt = expiresAt
            )
        )
    }

    suspend fun getPendingExpiredUnbans(botId: Long): List<TempBanEntity> =
        db.tempBanDao().getExpiredPendingUnbans(botId, System.currentTimeMillis())

    suspend fun markTempBanUnbanned(id: Long) = db.tempBanDao().markUnbanned(id)

    // --- 2. Daily, Weekly Rewards & Achievement Badges ---
    fun observeRewardProgress(botId: Long): Flow<List<RewardProgressEntity>> = db.rewardProgressDao().observeByBot(botId)

    suspend fun claimDaily(
        botId: Long,
        guildId: String,
        userId: String,
        username: String
    ): DailyWeeklyClaimResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cooldownMs = 22 * 3_600_000L // 22-hour daily window
        val current = db.rewardProgressDao().getOne(botId, guildId, userId)
            ?: RewardProgressEntity(botId = botId, guildId = guildId, userId = userId, username = username)
        val elapsed = now - current.lastDailyClaimMs
        if (current.lastDailyClaimMs > 0L && elapsed < cooldownMs) {
            return@withContext DailyWeeklyClaimResult(false, 0, 0, current.streakDays, emptyList(), cooldownMs - elapsed)
        }
        val streakBroken = current.lastDailyClaimMs > 0L && elapsed > 48 * 3_600_000L
        val newStreak = if (streakBroken) 1 else (current.streakDays + 1)
        val coinsEarned = 150 + (newStreak.coerceAtMost(14) * 25)
        val xpEarned = 75 + (newStreak.coerceAtMost(10) * 15)

        val badges = current.badgesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
        val unlocked = mutableListOf<String>()
        if (badges.add("First Claim")) unlocked.add("First Claim")
        if (newStreak >= 3 && badges.add("3-Day Streak")) unlocked.add("3-Day Streak")
        if (newStreak >= 7 && badges.add("Weekly Champion")) unlocked.add("Weekly Champion")
        if (current.coins + coinsEarned >= 1000 && badges.add("Vault Collector")) unlocked.add("Vault Collector")

        db.rewardProgressDao().upsert(
            current.copy(
                username = username,
                coins = current.coins + coinsEarned,
                streakDays = newStreak,
                lastDailyClaimMs = now,
                badgesCsv = badges.joinToString(",")
            )
        )
        DailyWeeklyClaimResult(true, coinsEarned, xpEarned, newStreak, unlocked, 0L)
    }

    suspend fun claimWeekly(
        botId: Long,
        guildId: String,
        userId: String,
        username: String
    ): DailyWeeklyClaimResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cooldownMs = 7 * 24 * 3_600_000L
        val current = db.rewardProgressDao().getOne(botId, guildId, userId)
            ?: RewardProgressEntity(botId = botId, guildId = guildId, userId = userId, username = username)
        val elapsed = now - current.lastWeeklyClaimMs
        if (current.lastWeeklyClaimMs > 0L && elapsed < cooldownMs) {
            return@withContext DailyWeeklyClaimResult(false, 0, 0, current.streakDays, emptyList(), cooldownMs - elapsed)
        }
        val coinsEarned = 750
        val xpEarned = 350
        val badges = current.badgesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
        val unlocked = mutableListOf<String>()
        if (badges.add("Weekly Veteran")) unlocked.add("Weekly Veteran")

        db.rewardProgressDao().upsert(
            current.copy(
                username = username,
                coins = current.coins + coinsEarned,
                lastWeeklyClaimMs = now,
                badgesCsv = badges.joinToString(",")
            )
        )
        DailyWeeklyClaimResult(true, coinsEarned, xpEarned, current.streakDays, unlocked, 0L)
    }

    suspend fun getMemberRewards(botId: Long, guildId: String, userId: String): RewardProgressEntity? =
        db.rewardProgressDao().getOne(botId, guildId, userId)

    // --- 3. Automated & Manual Config Backups (#90) ---
    fun observeBackups(botId: Long): Flow<List<ConfigBackupEntity>> = db.configBackupDao().observeByBot(botId)

    suspend fun createBotBackupSnapshot(botId: Long, reason: String): ConfigBackupEntity? = withContext(Dispatchers.IO) {
        val bot = db.botProjectDao().getById(botId) ?: return@withContext null
        val commands = db.botCommandDao().getAllByBotId(botId)
        val welcome = db.welcomeModerationDao().getWelcome(botId)
        val mod = db.welcomeModerationDao().getModeration(botId)
        val leveling = db.levelingDao().getConfig(botId)
        val logging = db.loggingDao().getConfig(botId)
        val music = db.musicDao().getConfig(botId)
        val ticket = db.ticketDao().getConfig(botId)
        val perms = db.permissionModuleDao().getPermissionProfile(botId)

        // Never serialize encrypted token blobs into user-visible config backups
        val root = JSONObject().apply {
            put("schemaVersion", 3)
            put("createdAt", System.currentTimeMillis())
            put("bot", JSONObject().apply {
                put("name", bot.name)
                put("description", bot.description)
                put("prefix", bot.commandPrefix)
                put("presenceStatus", bot.presenceStatus)
                put("activityType", bot.activityType)
                put("activityText", bot.activityText)
                put("welcomeEnabled", bot.welcomeEnabled)
                put("moderationEnabled", bot.moderationEnabled)
                put("automationsEnabled", bot.automationsEnabled)
            })
            put("commands", JSONArray().apply {
                commands.forEach { c ->
                    put(JSONObject().apply {
                        put("name", c.name)
                        put("description", c.description)
                        put("triggerType", c.triggerType)
                        put("enabled", c.enabled)
                        put("cooldownSeconds", c.cooldownSeconds)
                        put("responseBody", c.responseBody)
                    })
                }
            })
            if (welcome != null) put("welcomeChannelId", welcome.channelId)
            if (mod != null) put("modLogChannelId", mod.logChannelId)
            if (leveling != null) put("xpMultiplier", leveling.xpMultiplier.toDouble())
            if (logging != null) put("serverRules", logging.serverRulesText)
            if (music != null) put("musicDefaultVolume", music.defaultVolume)
            if (ticket != null) put("ticketPanelTitle", ticket.panelTitle)
            if (perms != null) put("adminRoleIdsCsv", perms.adminRoleIdsCsv)
        }
        val entity = ConfigBackupEntity(
            botId = botId,
            reason = reason.ifBlank { "Manual Snapshot" },
            snapshotJson = root.toString(2)
        )
        val id = db.configBackupDao().insert(entity)
        log(botId, "AUDIT", "BACKUP", "Saved configuration backup #$id ($reason)")
        entity.copy(id = id)
    }

    suspend fun deleteBackup(id: Long) = withContext(Dispatchers.IO) { db.configBackupDao().deleteById(id) }

    // --- 4. Configurable Hosting & VIP Membership Plans ---
    fun observeHostingPlans(): Flow<List<HostingPlanEntity>> = db.hostingAndVipDao().observePlans()

    suspend fun ensureDefaultPlansSeeded() = withContext(Dispatchers.IO) {
        if (db.hostingAndVipDao().getPlans().isNotEmpty()) return@withContext
        db.hostingAndVipDao().upsertPlans(DEFAULT_PLANS)
    }

    suspend fun saveCustomPlanConfig(plan: HostingPlanEntity) = withContext(Dispatchers.IO) {
        db.hostingAndVipDao().upsertPlan(plan)
    }

    fun observeSubscription(ownerId: Long): Flow<VipSubscriptionEntity?> =
        db.hostingAndVipDao().observeSubscription(ownerId)

    suspend fun selectPlanTier(ownerId: Long, tierCode: String) = withContext(Dispatchers.IO) {
        ensureDefaultPlansSeeded()
        val expires = if (tierCode == "FREE") null else System.currentTimeMillis() + 30L * 86_400_000L
        db.hostingAndVipDao().upsertSubscription(
            VipSubscriptionEntity(
                ownerUserId = ownerId,
                planTier = tierCode,
                status = "ACTIVE",
                expiresAt = expires
            )
        )
        log(null, "AUDIT", "VIP", "Updated subscription tier to $tierCode")
    }

    // --- 5. Cloud Hosting Deployment State & Encrypted Agent Secret ---
    fun observeDeployment(botId: Long): Flow<CloudDeploymentEntity?> = db.hostingAndVipDao().observeDeployment(botId)

    suspend fun getDeployment(botId: Long): CloudDeploymentEntity = withContext(Dispatchers.IO) {
        db.hostingAndVipDao().getDeployment(botId) ?: CloudDeploymentEntity(botId = botId)
    }

    suspend fun saveDeployment(deployment: CloudDeploymentEntity) = withContext(Dispatchers.IO) {
        db.hostingAndVipDao().upsertDeployment(deployment)
    }

    suspend fun saveDeploymentEndpointAndSecret(
        botId: Long,
        endpointUrl: String,
        rawApiSecret: String?,
        region: String,
        planTier: String,
        envVarsJson: String,
        autoRecoveryEnabled: Boolean,
        maxRestartsPerHour: Int
    ): CloudDeploymentEntity = withContext(Dispatchers.IO) {
        val current = getDeployment(botId)
        val encrypted = if (!rawApiSecret.isNullOrBlank()) vault.encrypt(rawApiSecret) else null
        val updated = current.copy(
            hostingEndpointUrl = endpointUrl.trim().trimEnd('/'),
            encryptedApiSecretBase64 = encrypted?.ciphertextBase64 ?: current.encryptedApiSecretBase64,
            apiSecretIvBase64 = encrypted?.ivBase64 ?: current.apiSecretIvBase64,
            maskedApiSecret = encrypted?.maskedPreview ?: current.maskedApiSecret,
            region = region,
            planTier = planTier,
            envVarsJson = envVarsJson,
            autoRecoveryEnabled = autoRecoveryEnabled,
            maxRestartsPerHour = maxRestartsPerHour.coerceIn(1, 30),
            status = if (current.status == "UNCONFIGURED" && endpointUrl.isNotBlank()) "OFFLINE" else current.status
        )
        db.hostingAndVipDao().upsertDeployment(updated)
        updated
    }

    fun decryptHostingSecret(deployment: CloudDeploymentEntity): String? {
        if (deployment.encryptedApiSecretBase64.isBlank() || deployment.apiSecretIvBase64.isBlank()) return null
        return runCatching { vault.decrypt(deployment.encryptedApiSecretBase64, deployment.apiSecretIvBase64) }.getOrNull()
    }

    // --- 6. Scoped SHA-256 API Keys (#99) ---
    fun observeApiKeys(ownerId: Long): Flow<List<StudioApiKeyEntity>> = db.studioApiKeyDao().observeByOwner(ownerId)

    suspend fun generateApiKey(
        ownerId: Long,
        label: String,
        scopesCsv: String,
        hourlyLimit: Int
    ): GeneratedApiKeyResult = withContext(Dispatchers.IO) {
        val rawSecret = "dbs_live_${PasswordHasher.generateSessionToken().take(32)}"
        val prefix = rawSecret.take(14) + "…"
        val hash = PasswordHasher.sha256Hex(rawSecret)
        val entity = StudioApiKeyEntity(
            ownerUserId = ownerId,
            label = label.trim().ifBlank { "Studio API Key" },
            keyPrefix = prefix,
            keyHashSha256 = hash,
            scopesCsv = scopesCsv.ifBlank { "bots:read,logs:read" },
            hourlyLimit = hourlyLimit.coerceIn(10, 50_000)
        )
        val id = db.studioApiKeyDao().insert(entity)
        log(null, "AUDIT", "API_KEY", "Generated scoped API key '$prefix' (limit=$hourlyLimit/hr)")
        GeneratedApiKeyResult(entity.copy(id = id), rawSecret)
    }

    suspend fun revokeApiKey(keyId: Long) = withContext(Dispatchers.IO) {
        db.studioApiKeyDao().revoke(keyId)
        log(null, "AUDIT", "API_KEY", "Revoked API key #$keyId")
    }

    private suspend fun log(botId: Long?, level: String, category: String, message: String) {
        db.analyticsDao().insertLog(ActivityLogEntity(botId = botId, level = level, category = category, message = message))
    }

    companion object {
        val DEFAULT_PLANS = listOf(
            HostingPlanEntity("FREE", "Starter Free", 0.0, 2, 250, 256, 512, 2048, 200, false, false, false),
            HostingPlanEntity("BASIC", "Basic Cloud", 4.99, 5, 500, 512, 2048, 10240, 1000, true, false, false),
            HostingPlanEntity("PRO", "Pro Cluster", 11.99, 12, 1000, 1024, 5120, 51200, 5000, true, true, false),
            HostingPlanEntity("VIP", "VIP Studio", 19.99, 25, 2000, 2048, 10240, 102400, 20000, true, true, true),
            HostingPlanEntity("PREMIUM", "Enterprise Scale", 34.99, 60, 4000, 4096, 25600, 256000, 50000, true, true, true)
        )
    }
}
