package com.example.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PasswordHashResult(
    val hashBase64: String,
    val saltBase64: String
)

/**
 * Cryptographic password hashing with per-user random salt and PBKDF2WithHmacSHA256.
 */
object PasswordHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    private val secureRandom = SecureRandom()

    fun hashPassword(password: String): PasswordHashResult {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val hash = pbkdf2(password.toCharArray(), salt)
        return PasswordHashResult(
            hashBase64 = toHex(hash),
            saltBase64 = toHex(salt)
        )
    }

    fun verifyPassword(password: String, expectedHashBase64: String, saltBase64: String): Boolean {
        val salt = fromHex(saltBase64) ?: return false
        val expectedHash = fromHex(expectedHashBase64) ?: return false
        val actualHash = pbkdf2(password.toCharArray(), salt)
        return MessageDigest.isEqual(actualHash, expectedHash)
    }

    fun generateSessionToken(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return toHex(bytes)
    }

    private fun toHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private fun fromHex(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return runCatching {
            ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }

    fun hashUserIdForAnalytics(rawUserId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(rawUserId.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
        return toHex(digest)
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

/**
 * Sliding-window login brute-force rate limiter.
 */
class LoginRateLimiter(
    private val maxAttempts: Int = 5,
    private val windowMs: Long = 60_000L
) {
    private val attempts = ConcurrentHashMap<String, MutableList<Long>>()

    fun checkAllowed(key: String): Long {
        val now = System.currentTimeMillis()
        val list = attempts.getOrPut(key.lowercase()) { mutableListOf() }
        synchronized(list) {
            list.removeAll { now - it > windowMs }
            if (list.size >= maxAttempts) {
                val oldest = list.firstOrNull() ?: now
                return (windowMs - (now - oldest)).coerceAtLeast(1000L)
            }
            return 0L
        }
    }

    fun recordFailure(key: String) {
        val now = System.currentTimeMillis()
        val list = attempts.getOrPut(key.lowercase()) { mutableListOf() }
        synchronized(list) {
            list.removeAll { now - it > windowMs }
            list.add(now)
        }
    }

    fun recordSuccess(key: String) {
        attempts.remove(key.lowercase())
    }
}
