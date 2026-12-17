package com.example.data.repository

import com.example.data.local.AfkStatusEntity
import com.example.data.local.BlockedTargetEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.BotReminderEntity
import com.example.data.local.BotStudioDatabase
import com.example.data.local.BotTemplateEntity
import com.example.data.local.EconomyAccountEntity
import com.example.data.local.ModReportEntity
import com.example.data.local.StickyMessageEntity
import com.example.data.model.ReXTerPresets
import com.example.data.model.StudioJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlin.random.Random

data class ShopItem(
    val id: String,
    val name: String,
    val price: Long,
    val description: String
)

sealed interface EconomyOpResult {
    data class Success(val message: String, val account: EconomyAccountEntity) : EconomyOpResult
    data class Failure(val reason: String) : EconomyOpResult
}

class ReXTerRepository(private val db: BotStudioDatabase) {
    private val templateDao = db.rexterTemplateDao()
    private val ecoDao = db.economyAndUtilityDao()
    private val adminDao = db.adminModerationDao()

    val shopCatalog: List<ShopItem> = listOf(
        ShopItem("vip-badge", "VIP Rex Badge", 500L, "Prestige cyber T-Rex badge on your profile"),
        ShopItem("rob-shield", "Cyber Shield", 350L, "Protects your wallet from /rob attempts"),
        ShopItem("xp-boost", "Turbo XP Drink", 600L, "Collectible power-up for your inventory"),
        ShopItem("gold-crown", "Gold Dino Crown", 1500L, "Ultra-rare server flex collectible")
    )

    // --- Explore Marketplace Templates ---
    fun observeTemplates(): Flow<List<BotTemplateEntity>> = templateDao.observeAllTemplates()

    suspend fun ensureTemplatesSeeded() = withContext(Dispatchers.IO) {
        if (templateDao.countTemplates() == 0) {
            templateDao.insertAll(ReXTerPresets.curatedExploreTemplates)
        }
    }

    suspend fun publishBotAsTemplate(bot: BotProjectEntity, makerName: String, enabledCommandNames: List<String>): Long =
        withContext(Dispatchers.IO) {
            templateDao.upsertTemplate(
                BotTemplateEntity(
                    name = bot.name,
                    makerName = makerName.ifBlank { "ReXTer Creator" },
                    style = bot.style,
                    description = bot.description.ifBlank { "Custom ReXTer ${bot.style.lowercase()} bot with ${enabledCommandNames.size} active commands." },
                    avatarPresetId = bot.rexAvatarId,
                    prefix = bot.commandPrefix,
                    commandsCsv = enabledCommandNames.take(30).joinToString(","),
                    likesCount = 1,
                    usesCount = 1,
                    isFeatured = false,
                    isBuiltIn = false
                )
            )
        }

    suspend fun likeTemplate(id: Long) = withContext(Dispatchers.IO) {
        templateDao.incrementLikes(id)
    }

    suspend fun incrementTemplateUses(id: Long) = withContext(Dispatchers.IO) {
        templateDao.incrementUses(id)
    }

    suspend fun setTemplateFeatured(id: Long, featured: Boolean) = withContext(Dispatchers.IO) {
        templateDao.setFeatured(id, featured)
    }

    suspend fun deleteTemplate(id: Long) = withContext(Dispatchers.IO) {
        templateDao.deleteTemplate(id)
    }

    // --- Full Discord Economy System ---
    fun observeRichList(botId: Long): Flow<List<EconomyAccountEntity>> = ecoDao.observeRichList(botId)

    suspend fun getOrCreateAccount(botId: Long, guildId: String, userId: String, username: String): EconomyAccountEntity =
        withContext(Dispatchers.IO) {
            val cleanGuild = guildId.ifBlank { "global" }
            ecoDao.getEconomyAccount(botId, cleanGuild, userId)
                ?: EconomyAccountEntity(botId = botId, guildId = cleanGuild, userId = userId, username = username).also {
                    ecoDao.upsertEconomyAccount(it)
                }
        }

