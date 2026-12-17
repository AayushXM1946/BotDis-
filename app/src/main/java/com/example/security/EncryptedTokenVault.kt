package com.example.security

import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class EncryptedSecret(
    val ciphertextBase64: String,
    val ivBase64: String,
    val maskedPreview: String
)

/**
 * Hardware-backed Android Keystore AES-256-GCM vault for encrypting Discord bot tokens at rest.
 * Never logs raw tokens or returns plaintext unless explicitly requested by the runtime engine.
 */
class EncryptedTokenVault(
    private val keyAlias: String = "discord_bot_studio_token_aes256_gcm"
) {
    private val keyStoreType = "AndroidKeyStore"
    private val transformation = "AES/GCM/NoPadding"
    private val gcmTagLengthBits = 128

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(keyStoreType).apply { load(null) }
        val existing = keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry
        if (existing != null) {
            return existing.secretKey
        }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, keyStoreType)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun encrypt(plaintextToken: String): EncryptedSecret {
        val trimmed = plaintextToken.trim()
        require(trimmed.isNotEmpty()) { "Bot token must not be empty" }
        val cipher = Cipher.getInstance(transformation)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
        return EncryptedSecret(
            ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            maskedPreview = maskToken(trimmed)
        )
    }

    fun decrypt(ciphertextBase64: String, ivBase64: String): String {
        val ciphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
        val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(transformation)
        val spec = GCMParameterSpec(gcmTagLengthBits, iv)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), spec)
        val plaintext = cipher.doFinal(ciphertext)
        return String(plaintext, Charsets.UTF_8)
    }

    companion object {
        private val COMMAND_NAME_REGEX = Regex("^[a-z0-9_-]{1,32}$")
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        private val SNOWFLAKE_REGEX = Regex("^\\d{17,20}$")

        fun maskToken(token: String): String {
            val clean = token.trim()
            if (clean.length <= 10) return "••••••••••"
            val prefix = clean.take(6)
            val suffix = clean.takeLast(4)
            return "$prefix••••••••••••$suffix"
        }

        fun isValidDiscordCommandName(name: String): Boolean =
            COMMAND_NAME_REGEX.matches(name.trim().lowercase())

        fun sanitizeDiscordCommandName(raw: String): String =
            raw.trim()
                .lowercase()
                .replace(Regex("[^a-z0-9_-]"), "-")
                .replace(Regex("-+"), "-")
                .trim('-')
                .take(32)

        fun isValidEmail(email: String): Boolean =
            EMAIL_REGEX.matches(email.trim())

        fun isValidSnowflake(id: String): Boolean =
            SNOWFLAKE_REGEX.matches(id.trim())

        fun validateHttpsUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return null
            val parsed = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return null
            val scheme = parsed.scheme?.lowercase() ?: return null
            val host = parsed.host?.lowercase() ?: return null
            if (scheme != "https") return null
            if (host == "localhost" || host == "127.0.0.1" || host.startsWith("10.") ||
                host.startsWith("192.168.") || host == "169.254.169.254" || host == "::1"
            ) {
                return null
            }
            return trimmed
        }

        fun validateHostingEndpointUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim().trimEnd('/')
            if (trimmed.isEmpty()) return null
            val parsed = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return null
            val scheme = parsed.scheme?.lowercase() ?: return null
            val host = parsed.host?.lowercase() ?: return null
            if (scheme != "https") return null
            if (host == "169.254.169.254" || host == "::1") return null
            return trimmed
        }

        fun validatePasswordStrength(password: String): String? {
            if (password.length < 8) return "Password must be at least 8 characters."
            if (!password.any { it.isUpperCase() }) return "Include at least one uppercase letter."
            if (!password.any { it.isLowerCase() }) return "Include at least one lowercase letter."
            if (!password.any { it.isDigit() }) return "Include at least one number."
            return null
        }
    }
}
