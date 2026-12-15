package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.ActivityLogEntity
import com.example.data.local.AnalyticsEventEntity
import com.example.data.local.AutomationWorkflowEntity
import com.example.data.local.AutoresponderEntity
import com.example.data.local.BotCommandEntity
import com.example.data.local.BotCredentialEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.CommandUsageCount
import com.example.data.local.DiscordServerEntity
import com.example.data.local.EmbedTemplateEntity
import com.example.data.local.GiveawayEntity
import com.example.data.local.LevelingConfigEntity
import com.example.data.local.LoggingConfigEntity
import com.example.data.local.MemberXpEntity
import com.example.data.local.ModerationConfigEntity
import com.example.data.local.ModerationWarningEntity
import com.example.data.local.MusicConfigEntity
import com.example.data.local.MusicPlaylistEntity
import com.example.data.local.PermissionProfileEntity
import com.example.data.local.PollEntity
import com.example.data.local.RolePanelEntity
import com.example.data.local.ServerModuleConfigEntity
import com.example.data.local.SuggestionEntity
import com.example.data.local.TicketConfigEntity
import com.example.data.local.TicketEntity
import com.example.data.local.UserEntity
import com.example.data.local.WelcomeConfigEntity
import com.example.data.model.StudioDashboardSection
import com.example.data.model.StudioJson
import com.example.data.repository.AuthResult
import com.example.discord.DiscordApiResult
import com.example.discord.DiscordRestClient
import com.example.runtime.BotRuntimeSnapshot
import com.example.runtime.ExportedBundleResult
import com.example.runtime.GuildMusicState
import com.example.runtime.MusicSourceResolution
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
    private val advRepo = container.advancedRepository
    private val restClient = container.discordRestClient
    val runtimeEngine = container.runtimeEngine
    val musicEngine = container.musicEngine
    private val exporter = container.nodeExporter
    private val advActions = AdvancedStudioActions(repo, advRepo, restClient, musicEngine)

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
    val guildMusicQueues: StateFlow<Map<String, GuildMusicState>> = musicEngine.guildQueues

    // --- Reactive Flows for Advanced Modules (Sapphire, ProBot, Music, nQN, Tickets, Giveaways, Polls, Permissions) ---
    val activeRolePanels: StateFlow<List<RolePanelEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observeRolePanels(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeAutoresponders: StateFlow<List<AutoresponderEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observeAutoresponders(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeLeveling: StateFlow<LevelingConfigEntity?> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observeLevelingConfig(bot.id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeLeaderboard: StateFlow<List<MemberXpEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observeLeaderboard(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeLogging: StateFlow<LoggingConfigEntity?> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observeLoggingConfig(bot.id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeMusicConfig: StateFlow<MusicConfigEntity?> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observeMusicConfig(bot.id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activePlaylists: StateFlow<List<MusicPlaylistEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observePlaylists(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTicketConfig: StateFlow<TicketConfigEntity?> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observeTicketConfig(bot.id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeTickets: StateFlow<List<TicketEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observeTickets(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeGiveaways: StateFlow<List<GiveawayEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observeGiveaways(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activePolls: StateFlow<List<PollEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observePolls(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSuggestions: StateFlow<List<SuggestionEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observeSuggestions(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activePermissionProfile: StateFlow<PermissionProfileEntity?> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observePermissionProfile(bot.id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeServerModuleConfigs: StateFlow<List<ServerModuleConfigEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) advRepo.observeServerModuleConfigs(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
            advRepo.initializeDefaultsForBot(botId)
            authRepo.setSelectedBotId(botId)
            emitBanner("Created bot project '$name' with 40 ready-to-run commands across all modules.")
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

    // --- Advanced Modules CRUD & Live Discord Publishing ---
    fun saveRolePanel(panel: RolePanelEntity) {
        viewModelScope.launch {
            advRepo.saveRolePanel(panel)
            emitBanner("Saved role panel '${panel.title}'.")
        }
    }

    fun deleteRolePanel(id: Long) {
        viewModelScope.launch {
            advRepo.deleteRolePanel(id)
            emitBanner("Deleted role panel.")
        }
    }

    fun publishRolePanelLive(panel: RolePanelEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            val (msg, ok) = advActions.publishRolePanelLive(panel)
            emitBanner(msg, isError = !ok)
            _isBusy.value = false
        }
    }

    fun saveAutoresponder(item: AutoresponderEntity) {
        viewModelScope.launch {
            advRepo.saveAutoresponder(item)
            emitBanner("Saved autoresponder '${item.triggerText}'.")
        }
    }

    fun deleteAutoresponder(id: Long) {
        viewModelScope.launch {
            advRepo.deleteAutoresponder(id)
            emitBanner("Deleted autoresponder.")
        }
    }

    fun saveLevelingConfig(config: LevelingConfigEntity) {
        viewModelScope.launch {
            advRepo.saveLevelingConfig(config)
            emitBanner("Leveling & XP settings saved.")
        }
    }

    fun resetLeaderboard(botId: Long) {
        viewModelScope.launch {
            advRepo.resetLeaderboard(botId)
            emitBanner("XP leaderboard reset.")
        }
    }

    fun saveLoggingConfig(config: LoggingConfigEntity) {
        viewModelScope.launch {
            advRepo.saveLoggingConfig(config)
            emitBanner("Event logging & rules updated.")
        }
    }

    fun publishServerRulesLive(botId: Long, channelId: String, rulesText: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val (msg, ok) = advActions.publishServerRulesLive(botId, channelId, rulesText)
            emitBanner(msg, isError = !ok)
            _isBusy.value = false
        }
    }

    fun saveMusicConfig(config: MusicConfigEntity) {
        viewModelScope.launch {
            advRepo.saveMusicConfig(config)
            emitBanner("Music engine settings saved.")
        }
    }

    fun savePlaylist(playlist: MusicPlaylistEntity) {
        viewModelScope.launch {
            advRepo.savePlaylist(playlist)
            emitBanner("Saved playlist '${playlist.name}'.")
        }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch {
            advRepo.deletePlaylist(id)
            emitBanner("Deleted playlist.")
        }
    }

    fun musicPlayUrl(guildId: String, urlOrLink: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val requester = currentUser.value?.displayName ?: "Studio DJ"
            val defaultVol = activeMusicConfig.value?.defaultVolume ?: 75
            when (val res = musicEngine.resolveLegalSource(urlOrLink, requester)) {
                is MusicSourceResolution.PlayableTrack -> {
                    musicEngine.enqueueAndPlay(guildId, res.track, defaultVol)
                    emitBanner("Queued legal audio stream: ${res.track.title}")
                }
                is MusicSourceResolution.MetadataOnly -> {
                    emitBanner("${res.track.title} by ${res.track.artist} — ${res.notice}")
                }
                is MusicSourceResolution.Unsupported -> {
                    emitBanner(res.reason, isError = true)
                }
            }
            _isBusy.value = false
        }
    }

    fun sendNowPlayingToDiscord(botId: Long, guildId: String, channelId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val (msg, ok) = advActions.sendNowPlayingToDiscord(botId, guildId, channelId)
            emitBanner(msg, isError = !ok)
            _isBusy.value = false
        }
    }

    fun saveTicketConfig(config: TicketConfigEntity) {
        viewModelScope.launch {
            advRepo.saveTicketConfig(config)
            emitBanner("Ticket system settings saved.")
        }
    }

    fun publishTicketPanelLive(config: TicketConfigEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            val (msg, ok) = advActions.publishTicketPanelLive(config)
            emitBanner(msg, isError = !ok)
            _isBusy.value = false
        }
    }

    fun assignTicketStaff(ticket: TicketEntity, staffName: String) {
        viewModelScope.launch {
            advRepo.saveTicket(ticket.copy(assignedStaffName = staffName))
            emitBanner("Assigned ticket #${ticket.id} to $staffName.")
        }
    }

    fun closeOrReopenTicket(ticket: TicketEntity, close: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val staff = currentUser.value?.displayName ?: "Support Staff"
            val (msg, ok) = advActions.closeOrReopenTicket(ticket, close, staff)
            emitBanner(msg, isError = !ok)
            _isBusy.value = false
        }
    }

    fun deleteTicket(id: Long) {
        viewModelScope.launch {
            advRepo.deleteTicket(id)
            emitBanner("Removed ticket record.")
        }
    }

    fun createAndPublishGiveaway(giveaway: GiveawayEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            val (msg, ok) = advActions.publishGiveawayLive(giveaway)
            emitBanner(msg, isError = !ok)
            _isBusy.value = false
        }
    }

    fun finishOrRerollGiveaway(giveaway: GiveawayEntity, isReroll: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val (msg, ok) = advActions.finishOrRerollGiveaway(giveaway, isReroll)
            emitBanner(msg, isError = !ok)
            _isBusy.value = false
        }
    }

    fun deleteGiveaway(id: Long) {
        viewModelScope.launch {
            advRepo.deleteGiveaway(id)
            emitBanner("Deleted giveaway.")
        }
    }

    fun createAndPublishPoll(poll: PollEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            val (msg, ok) = advActions.publishPollLive(poll)
            emitBanner(msg, isError = !ok)
            _isBusy.value = false
        }
    }

    fun deletePoll(id: Long) {
        viewModelScope.launch {
            advRepo.deletePoll(id)
            emitBanner("Deleted poll.")
        }
    }

    fun publishAnnouncementLive(botId: Long, channelId: String, title: String, message: String, colorHex: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val (msg, ok) = advActions.publishAnnouncementLive(botId, channelId, title, message, colorHex)
            emitBanner(msg, isError = !ok)
            _isBusy.value = false
        }
    }

    fun updateSuggestionStatus(suggestion: SuggestionEntity, status: String) {
        viewModelScope.launch {
            advRepo.saveSuggestion(suggestion.copy(status = status))
            emitBanner("Suggestion marked as $status.")
        }
    }

    fun deleteSuggestion(id: Long) {
        viewModelScope.launch {
            advRepo.deleteSuggestion(id)
        }
    }

    fun savePermissionProfile(profile: PermissionProfileEntity) {
        viewModelScope.launch {
            advRepo.savePermissionProfile(profile)
            emitBanner("Permission hierarchy saved.")
        }
    }

    fun setServerModuleEnabled(botId: Long, guildId: String, section: StudioDashboardSection, enabled: Boolean) {
        viewModelScope.launch {
            advRepo.setModuleEnabledForServer(botId, guildId, section, enabled)
            emitBanner("${section.title} ${if (enabled) "enabled" else "disabled"} for server.")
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
                embeds = repo.getEmbedTemplates(botId),
                rolePanels = advRepo.getRolePanels(botId),
                autoresponders = advRepo.getEnabledAutoresponders(botId),
                leveling = advRepo.getLevelingConfig(botId),
                logging = advRepo.getLoggingConfig(botId),
                music = advRepo.getMusicConfig(botId),
                tickets = advRepo.getTicketConfig(botId),
                permissions = advRepo.getPermissionProfile(botId)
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