    suspend fun work(botId: Long, guildId: String, userId: String, username: String): EconomyOpResult =
        withContext(Dispatchers.IO) {
            val acc = getOrCreateAccount(botId, guildId, userId, username)
            val now = System.currentTimeMillis()
            val waitSec = ((60_000L - (now - acc.lastWorkMs)) / 1000L)
            if (waitSec > 0L) return@withContext EconomyOpResult.Failure("You just finished a shift! Rest **${waitSec}s** before `/work` again.")
            val earned = Random.nextLong(65L, 210L)
            val updated = acc.copy(username = username, wallet = acc.wallet + earned, lastWorkMs = now)
            ecoDao.upsertEconomyAccount(updated)
            EconomyOpResult.Success("💼 You worked on Discord server ops and earned **+$earned Coins**! Wallet: **${updated.wallet}**", updated)
        }

    suspend fun beg(botId: Long, guildId: String, userId: String, username: String): EconomyOpResult =
        withContext(Dispatchers.IO) {
            val acc = getOrCreateAccount(botId, guildId, userId, username)
            val now = System.currentTimeMillis()
            val waitSec = ((45_000L - (now - acc.lastBegMs)) / 1000L)
            if (waitSec > 0L) return@withContext EconomyOpResult.Failure("Wait **${waitSec}s** before begging again.")
            val earned = Random.nextLong(10L, 65L)
            val updated = acc.copy(username = username, wallet = acc.wallet + earned, lastBegMs = now)
            ecoDao.upsertEconomyAccount(updated)
            EconomyOpResult.Success("🪙 A generous ReXTer dinosaur dropped **+$earned Coins** in your hat! Wallet: **${updated.wallet}**", updated)
        }

    suspend fun crime(botId: Long, guildId: String, userId: String, username: String): EconomyOpResult =
        withContext(Dispatchers.IO) {
            val acc = getOrCreateAccount(botId, guildId, userId, username)
            val win = Random.nextInt(100) < 58
            val delta = if (win) Random.nextLong(120L, 380L) else -Random.nextLong(40L, 140L).coerceAtMost(acc.wallet)
            val updated = acc.copy(username = username, wallet = (acc.wallet + delta).coerceAtLeast(0L))
            ecoDao.upsertEconomyAccount(updated)
            if (win) EconomyOpResult.Success("🕶 Cyber heist succeeded! You scored **+$delta Coins** (Wallet: **${updated.wallet}**).", updated)
            else EconomyOpResult.Success("🚨 Busted by AutoMod Patrol! Fined **${-delta} Coins** (Wallet: **${updated.wallet}**).", updated)
        }

    suspend fun rob(botId: Long, guildId: String, robberId: String, robberName: String, targetId: String): EconomyOpResult =
        withContext(Dispatchers.IO) {
            if (targetId.isBlank() || targetId == robberId) {
                return@withContext EconomyOpResult.Failure("Pick another server member to rob.")
            }
            val robber = getOrCreateAccount(botId, guildId, robberId, robberName)
            val now = System.currentTimeMillis()
            val waitSec = ((90_000L - (now - robber.lastRobMs)) / 1000L)
            if (waitSec > 0L) return@withContext EconomyOpResult.Failure("Cool down for **${waitSec}s** before attempting `/rob` again.")
            val target = getOrCreateAccount(botId, guildId, targetId, "Member")
            val targetInv = StudioJson.decodeStringList(target.inventoryJson)
            if ("rob-shield" in targetInv) {
                val updatedTarget = target.copy(inventoryJson = StudioJson.encodeStringList(targetInv - "rob-shield"))
                ecoDao.upsertEconomyAccount(updatedTarget)
                ecoDao.upsertEconomyAccount(robber.copy(lastRobMs = now))
                return@withContext EconomyOpResult.Failure("🛡 <@$targetId> had a **Cyber Shield** equipped — your heist was blocked!")
            }
            if (target.wallet < 25L) {
                return@withContext EconomyOpResult.Failure("<@$targetId> has almost nothing in their wallet (keep coins in `/deposit`!).")
            }
            val stolen = Random.nextLong(15L, (target.wallet / 2L).coerceAtLeast(16L))
            val updatedRobber = robber.copy(wallet = robber.wallet + stolen, lastRobMs = now)
            val updatedTarget = target.copy(wallet = (target.wallet - stolen).coerceAtLeast(0L))
            ecoDao.upsertEconomyAccount(updatedRobber)
            ecoDao.upsertEconomyAccount(updatedTarget)
            EconomyOpResult.Success("💰 Snatched **$stolen Coins** from <@$targetId>'s wallet!", updatedRobber)
        }

