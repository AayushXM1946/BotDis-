package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.ActivityLogEntity
import com.example.data.local.AnalyticsEventEntity
import com.example.data.local.AutomationWorkflowEntity
import com.example.data.local.BotCommandEntity
import com.example.data.local.BotCredentialEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.CommandUsageCount
import com.example.data.local.DiscordServerEntity
import com.example.data.local.EmbedTemplateEntity
import com.example.data.local.ModerationConfigEntity
import com.example.data.local.ModerationWarningEntity
import com.example.data.local.UserEntity
import com.example.data.local.WelcomeConfigEntity
import com.example.data.model.StudioJson
import com.example.data.repository.AuthResult
import com.example.discord.DiscordApiResult
import com.example.discord.DiscordRestClient
import com.example.runtime.BotRuntimeSnapshot
import com.example.runtime.ExportedBundleResult
import com.example.security.SessionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StudioActionBanner(
    val message: String,
    val isError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class StudioViewModel(private val container: AppContainer) : ViewModel() {
    private val authRepo = container.authRepository
    private val repo = container.studioRepository
    private val restClient = container.discordRestClient
    val runtimeEngine = container.runtimeEngine
    private val exporter = container.nodeExporter

    val sessionState: StateFlow<SessionState> = authRepo.sessionFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SessionState())

    val currentUser: StateFlow<UserEntity?> = sessionState
        .flatMapLatest { session ->
            if (session.userId != null) authRepo.observeUser(session.userId) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val bots: StateFlow<List<BotProjectEntity>> = sessionState
        .flatMapLatest { session ->
            if (session.userId != null) repo.observeBots(session.userId) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCredentials: StateFlow<Map<Long, BotCredentialEntity>> = repo.observeAllCredentials()
        .map { list -> list.associateBy { it.botId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val activeBot: StateFlow<BotProjectEntity?> = combine(bots, sessionState) { botList, session ->
        botList.firstOrNull { it.id == session.selectedBotId } ?: botList.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeCredential: StateFlow<BotCredentialEntity?> = activeBot
        .flatMapLatest { bot -> if (bot != null) repo.observeCredential(bot.id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeServers: StateFlow<List<DiscordServerEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) repo.observeServers(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ownerTotalServers: StateFlow<Int> = sessionState
        .flatMapLatest { session ->
            if (session.userId != null) repo.observeOwnerServerCount(session.userId) else flowOf(0)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val ownerTotalCommandsExecuted: StateFlow<Int> = sessionState
        .flatMapLatest { session ->
            if (session.userId != null) repo.observeOwnerCommandExecutions(session.userId) else flowOf(0)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val activeCommands: StateFlow<List<BotCommandEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) repo.observeCommands(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeAutomations: StateFlow<List<AutomationWorkflowEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) repo.observeAutomations(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeWelcome: StateFlow<WelcomeConfigEntity?> = activeBot
        .flatMapLatest { bot -> if (bot != null) repo.observeWelcome(bot.id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeModeration: StateFlow<ModerationConfigEntity?> = activeBot
        .flatMapLatest { bot -> if (bot != null) repo.observeModeration(bot.id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeWarnings: StateFlow<List<ModerationWarningEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) repo.observeWarnings(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeEmbeds: StateFlow<List<EmbedTemplateEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) repo.observeEmbeds(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeCommandCount: StateFlow<Int> = activeBot
        .flatMapLatest { bot -> if (bot != null) repo.observeCommandExecutions(bot.id) else flowOf(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val activeErrorCount: StateFlow<Int> = activeBot
        .flatMapLatest { bot -> if (bot != null) repo.observeErrorCount(bot.id) else flowOf(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val activeUsersCount: StateFlow<Int> = activeBot
        .flatMapLatest { bot -> if (bot != null) repo.observeActiveUserCount(bot.id) else flowOf(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val topCommands: StateFlow<List<CommandUsageCount>> = activeBot
        .flatMapLatest { bot -> if (bot != null) repo.observeTopCommands(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentAnalytics: StateFlow<List<AnalyticsEventEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) repo.observeRecentAnalytics(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeLogs: StateFlow<List<ActivityLogEntity>> = activeBot
        .flatMapLatest { bot ->
            if (bot != null) repo.observeLogsForBot(bot.id) else repo.observeRecentGlobalLogs()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val globalRecentLogs: StateFlow<List<ActivityLogEntity>> = repo.observeRecentGlobalLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val runtimeStates: StateFlow<Map<Long, BotRuntimeSnapshot>> = runtimeEngine.runtimeStates

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _hasAccounts = MutableStateFlow(false)
    val hasAccounts: StateFlow<Boolean> = _hasAccounts.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<StudioActionBanner>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<StudioActionBanner> = _snackbarEvents.asSharedFlow()

    private val _exportEvents = MutableSharedFlow<ExportedBundleResult>(extraBufferCapacity = 4)
    val exportEvents: SharedFlow<ExportedBundleResult> = _exportEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            _hasAccounts.value = authRepo.hasRegisteredAccounts()
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun registerLocalAccount(displayName: String, email: String, password: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _authError.value = null
            when (val res = authRepo.register(displayName, email, password)) {
                is AuthResult.Success -> {
                    _hasAccounts.value = true
                    emitBanner("Welcome to Discord Bot Studio, ${res.user.displayName}!")
                }
                is AuthResult.Error -> _authError.value = res.message
            }
            _isBusy.value = false
        }
    }

    fun signInLocalAccount(email: String, password: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _authError.value = null
            when (val res = authRepo.signIn(email, password)) {
                is AuthResult.Success -> emitBanner("Signed in as ${res.user.displayName}")
                is AuthResult.Error -> _authError.value = res.message
            }
            _isBusy.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch {
            runtimeEngine.stopAllBots()
            authRepo.signOut()
            emitBanner("Signed out cleanly.")
        }
    }

    fun toggleDarkTheme() {
        viewModelScope.launch {
            authRepo.setDarkTheme(!sessionState.value.isDarkTheme)
        }
    }

    fun selectBot(botId: Long) {
        viewModelScope.launch {
            authRepo.setSelectedBotId(botId)
        }
    }

    fun createBot(name: String, description: String, prefix: String, onCreated: (Long) -> Unit) {
        val ownerId = sessionState.value.userId ?: return
        viewModelScope.launch {
            val botId = repo.createBotProject(ownerId, name, description, prefix)
            authRepo.setSelectedBotId(botId)
            emitBanner("Created bot project '$name' with 12 ready-to-run commands.")
            onCreated(botId)
        }
    }

    fun updateBot(bot: BotProjectEntity) {
        viewModelScope.launch {
            repo.updateBot(bot)
        }
    }

    fun deleteBot(botId: Long) {
        viewModelScope.launch {
            runtimeEngine.stopBot(botId)
            repo.deleteBot(botId)
            authRepo.setSelectedBotId(null)
            emitBanner("Bot project deleted.")
        }
    }

    /**
     * Verifies the bot token directly against Discord API v10 (GET /users/@me & /oauth2/applications/@me)
     * and seals the token inside Android Keystore AES-256-GCM before storing.
     */
    fun verifyAndSaveBotToken(
        botId: Long,
        applicationIdInput: String,
        rawToken: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            when (val verify = restClient.verifyBotToken(rawToken)) {
                is DiscordApiResult.Success -> {
                    val identity = verify.data
                    val resolvedAppId = applicationIdInput.trim().ifBlank { identity.applicationId }
                    repo.saveEncryptedCredential(
                        botId = botId,
                        applicationId = resolvedAppId,
                        rawBotToken = rawToken,
                        discordBotUserId = identity.userId,
                        verifiedUsername = identity.username,
                        verifiedAvatarUrl = identity.avatarUrl
                    )
                    // Also sync connected servers immediately
                    syncDiscordServersInternal(botId, rawToken)
                    emitBanner("Verified @${identity.username} & sealed token in Android Keystore!")
                    onComplete(true)
                }
                is DiscordApiResult.Failure -> {
                    repo.logActivity(botId, "ERROR", "DISCORD_API", "Token verification failed: ${verify.message}")
                    emitBanner(verify.message, isError = true)
                    onComplete(false)
                }
            }
            _isBusy.value = false
        }
    }

    fun revokeBotToken(botId: Long) {
        viewModelScope.launch {
            runtimeEngine.stopBot(botId)
            repo.removeCredential(botId)
            emitBanner("Encrypted bot token revoked.")
        }
    }

    fun syncDiscordServers(botId: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            val token = repo.decryptBotToken(botId)
            if (token.isNullOrBlank()) {
                emitBanner("Connect a verified Discord bot token first.", isError = true)
                _isBusy.value = false
                return@launch
            }
            val msg = syncDiscordServersInternal(botId, token)
            emitBanner(msg.first, isError = !msg.second)
            _isBusy.value = false
        }
    }

    private suspend fun syncDiscordServersInternal(botId: Long, rawToken: String): Pair<String, Boolean> {
        return when (val guildsRes = restClient.fetchBotGuilds(rawToken)) {
            is DiscordApiResult.Success -> {
                val existingMap = repo.getServers(botId).associateBy { it.guildId }
                val entities = guildsRes.data.map { g ->
                    val channels = when (val cRes = restClient.fetchGuildChannels(rawToken, g.id)) {
                        is DiscordApiResult.Success -> cRes.data
                        is DiscordApiResult.Failure -> emptyList()
                    }
                    val roles = when (val rRes = restClient.fetchGuildRoles(rawToken, g.id)) {
                        is DiscordApiResult.Success -> rRes.data
                        is DiscordApiResult.Failure -> emptyList()
                    }
                    val prev = existingMap[g.id]
                    DiscordServerEntity(
                        botId = botId,
                        guildId = g.id,
                        name = g.name,
                        iconUrl = g.iconUrl,
                        memberCount = g.approximateMemberCount,
                        isOwner = g.isOwner,
                        permissionsRaw = g.permissionsRaw,
                        channelsJson = StudioJson.encodeChannels(channels),
                        rolesJson = StudioJson.encodeRoles(roles),
                        welcomeModuleEnabled = prev?.welcomeModuleEnabled ?: true,
                        moderationModuleEnabled = prev?.moderationModuleEnabled ?: true,
                        automationsModuleEnabled = prev?.automationsModuleEnabled ?: true,
                        prefixOverride = prev?.prefixOverride
                    )
                }
                repo.syncServersSnapshot(botId, entities)
                repo.logActivity(botId, "INFO", "DISCORD_API", "Synced ${entities.size} authorized Discord server(s).")
                Pair("Synced ${entities.size} connected Discord server(s).", true)
            }
            is DiscordApiResult.Failure -> {
                repo.logActivity(botId, "ERROR", "DISCORD_API", "Server sync failed: ${guildsRes.message}")
                Pair("Server sync failed: ${guildsRes.message}", false)
            }
        }
    }

    fun updateServerConfig(server: DiscordServerEntity) {
        viewModelScope.launch {
            repo.updateServer(server)
            emitBanner("Saved settings for ${server.name}.")
        }
    }

    fun saveCommand(command: BotCommandEntity) {
        viewModelScope.launch {
            repo.upsertCommand(command)
            emitBanner("Saved command /${command.name}.")
        }
    }

    fun deleteCommand(botId: Long, commandId: Long, name: String) {
        viewModelScope.launch {
            repo.deleteCommand(botId, commandId, name)
            emitBanner("Removed /$name.")
        }
    }

    fun syncSlashCommandsToDiscord(botId: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            val cred = repo.getCredential(botId)
            val token = repo.decryptBotToken(botId)
            if (cred == null || token.isNullOrBlank()) {
                emitBanner("Verify and connect a Discord bot token first.", isError = true)
                _isBusy.value = false
                return@launch
            }
            val commands = repo.getEnabledCommands(botId)
            when (val res = restClient.registerGlobalSlashCommands(token, cred.applicationId, commands)) {
                is DiscordApiResult.Success -> {
                    repo.logActivity(botId, "INFO", "DISCORD_API", "Registered ${res.data} slash command(s) globally on Discord.")
                    emitBanner("Registered ${res.data} slash command(s) with Discord API v10!")
                }
                is DiscordApiResult.Failure -> {
                    repo.logActivity(botId, "ERROR", "DISCORD_API", "Slash command sync failed: ${res.message}")
                    emitBanner("Slash sync failed: ${res.message}", isError = true)
                }
            }
            _isBusy.value = false
        }
    }

    fun saveAutomation(workflow: AutomationWorkflowEntity) {
        viewModelScope.launch {
            repo.upsertAutomation(workflow)
            emitBanner("Saved automation '${workflow.name}'.")
        }
    }

    fun deleteAutomation(botId: Long, id: Long, name: String) {
        viewModelScope.launch {
            repo.deleteAutomation(botId, id, name)
            emitBanner("Deleted automation '$name'.")
        }
    }

    fun saveWelcome(config: WelcomeConfigEntity) {
        viewModelScope.launch {
            repo.saveWelcomeConfig(config)
            emitBanner("Welcome settings saved.")
        }
    }

    fun saveModeration(config: ModerationConfigEntity) {
        viewModelScope.launch {
            repo.saveModerationConfig(config)
            emitBanner("Moderation shield updated.")
        }
    }

    fun executeManualModerationAction(
        botId: Long,
        guildId: String,
        targetUserId: String,
        action: String,
        reason: String,
        timeoutMinutes: Int = 10
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val token = repo.decryptBotToken(botId)
            if (token.isNullOrBlank()) {
                emitBanner("Bot token not connected.", isError = true)
                _isBusy.value = false
                return@launch
            }
            val res = when (action) {
                "KICK" -> restClient.kickMember(token, guildId, targetUserId, reason)
                "BAN" -> restClient.banMember(token, guildId, targetUserId, reason)
                "TIMEOUT" -> restClient.timeoutMember(token, guildId, targetUserId, timeoutMinutes, reason)
                else -> DiscordApiResult.Failure(400, "Unknown action")
            }
            when (res) {
                is DiscordApiResult.Success -> {
                    repo.logActivity(botId, "AUDIT", "MODERATION", "Executed $action on user $targetUserId in guild $guildId")
                    emitBanner("$action applied successfully via Discord API.")
                }
                is DiscordApiResult.Failure -> emitBanner("$action failed: ${res.message}", isError = true)
            }
            _isBusy.value = false
        }
    }

    fun addManualWarning(botId: Long, guildId: String, targetUserId: String, username: String, reason: String) {
        viewModelScope.launch {
            val modName = currentUser.value?.displayName ?: "Moderator"
            val count = repo.addWarning(
                ModerationWarningEntity(
                    botId = botId,
                    guildId = guildId,
                    targetUserId = targetUserId,
                    targetUsername = username.ifBlank { targetUserId },
                    moderatorName = modName,
                    reason = reason.ifBlank { "Rule violation" }
                )
            )
            emitBanner("Warning recorded ($count total for ${username.ifBlank { targetUserId }}).")
        }
    }

    fun removeWarning(warningId: Long) {
        viewModelScope.launch {
            repo.deleteWarning(warningId)
        }
    }

    fun saveEmbedTemplate(template: EmbedTemplateEntity) {
        viewModelScope.launch {
            repo.saveEmbedTemplate(template)
            emitBanner("Saved embed template '${template.templateName}'.")
        }
    }

    fun deleteEmbedTemplate(id: Long) {
        viewModelScope.launch {
            repo.deleteEmbedTemplate(id)
            emitBanner("Deleted embed template.")
        }
    }

    fun sendEmbedLive(botId: Long, channelId: String, template: EmbedTemplateEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            val token = repo.decryptBotToken(botId)
            if (token.isNullOrBlank()) {
                emitBanner("Connect a verified Discord bot token to send embeds live.", isError = true)
                _isBusy.value = false
                return@launch
            }
            if (channelId.isBlank()) {
                emitBanner("Select or enter a target Discord channel ID first.", isError = true)
                _isBusy.value = false
                return@launch
            }
            val embedJson = DiscordRestClient.buildEmbedJson(template)
            when (val res = restClient.sendChannelMessage(token, channelId.trim(), embed = embedJson)) {
                is DiscordApiResult.Success -> {
                    repo.logActivity(botId, "INFO", "DISCORD_API", "Dispatched rich embed '${template.title.ifBlank { template.templateName }}' to channel #$channelId")
                    emitBanner("Embed sent live to Discord channel!")
                }
                is DiscordApiResult.Failure -> emitBanner("Send failed: ${res.message}", isError = true)
            }
            _isBusy.value = false
        }
    }

    fun startBot(botId: Long) = runtimeEngine.startBot(botId)
    fun stopBot(botId: Long) = runtimeEngine.stopBot(botId)
    fun restartBot(botId: Long) = runtimeEngine.restartBot(botId)

    fun clearBotLogs(botId: Long) {
        viewModelScope.launch {
            repo.clearBotLogs(botId)
            emitBanner("Console logs cleared.")
        }
    }

    fun exportNodeJsBundle(botId: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            val bot = repo.getBot(botId)
            if (bot == null) {
                emitBanner("Select a bot project first.", isError = true)
                _isBusy.value = false
                return@launch
            }
            val cred = repo.getCredential(botId)
            val bundle = exporter.exportBotBundle(
                bot = bot,
                applicationId = cred?.applicationId.orEmpty(),
                commands = repo.getAllCommands(botId),
                automations = repo.getEnabledAutomations(botId),
                welcome = repo.getWelcomeConfig(botId),
                moderation = repo.getModerationConfig(botId),
                embeds = repo.getEmbedTemplates(botId)
            )
            repo.logActivity(botId, "AUDIT", "EXPORT", "Exported Node.js/discord.js bundle (${bundle.fileName}) with zero embedded tokens.")
            _exportEvents.emit(bundle)
            emitBanner("Node.js package ready (${bundle.includedFiles.size} files, secrets excluded).")
            _isBusy.value = false
        }
    }

    private fun emitBanner(message: String, isError: Boolean = false) {
        _snackbarEvents.tryEmit(StudioActionBanner(message, isError))
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudioViewModel(container) as T
        }
    }
}
