package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TempBanDao {
    @Query("SELECT * FROM temp_bans WHERE botId = :botId ORDER BY createdAt DESC")
    fun observeByBot(botId: Long): Flow<List<TempBanEntity>>

    @Query("SELECT * FROM temp_bans WHERE botId = :botId AND unbanned = 0 AND expiresAt <= :nowMs")
    suspend fun getExpiredPendingUnbans(botId: Long, nowMs: Long): List<TempBanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(ban: TempBanEntity): Long

    @Query("UPDATE temp_bans SET unbanned = 1 WHERE id = :id")
    suspend fun markUnbanned(id: Long)
}

@Dao
interface RewardProgressDao {
    @Query("SELECT * FROM reward_progress WHERE botId = :botId ORDER BY coins DESC LIMIT 50")
    fun observeByBot(botId: Long): Flow<List<RewardProgressEntity>>

    @Query("SELECT * FROM reward_progress WHERE botId = :botId AND guildId = :guildId AND userId = :userId LIMIT 1")
    suspend fun getOne(botId: Long, guildId: String, userId: String): RewardProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: RewardProgressEntity)
}

@Dao
interface ConfigBackupDao {
    @Query("SELECT * FROM config_backups WHERE botId = :botId ORDER BY createdAt DESC LIMIT 30")
    fun observeByBot(botId: Long): Flow<List<ConfigBackupEntity>>

    @Query("SELECT * FROM config_backups WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ConfigBackupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(backup: ConfigBackupEntity): Long

    @Query("DELETE FROM config_backups WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface HostingAndVipDao {
    @Query("SELECT * FROM hosting_plans ORDER BY monthlyPriceUsd ASC")
    fun observePlans(): Flow<List<HostingPlanEntity>>

    @Query("SELECT * FROM hosting_plans ORDER BY monthlyPriceUsd ASC")
    suspend fun getPlans(): List<HostingPlanEntity>

    @Query("SELECT * FROM hosting_plans WHERE tierCode = :tierCode LIMIT 1")
    suspend fun getPlan(tierCode: String): HostingPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlans(plans: List<HostingPlanEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: HostingPlanEntity)

    @Query("SELECT * FROM vip_subscriptions WHERE ownerUserId = :ownerId LIMIT 1")
    fun observeSubscription(ownerId: Long): Flow<VipSubscriptionEntity?>

    @Query("SELECT * FROM vip_subscriptions WHERE ownerUserId = :ownerId LIMIT 1")
    suspend fun getSubscription(ownerId: Long): VipSubscriptionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubscription(sub: VipSubscriptionEntity)

    @Query("SELECT * FROM cloud_deployments WHERE botId = :botId LIMIT 1")
    fun observeDeployment(botId: Long): Flow<CloudDeploymentEntity?>

    @Query("SELECT * FROM cloud_deployments WHERE botId = :botId LIMIT 1")
    suspend fun getDeployment(botId: Long): CloudDeploymentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeployment(deployment: CloudDeploymentEntity)
}

@Dao
interface StudioApiKeyDao {
    @Query("SELECT * FROM studio_api_keys WHERE ownerUserId = :ownerId ORDER BY createdAt DESC")
    fun observeByOwner(ownerId: Long): Flow<List<StudioApiKeyEntity>>

    @Query("SELECT * FROM studio_api_keys WHERE keyHashSha256 = :hash AND revoked = 0 LIMIT 1")
    suspend fun findActiveByHash(hash: String): StudioApiKeyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(key: StudioApiKeyEntity): Long

    @Query("UPDATE studio_api_keys SET usedThisHour = :count, windowStartMs = :windowStart WHERE id = :id")
    suspend fun updateUsage(id: Long, count: Int, windowStart: Long)

    @Query("UPDATE studio_api_keys SET revoked = 1 WHERE id = :id")
    suspend fun revoke(id: Long)
}