    suspend fun deposit(botId: Long, guildId: String, userId: String, username: String, amount: Long): EconomyOpResult =
        withContext(Dispatchers.IO) {
            val acc = getOrCreateAccount(botId, guildId, userId, username)
            if (amount <= 0L || amount > acc.wallet) {
                return@withContext EconomyOpResult.Failure("Enter an amount between 1 and your wallet balance (**${acc.wallet}**).")
            }
            val updated = acc.copy(username = username, wallet = acc.wallet - amount, bank = acc.bank + amount)
            ecoDao.upsertEconomyAccount(updated)
            EconomyOpResult.Success("🏦 Deposited **$amount Coins** into Bank! Bank: **${updated.bank}** | Wallet: **${updated.wallet}**", updated)
        }

    suspend fun withdraw(botId: Long, guildId: String, userId: String, username: String, amount: Long): EconomyOpResult =
        withContext(Dispatchers.IO) {
            val acc = getOrCreateAccount(botId, guildId, userId, username)
            if (amount <= 0L || amount > acc.bank) {
                return@withContext EconomyOpResult.Failure("Enter an amount between 1 and your bank balance (**${acc.bank}**).")
            }
            val updated = acc.copy(username = username, wallet = acc.wallet + amount, bank = acc.bank - amount)
            ecoDao.upsertEconomyAccount(updated)
            EconomyOpResult.Success("💵 Withdrew **$amount Coins** to Wallet! Wallet: **${updated.wallet}** | Bank: **${updated.bank}**", updated)
        }

    suspend fun transfer(botId: Long, guildId: String, fromId: String, fromName: String, toId: String, amount: Long): EconomyOpResult =
        withContext(Dispatchers.IO) {
            if (toId.isBlank() || toId == fromId) return@withContext EconomyOpResult.Failure("Select a valid recipient member.")
            val sender = getOrCreateAccount(botId, guildId, fromId, fromName)
            if (amount <= 0L || amount > sender.wallet) {
                return@withContext EconomyOpResult.Failure("Insufficient Wallet Coins (**${sender.wallet}** available).")
            }
            val receiver = getOrCreateAccount(botId, guildId, toId, "Member")
            val updatedSender = sender.copy(wallet = sender.wallet - amount)
            val updatedReceiver = receiver.copy(wallet = receiver.wallet + amount)
            ecoDao.upsertEconomyAccount(updatedSender)
            ecoDao.upsertEconomyAccount(updatedReceiver)
            EconomyOpResult.Success("💸 Sent **$amount Coins** to <@$toId>! Your Wallet: **${updatedSender.wallet}**", updatedSender)
        }

    suspend fun buyItem(botId: Long, guildId: String, userId: String, username: String, itemId: String): EconomyOpResult =
        withContext(Dispatchers.IO) {
            val item = shopCatalog.firstOrNull { it.id.equals(itemId.trim(), ignoreCase = true) || it.name.contains(itemId.trim(), ignoreCase = true) }
                ?: return@withContext EconomyOpResult.Failure("Unknown item `$itemId`. Use `/shop` to view valid item IDs.")
            val acc = getOrCreateAccount(botId, guildId, userId, username)
            if (acc.wallet < item.price) {
                return@withContext EconomyOpResult.Failure("You need **${item.price} Coins** in Wallet to buy **${item.name}** (have ${acc.wallet}).")
            }
            val inv = StudioJson.decodeStringList(acc.inventoryJson) + item.id
            val updated = acc.copy(wallet = acc.wallet - item.price, inventoryJson = StudioJson.encodeStringList(inv))
            ecoDao.upsertEconomyAccount(updated)
            EconomyOpResult.Success("🛒 Purchased **${item.name}** for **${item.price} Coins**! Wallet: **${updated.wallet}**", updated)
        }

