package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "temp_bans",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId"), Index("expiresAt")]
)
data class TempBanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val guildId: String,
    val targetUserId: String,
    val targetUsername: String = "",
    val reason: String = "Temporary ban",
    val expiresAt: Long,
    val unbanned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "reward_progress",
    primaryKeys = ["botId", "guildId", "userId"],
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId")]
)
data class RewardProgressEntity(
    val botId: Long,
    val guildId: String,
    val userId: String,
    val username: String = "Member",
    val coins: Long = 0L,
    val streakDays: Int = 0,
    val lastDailyClaimMs: Long = 0L,
    val lastWeeklyClaimMs: Long = 0L,
    val badgesCsv: String = ""
)

@Entity(
    tableName = "config_backups",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("botId"), Index("createdAt")]
)
data class ConfigBackupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botId: Long,
    val reason: String = "Manual Snapshot",
    val snapshotJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "hosting_plans")
data class HostingPlanEntity(
    @PrimaryKey val tierCode: String, // FREE, BASIC, PRO, VIP, PREMIUM
    val displayName: String,
    val monthlyPriceUsd: Double,
    val maxBots: Int,
    val cpuMillis: Int, // e.g., 250 = 0.25 vCPU, 1000 = 1.0 vCPU
    val ramMb: Int,
    val storageMb: Int,
    val networkBandwidthMb: Int,
    val apiDailyLimit: Int,
    val cloud24x7Included: Boolean,
    val customBrandingIncluded: Boolean,
    val prioritySupport: Boolean
)

@Entity(
    tableName = "vip_subscriptions",
    foreignKeys = [ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["ownerUserId"], onDelete = ForeignKey.CASCADE)]
)
data class VipSubscriptionEntity(
    @PrimaryKey val ownerUserId: Long,
    val planTier: String = "FREE", // FREE, BASIC, PRO, VIP, PREMIUM
    val status: String = "ACTIVE",
    val expiresAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cloud_deployments",
    foreignKeys = [ForeignKey(entity = BotProjectEntity::class, parentColumns = ["id"], childColumns = ["botId"], onDelete = ForeignKey.CASCADE)]
)
data class CloudDeploymentEntity(
    @PrimaryKey val botId: Long,
    val hostingEndpointUrl: String = "",
    val encryptedApiSecretBase64: String = "",
    val apiSecretIvBase64: String = "",
    val maskedApiSecret: String = "",
    val remoteDeploymentId: String = "",
    val region: String = "us-east",
    val planTier: String = "FREE",
    val status: String = "UNCONFIGURED", // UNCONFIGURED, DEPLOYING, ONLINE, OFFLINE, DEGRADED, ERROR
    val cpuUsagePercent: Float = 0f,
    val ramUsageMb: Int = 0,
    val storageUsageMb: Int = 0,
    val networkUsageMb: Int = 0,
    val autoRecoveryEnabled: Boolean = true,
    val maxRestartsPerHour: Int = 5,
    val restartCount: Int = 0,
    val lastRestartAt: Long? = null,
    val restartHistoryJson: String = "[]",
    val healthCheckUrl: String = "",
    val envVarsJson: String = "{}",
    val lastError: String? = null,
    val lastSyncedAt: Long? = null
)

@Entity(
    tableName = "studio_api_keys",
    foreignKeys = [ForeignKey(entity = UserEntity::class, parentColumns = ["id"], childColumns = ["ownerUserId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("ownerUserId"), Index(value = ["keyHashSha256"], unique = true)]
)
data class StudioApiKeyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerUserId: Long,
    val label: String,
    val keyPrefix: String,
    val keyHashSha256: String,
    val scopesCsv: String = "bots:read,logs:read,hosting:control",
    val hourlyLimit: Int = 120,
    val usedThisHour: Int = 0,
    val windowStartMs: Long = System.currentTimeMillis(),
    val revoked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
