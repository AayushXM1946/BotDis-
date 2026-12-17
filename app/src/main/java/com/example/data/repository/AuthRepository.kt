package com.example.data.repository

import com.example.data.local.ActivityLogEntity
import com.example.data.local.AnalyticsDao
import com.example.data.local.UserDao
import com.example.data.local.UserEntity
import com.example.security.EncryptedTokenVault
import com.example.security.LoginRateLimiter
import com.example.security.PasswordHasher
import com.example.security.SessionPreferences
import com.example.security.SessionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

sealed interface AuthResult {
    data class Success(val user: UserEntity) : AuthResult
    data class Error(val message: String) : AuthResult
}

/**
 * Local email/password authentication repository with salted PBKDF2 hashing,
 * login rate limiting, audit logs, and zero Google Account dependency.
 */
class AuthRepository(
    private val userDao: UserDao,
    private val analyticsDao: AnalyticsDao,
    private val sessionPreferences: SessionPreferences,
    private val rateLimiter: LoginRateLimiter = LoginRateLimiter()
) {
    val sessionFlow: Flow<SessionState> = sessionPreferences.sessionFlow

    fun observeUser(userId: Long): Flow<UserEntity?> = userDao.observeById(userId)

    suspend fun hasRegisteredAccounts(): Boolean = withContext(Dispatchers.IO) {
        userDao.countUsers() > 0
    }

    suspend fun register(displayName: String, email: String, password: String): AuthResult =
        withContext(Dispatchers.IO) {
            val cleanName = displayName.trim()
            val cleanEmail = email.trim().lowercase()

            if (cleanName.length < 2) {
                return@withContext AuthResult.Error("Display name must be at least 2 characters.")
            }
            if (!EncryptedTokenVault.isValidEmail(cleanEmail)) {
                return@withContext AuthResult.Error("Please enter a valid email address.")
            }
            val passwordError = EncryptedTokenVault.validatePasswordStrength(password)
            if (passwordError != null) {
                return@withContext AuthResult.Error(passwordError)
            }
            if (userDao.findByEmail(cleanEmail) != null) {
                return@withContext AuthResult.Error("An account with this email already exists. Sign in instead.")
            }

            val hashResult = PasswordHasher.hashPassword(password)
            val newId = userDao.insert(
                UserEntity(
                    email = cleanEmail,
                    displayName = cleanName,
                    passwordHash = hashResult.hashBase64,
                    passwordSalt = hashResult.saltBase64
                )
            )
            val created = userDao.findById(newId)
                ?: return@withContext AuthResult.Error("Unable to initialize local workspace account.")

            val token = PasswordHasher.generateSessionToken()
            sessionPreferences.saveSession(created.id, token)
            analyticsDao.insertLog(
                ActivityLogEntity(
                    botId = null,
                    level = "AUDIT",
                    category = "AUTH",
                    message = "Local workspace account registered for ${created.email}"
                )
            )
            AuthResult.Success(created)
        }

    suspend fun signIn(email: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        if (!EncryptedTokenVault.isValidEmail(cleanEmail)) {
            return@withContext AuthResult.Error("Please enter a valid email address.")
        }
        val waitMs = rateLimiter.checkAllowed(cleanEmail)
        if (waitMs > 0L) {
            val seconds = (waitMs / 1000L).coerceAtLeast(1L)
            return@withContext AuthResult.Error("Too many failed attempts. Please wait ${seconds}s before retrying.")
        }

        val user = userDao.findByEmail(cleanEmail)
        if (user == null || !PasswordHasher.verifyPassword(password, user.passwordHash, user.passwordSalt)) {
            rateLimiter.recordFailure(cleanEmail)
            analyticsDao.insertLog(
                ActivityLogEntity(
                    botId = null,
                    level = "WARN",
                    category = "AUTH",
                    message = "Rejected sign-in attempt for $cleanEmail"
                )
            )
            return@withContext AuthResult.Error("Invalid email or password.")
        }

        rateLimiter.recordSuccess(cleanEmail)
        val token = PasswordHasher.generateSessionToken()
        sessionPreferences.saveSession(user.id, token)
        analyticsDao.insertLog(
            ActivityLogEntity(
                botId = null,
                level = "AUDIT",
                category = "AUTH",
                message = "Signed in locally as ${user.displayName}"
            )
        )
        AuthResult.Success(user)
    }

    suspend fun enterGuestDemoMode(): AuthResult = withContext(Dispatchers.IO) {
        val guestEmail = "guest@rexter.local"
        val existing = userDao.findByEmail(guestEmail)
        val guestUser = if (existing != null) {
            existing
        } else {
            val newId = userDao.insert(
                UserEntity(
                    email = guestEmail,
                    displayName = "Guest Explorer",
                    passwordHash = "guest_demo_session",
                    passwordSalt = "guest_demo_salt",
                    isGuest = true
                )
            )
            userDao.findById(newId)
                ?: return@withContext AuthResult.Error("Unable to create Guest Demo workspace.")
        }
        val token = PasswordHasher.generateSessionToken()
        sessionPreferences.saveSession(guestUser.id, token)
        analyticsDao.insertLog(
            ActivityLogEntity(
                botId = null,
                level = "AUDIT",
                category = "AUTH",
                message = "Entered ReXTer Guest Demo Mode"
            )
        )
        AuthResult.Success(guestUser)
    }

    suspend fun deleteAccount(userId: Long, adminDao: com.example.data.local.AdminModerationDao) =
        withContext(Dispatchers.IO) {
            adminDao.deleteUserById(userId)
            analyticsDao.insertLog(
                ActivityLogEntity(
                    botId = null,
                    level = "AUDIT",
                    category = "AUTH",
                    message = "Deleted local ReXTer workspace account #$userId and all owned bots"
                )
            )
            sessionPreferences.clearSession()
        }

    suspend fun signOut() {
        analyticsDao.insertLog(
            ActivityLogEntity(
                botId = null,
                level = "AUDIT",
                category = "AUTH",
                message = "Local workspace session signed out"
            )
        )
        sessionPreferences.clearSession()
    }

    suspend fun setDarkTheme(isDark: Boolean) = sessionPreferences.setDarkTheme(isDark)

    suspend fun setSelectedBotId(botId: Long?) = sessionPreferences.setSelectedBotId(botId)
}