    // --- AFK, Reminders & Sticky Messages ---
    suspend fun setAfk(botId: Long, guildId: String, userId: String, username: String, reason: String) =
        withContext(Dispatchers.IO) {
            ecoDao.upsertAfk(AfkStatusEntity(botId, guildId.ifBlank { "global" }, userId, username, reason.ifBlank { "AFK" }))
        }

    suspend fun getAfk(botId: Long, guildId: String, userId: String): AfkStatusEntity? =
        ecoDao.getAfk(botId, guildId.ifBlank { "global" }, userId)

    suspend fun clearAfk(botId: Long, guildId: String, userId: String) =
        withContext(Dispatchers.IO) { ecoDao.clearAfk(botId, guildId.ifBlank { "global" }, userId) }

    suspend fun scheduleReminder(botId: Long, guildId: String, channelId: String, userId: String, minutes: Int, message: String): Long =
        withContext(Dispatchers.IO) {
            val triggerAt = System.currentTimeMillis() + minutes.coerceIn(1, 10080) * 60_000L
            ecoDao.insertReminder(BotReminderEntity(botId = botId, guildId = guildId, channelId = channelId, userId = userId, message = message, triggerAtMs = triggerAt))
        }

    suspend fun getDueReminders(botId: Long): List<BotReminderEntity> =
        ecoDao.getDueReminders(botId, System.currentTimeMillis())

    suspend fun markReminderFired(id: Long) = withContext(Dispatchers.IO) {
        ecoDao.markReminderFired(id)
    }

    fun observeStickyMessages(botId: Long): Flow<List<StickyMessageEntity>> = ecoDao.observeStickyMessages(botId)

    suspend fun getStickyMessage(botId: Long, channelId: String): StickyMessageEntity? =
        ecoDao.getStickyMessage(botId, channelId)

    suspend fun saveStickyMessage(sticky: StickyMessageEntity) = withContext(Dispatchers.IO) {
        ecoDao.upsertStickyMessage(sticky)
    }

    suspend fun deleteStickyMessage(botId: Long, channelId: String) = withContext(Dispatchers.IO) {
        ecoDao.deleteStickyMessage(botId, channelId)
    }

    // --- Admin Panel: Blocked Servers/Users & Moderation Reports ---
    fun observeBlockedTargets(): Flow<List<BlockedTargetEntity>> = adminDao.observeBlockedTargets()

    suspend fun isTargetBlocked(guildId: String, userId: String): Boolean =
        (guildId.isNotBlank() && adminDao.isBlocked("SERVER", guildId)) ||
            (userId.isNotBlank() && adminDao.isBlocked("USER", userId))

    suspend fun blockTarget(targetType: String, targetId: String, reason: String) = withContext(Dispatchers.IO) {
        if (targetId.isNotBlank()) {
            adminDao.blockTarget(BlockedTargetEntity(targetType = targetType, targetId = targetId.trim(), reason = reason.ifBlank { "Blocked by ReXTer Admin" }))
        }
    }

    suspend fun unblockTarget(id: Long) = withContext(Dispatchers.IO) {
        adminDao.unblockTarget(id)
    }

    fun observeReports(): Flow<List<ModReportEntity>> = adminDao.observeReports()

    suspend fun submitReport(botId: Long?, reporterName: String, subject: String, details: String) =
        withContext(Dispatchers.IO) {
            adminDao.insertReport(
                ModReportEntity(
                    botId = botId,
                    reporterName = reporterName.ifBlank { "User" },
                    subject = subject.trim(),
                    details = details.trim()
                )
            )
        }

    suspend fun resolveReport(id: Long, status: String = "RESOLVED") = withContext(Dispatchers.IO) {
        adminDao.updateReportStatus(id, status)
    }
}
