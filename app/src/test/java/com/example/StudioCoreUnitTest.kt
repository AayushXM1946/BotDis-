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
}
