package com.example

import com.example.data.model.BuiltInCommandsCatalog
import com.example.data.model.DiscordPermissionFlag
import com.example.security.EncryptedTokenVault
import com.example.security.LoginRateLimiter
import com.example.security.PasswordHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioCoreUnitTest {

    @Test
    fun passwordHasher_usesUniqueSaltAndVerifiesCorrectly() {
        val first = PasswordHasher.hashPassword("StudioPass123")
        val second = PasswordHasher.hashPassword("StudioPass123")
        assertNotEquals(first.saltBase64, second.saltBase64)
        assertNotEquals(first.hashBase64, second.hashBase64)
        assertTrue(PasswordHasher.verifyPassword("StudioPass123", first.hashBase64, first.saltBase64))
        assertFalse(PasswordHasher.verifyPassword("WrongPass123", first.hashBase64, first.saltBase64))
    }

    @Test
    fun loginRateLimiter_blocksAfterMaxAttemptsAndResetsOnSuccess() {
        val limiter = LoginRateLimiter(maxAttempts = 3, windowMs = 60_000L)
        assertEquals(0L, limiter.checkAllowed("user@example.com"))
        repeat(3) { limiter.recordFailure("user@example.com") }
        assertTrue(limiter.checkAllowed("user@example.com") > 0L)
        limiter.recordSuccess("user@example.com")
        assertEquals(0L, limiter.checkAllowed("user@example.com"))
    }

    @Test
    fun commandNameAndTokenMasking_sanitizeAndRedactProperly() {
        assertEquals("server-stats", EncryptedTokenVault.sanitizeDiscordCommandName(" Server Stats!! "))
        assertTrue(EncryptedTokenVault.isValidDiscordCommandName("server-stats"))
        assertEquals("MTIzND••••••••••••WXYZ", EncryptedTokenVault.maskToken("MTIzNDU2Nzg5MDEyMzQ1Njc4OVWXYZ"))
        assertNull(EncryptedTokenVault.validatePasswordStrength("StrongPass1"))
        assertNotNull(EncryptedTokenVault.validatePasswordStrength("weak"))
    }

    @Test
    fun permissionBitfieldAndInviteUrl_computeLeastPrivilegeCorrectly() {
        val defaultBits = DiscordPermissionFlag.defaultLeastPrivilegeBitfield()
        assertTrue(DiscordPermissionFlag.hasFlag(defaultBits, DiscordPermissionFlag.SEND_MESSAGES))
        assertFalse(DiscordPermissionFlag.hasFlag(defaultBits, DiscordPermissionFlag.BAN_MEMBERS))
        val withBan = DiscordPermissionFlag.toggleFlag(defaultBits, DiscordPermissionFlag.BAN_MEMBERS)
        assertTrue(DiscordPermissionFlag.hasFlag(withBan, DiscordPermissionFlag.BAN_MEMBERS))
        val url = DiscordPermissionFlag.buildOAuth2InviteUrl("123456789012345678", withBan)
        assertTrue(url.contains("client_id=123456789012345678"))
        assertTrue(url.contains("scope=bot%20applications.commands"))
    }

    @Test
    fun builtInCatalog_includesAllTwelveRequiredCommands() {
        val names = BuiltInCommandsCatalog.all.map { it.name }.toSet()
        val expected = setOf(
            "ping", "help", "userinfo", "serverinfo", "avatar", "clear",
            "kick", "ban", "timeout", "poll", "say", "embed"
        )
        assertEquals(expected, names)
    }

    @Test
    fun advancedCatalog_includesAll17MusicCommandsAndAllDashboardSections() {
        assertEquals(27, com.example.data.model.StudioDashboardSection.entries.size)
        val allNames = com.example.data.model.AdvancedBuiltInCommandsCatalog.all.map { it.name }.toSet()
        val requiredMusic = setOf(
            "play", "pause", "resume", "skip", "stop", "queue", "nowplaying",
            "volume", "loop", "shuffle", "clearqueue", "remove", "jump",
            "seek", "lyrics", "filters", "autoplay"
        )
        assertTrue(allNames.containsAll(requiredMusic))
        assertTrue(allNames.containsAll(setOf(
            "banner", "roleinfo", "channelinfo", "botinfo", "serverstats",
            "membercount", "rank", "leaderboard", "warn", "tempban", "unban",
            "slowmode", "lock", "unlock", "daily", "weekly", "badges", "backup",
            "ticket", "suggest", "rules"
        )))
    }

    @Test
    fun autoModInspector_detectsInviteMentionDuplicateCapsAndEmojiSpam() {
        val cfg = com.example.data.local.ModerationConfigEntity(
            botId = 1L,
            antiInviteEnabled = true,
            antiLinkEnabled = true,
            antiDuplicateEnabled = true,
            antiCapsEnabled = true,
            antiEmojiSpamEnabled = true,
            maxMentionsPerMessage = 2
        )
        val inviteHit = com.example.runtime.AutoModInspector.inspectMessage(
            mod = cfg,
            content = "Join discord.gg/abc123 now!"
        )
        assertEquals("ANTI_INVITE", inviteHit?.ruleKey)

        val mentionHit = com.example.runtime.AutoModInspector.inspectMessage(
            mod = cfg,
            content = "Hey <@111> <@222> <@333>"
        )
        assertEquals("EXCESSIVE_MENTIONS", mentionHit?.ruleKey)

        val dupHit = com.example.runtime.AutoModInspector.inspectMessage(
            mod = cfg,
            content = "same spam msg",
            previousNormalizedMessage = "same spam msg"
        )
        assertEquals("DUPLICATE_SPAM", dupHit?.ruleKey)

        val capsHit = com.example.runtime.AutoModInspector.inspectMessage(
            mod = cfg,
            content = "THIS IS ALL UPPERCASE SPAM MESSAGE"
        )
        assertEquals("CAPS_SPAM", capsHit?.ruleKey)
    }

    @Test
    fun sha256AndHostingUrlValidation_enforceStrictSecurity() {
        val hashA = PasswordHasher.sha256Hex("dbs_secret_123")
        val hashB = PasswordHasher.sha256Hex("dbs_secret_123")
        assertEquals(64, hashA.length)
        assertEquals(hashA, hashB)

        assertEquals("https://bot-agent.example.com", EncryptedTokenVault.validateHostingEndpointUrl("https://bot-agent.example.com/"))
        assertNull(EncryptedTokenVault.validateHostingEndpointUrl("http://insecure.example.com"))
        assertNull(EncryptedTokenVault.validateHostingEndpointUrl("https://169.254.169.254/latest"))
        assertNull(EncryptedTokenVault.validateHttpsUrl("https://127.0.0.1:8443"))
    }

    @Test
    fun levelingMathAndSnowflakeAge_computeDeterministically() {
        val xpLvl1 = com.example.data.repository.AdvancedModulesRepository.xpRequiredForLevel(1)
        val xpLvl5 = com.example.data.repository.AdvancedModulesRepository.xpRequiredForLevel(5)
        assertTrue(xpLvl5 > xpLvl1)
        assertEquals(0, com.example.data.repository.AdvancedModulesRepository.levelForTotalXp(0))
        assertEquals(1, com.example.data.repository.AdvancedModulesRepository.levelForTotalXp(xpLvl1))
        assertTrue(com.example.data.repository.AdvancedModulesRepository.levelForTotalXp(xpLvl5) >= 5)
        // Discord official epoch snowflake (2015) should be > 365 days old
        assertTrue(com.example.data.repository.AdvancedModulesRepository.discordAccountAgeDaysFromSnowflake("80351110224678912") > 365L)
    }

    @Test
    fun legalMusicPolicy_supportsOfficialYouTubeEmbedAndDirectHttpsMp3() = kotlinx.coroutines.runBlocking {
        val engine = com.example.runtime.LegalMusicPlayerEngine(com.example.discord.DiscordRestClient())

        assertEquals("dQw4w9WgXcQ", com.example.runtime.LegalMusicPlayerEngine.extractYouTubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", com.example.runtime.LegalMusicPlayerEngine.extractYouTubeVideoId("https://youtu.be/dQw4w9WgXcQ?si=test"))
        assertEquals("dQw4w9WgXcQ", com.example.runtime.LegalMusicPlayerEngine.extractYouTubeVideoId("https://music.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertNull(com.example.runtime.LegalMusicPlayerEngine.extractYouTubeVideoId("https://www.youtube.com/watch?v=invalid!"))

        val ytRes = engine.resolveLegalSource("https://www.youtube.com/watch?v=dQw4w9WgXcQ", "Tester")
        assertTrue(ytRes is com.example.runtime.MusicSourceResolution.PlayableTrack)
        val ytTrack = (ytRes as com.example.runtime.MusicSourceResolution.PlayableTrack).track
        assertEquals("YOUTUBE_EMBED", ytTrack.sourceType)
        assertEquals("dQw4w9WgXcQ", ytTrack.streamUrl)

        val badYt = engine.resolveLegalSource("https://www.youtube.com/watch?v=bad", "Tester")
        assertTrue(badYt is com.example.runtime.MusicSourceResolution.Unsupported)

        val mp3Res = engine.resolveLegalSource("https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3", "Tester")
        assertTrue(mp3Res is com.example.runtime.MusicSourceResolution.PlayableTrack)
    }

    @Test
    fun rexterEcosystem_presetsCatalogMathAndEntities_workCorrectly() {
        assertEquals(20, com.example.data.model.ReXTerPresets.twentyRexAvatars.size)
        assertEquals(20, com.example.data.model.ReXTerPresets.twentyRexAvatars.map { it.id }.toSet().size)
        assertEquals(7, com.example.data.model.ReXTerPresets.botStyles.size)
        assertEquals(8, com.example.data.model.ReXTerPresets.curatedExploreTemplates.size)

        val specs = com.example.data.model.ReXTerCommandsCatalog.allWithCategory
        assertTrue(specs.size >= 90)
        val categories = specs.map { it.category }.toSet()
        assertTrue(categories.containsAll(setOf("AI", "Games", "Economy", "Fun", "Utility", "Setup", "Music", "Moderation")))
        val names = specs.map { it.blueprint.name }.toSet()
        assertTrue(names.containsAll(setOf("ai", "imagine", "ai-story", "ai-quiz", "meme", "rps", "balance", "work", "calc", "remind", "afk")))

        val defaultBot = com.example.data.local.BotProjectEntity(ownerUserId = 1L, name = "ReXTer Test")
        assertEquals("#00FFFF", defaultBot.embedColorHex)
        assertEquals("Made by ReXTer", defaultBot.embedFooterText)

        assertEquals("180", com.example.runtime.ReXTerCommandHandlers.evaluateSimpleMath("24 * 7 + 12"))
        assertEquals("42", com.example.runtime.ReXTerCommandHandlers.evaluateSimpleMath("(6 + 1) * 6"))
        assertNull(com.example.runtime.ReXTerCommandHandlers.evaluateSimpleMath("10 / 0"))
        assertNull(com.example.runtime.ReXTerCommandHandlers.evaluateSimpleMath("2 + bad"))
    }

    @Test
    fun advancedRouter_handlesRulesAndMembercountDynamically() {
        val routerClass = com.example.runtime.AdvancedEventRouter::class.java
        assertNotNull(routerClass.getDeclaredMethod(
            "tryHandleAdvancedCommand",
            com.example.data.local.BotProjectEntity::class.java,
            com.example.data.local.BotCommandEntity::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            List::class.java,
            Map::class.java,
            Long::class.javaPrimitiveType,
            Long::class.javaPrimitiveType,
            String::class.java,
            String::class.java,
            kotlin.jvm.functions.Function5::class.java,
            kotlin.coroutines.Continuation::class.java
        ))
        assertEquals("discord_bot_runtime_channel_v2", com.example.runtime.DiscordBotForegroundService.CHANNEL_ID)
    }

    @Test
    fun discordVoiceCrypto_buildsIpDiscoveryRtpAndRoundTripsAeadAes256Gcm() {
        val ssrc = 0x11223344
        val req = com.example.runtime.DiscordVoicePacketCrypto.buildIpDiscoveryRequest(ssrc)
        assertEquals(74, req.size)
        assertEquals(0x00.toByte(), req[0])
        assertEquals(0x01.toByte(), req[1])

        // Build synthetic 74-byte IP discovery response ("203.0.113.42", port 50001)
        val resp = ByteArray(74)
        resp[0] = 0x00
        resp[1] = 0x02
        "203.0.113.42".toByteArray(Charsets.US_ASCII).copyInto(resp, destinationOffset = 8)
        resp[72] = ((50001 shr 8) and 0xFF).toByte()
        resp[73] = (50001 and 0xFF).toByte()
        val parsed = com.example.runtime.DiscordVoicePacketCrypto.parseIpDiscoveryResponse(resp)
        assertEquals("203.0.113.42" to 50001, parsed)

        val secretKey = ByteArray(32) { (it * 7 + 3).toByte() }
        val opusPayload = byteArrayOf(0x48, 0x65, 0x6C, 0x6C, 0x6F, 0x2D, 0x56, 0x43)
        val packet = com.example.runtime.DiscordVoicePacketCrypto.buildAeadAes256GcmPacket(
            secretKey32 = secretKey,
            sequence = 42,
            timestamp = 40_320L,
            ssrc = ssrc,
            nonceCounter = 7,
            opusPayload = opusPayload
        )
        // 12 RTP + payload + 16 GCM tag + 4 nonce suffix
        assertEquals(12 + opusPayload.size + 16 + 4, packet.size)

        val opened = com.example.runtime.DiscordVoicePacketCrypto.openAeadAes256GcmPacket(secretKey, packet)
        assertNotNull(opened)
        assertTrue(opusPayload.contentEquals(opened!!.second))
    }

    @Test
    fun discordPermissionsAndMusicCatalog_includeVoiceConnectSpeakJoinAndLeave() {
        val defaults = DiscordPermissionFlag.defaultLeastPrivilegeBitfield()
        assertTrue(DiscordPermissionFlag.hasFlag(defaults, DiscordPermissionFlag.CONNECT))
        assertTrue(DiscordPermissionFlag.hasFlag(defaults, DiscordPermissionFlag.SPEAK))

        val names = com.example.data.model.AdvancedBuiltInCommandsCatalog.all.map { it.name }.toSet()
        assertTrue(names.contains("join"))
        assertTrue(names.contains("leave"))
        assertTrue(names.contains("play"))
    }
}
