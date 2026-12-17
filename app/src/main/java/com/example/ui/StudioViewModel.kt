package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.ai.AiGeneratedBotBlueprint
import com.example.data.local.ActivityLogEntity
import com.example.data.local.AnalyticsEventEntity
import com.example.data.local.AutomationWorkflowEntity
import com.example.data.local.AutoresponderEntity
import com.example.data.local.BlockedTargetEntity
import com.example.data.local.BotCommandEntity
import com.example.data.local.BotCredentialEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.BotTemplateEntity
import com.example.data.local.CloudDeploymentEntity
import com.example.data.local.CommandUsageCount
import com.example.data.local.ConfigBackupEntity
import com.example.data.local.DiscordServerEntity
import com.example.data.local.EconomyAccountEntity
import com.example.data.local.EmbedTemplateEntity
import com.example.data.local.GiveawayEntity
import com.example.data.local.HostingPlanEntity
import com.example.data.local.LevelingConfigEntity
import com.example.data.local.LoggingConfigEntity
import com.example.data.local.MemberXpEntity
import com.example.data.local.ModReportEntity
import com.example.data.local.ModerationConfigEntity
import com.example.data.local.ModerationWarningEntity
import com.example.data.local.MusicConfigEntity
import com.example.data.local.MusicPlaylistEntity
import com.example.data.local.PermissionProfileEntity
import com.example.data.local.PollEntity
import com.example.data.local.RewardProgressEntity
import com.example.data.local.RolePanelEntity
import com.example.data.local.ServerModuleConfigEntity
import com.example.data.local.StickyMessageEntity
import com.example.data.local.StudioApiKeyEntity
import com.example.data.local.SuggestionEntity
import com.example.data.local.TempBanEntity
import com.example.data.local.TicketConfigEntity
import com.example.data.local.TicketEntity
import com.example.data.local.UserEntity
import com.example.data.local.VipSubscriptionEntity
import com.example.data.local.WelcomeConfigEntity
import com.example.data.model.StudioDashboardSection
import com.example.data.model.StudioJson
import com.example.data.repository.AuthResult
import com.example.discord.DiscordApiResult
import com.example.discord.DiscordRestClient
import com.example.hosting.CloudHostingResult
import com.example.hosting.CloudTerminalLogLine
import com.example.runtime.BotRuntimeSnapshot
import com.example.runtime.ExportedBundleResult
import com.example.runtime.GuildMusicState
import com.example.runtime.MusicSourceResolution
import com.example.runtime.VcPlaybackResult
import com.example.runtime.VoiceConnectOutcome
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
    private val ultRepo = container.ultimateRepository
    private val rexterRepo = container.rexterRepository
    private val aiService = container.rexterAiService
    private val restClient = container.discordRestClient
    private val cloudClient = container.cloudHostingClient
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

    // --- Ultimate Features: Cloud Hosting, VIP, API Keys, Backups, TempBans, Rewards ---
    val hostingPlans: StateFlow<List<HostingPlanEntity>> = ultRepo.observeHostingPlans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vipSubscription: StateFlow<VipSubscriptionEntity?> = sessionState
        .flatMapLatest { session ->
            if (session.userId != null) ultRepo.observeSubscription(session.userId) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeCloudDeployment: StateFlow<CloudDeploymentEntity?> = activeBot
        .flatMapLatest { bot -> if (bot != null) ultRepo.observeDeployment(bot.id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeBackups: StateFlow<List<ConfigBackupEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) ultRepo.observeBackups(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTempBans: StateFlow<List<TempBanEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) ultRepo.observeTempBans(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeRewardProgress: StateFlow<List<RewardProgressEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) ultRepo.observeRewardProgress(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val apiKeys: StateFlow<List<StudioApiKeyEntity>> = sessionState
        .flatMapLatest { session ->
            if (session.userId != null) ultRepo.observeApiKeys(session.userId) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- ReXTer Explore Templates, Economy, Sticky Notes, Admin & Gemini AI Builder ---
    val exploreTemplates: StateFlow<List<BotTemplateEntity>> = rexterRepo.observeTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockedTargets: StateFlow<List<BlockedTargetEntity>> = rexterRepo.observeBlockedTargets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val modReports: StateFlow<List<ModReportEntity>> = rexterRepo.observeReports()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeStickyMessages: StateFlow<List<StickyMessageEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) rexterRepo.observeStickyMessages(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeRichList: StateFlow<List<EconomyAccountEntity>> = activeBot
        .flatMapLatest { bot -> if (bot != null) rexterRepo.observeRichList(bot.id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _aiPrompt = MutableStateFlow("")
    val aiPrompt: StateFlow<String> = _aiPrompt.asStateFlow()

    private val _aiGeneratedCode = MutableStateFlow("")
    val aiGeneratedCode: StateFlow<String> = _aiGeneratedCode.asStateFlow()

    private val _aiBlueprint = MutableStateFlow<AiGeneratedBotBlueprint?>(null)
    val aiBlueprint: StateFlow<AiGeneratedBotBlueprint?> = _aiBlueprint.asStateFlow()

    private val _aiErrorMessage = MutableStateFlow<String?>(null)
    val aiErrorMessage: StateFlow<String?> = _aiErrorMessage.asStateFlow()

    private val _isAiStreaming = MutableStateFlow(false)
    val isAiStreaming: StateFlow<Boolean> = _isAiStreaming.asStateFlow()

    private val _cloudTerminalLogs = MutableStateFlow<List<CloudTerminalLogLine>>(emptyList())
    val cloudTerminalLogs: StateFlow<List<CloudTerminalLogLine>> = _cloudTerminalLogs.asStateFlow()

    private val _newlyGeneratedApiKey = MutableStateFlow<String?>(null)
    val newlyGeneratedApiKey: StateFlow<String?> = _newlyGeneratedApiKey.asStateFlow()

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
            ultRepo.ensureDefaultPlansSeeded()
            rexterRepo.ensureTemplatesSeeded()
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

    fun enterGuestDemoMode() {
        viewModelScope.launch {
            _isBusy.value = true
            _authError.value = null
            when (val res = authRepo.enterGuestDemoMode()) {
                is AuthResult.Success -> {
                    val guestBots = container.database.botProjectDao().getByOwnerSnapshot(res.user.id)
                    if (guestBots.isEmpty()) {
                        val demoId = repo.createBotProject(
                            ownerUserId = res.user.id,
                            name = "ReXTer Demo Bot",
                            description = "Interactive starter bot featuring Gemini AI, Legal Music, Mini-Games, Economy & Sapphire AutoMod.",
                            prefix = "!",
                            style = "ALL_IN_ONE",
                            rexAvatarId = "rex_cyber"
                        )
                        advRepo.initializeDefaultsForBot(demoId)
                        authRepo.setSelectedBotId(demoId)
                    }
                    emitBanner("Welcome to ReXTer Guest Demo! Explore your starter bot or build with AI.")
                }
                is AuthResult.Error -> _authError.value = res.message
            }
            _isBusy.value = false
        }
    }

    fun deleteWorkspaceAccount() {
        val userId = sessionState.value.userId ?: return
        viewModelScope.launch {
            runtimeEngine.stopAllBots()
            authRepo.deleteAccount(userId, container.database.adminModerationDao())
            _hasAccounts.value = authRepo.hasRegisteredAccounts()
            emitBanner("Workspace account and all local bot data permanently deleted.")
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
        createBotWithStyle(name, description, prefix, "ALL_IN_ONE", "rex_cyber", null, onCreated)
    }

    fun createBotWithStyle(
        name: String,
        description: String,
        prefix: String,
        style: String,
        rexAvatarId: String,
        templateCommandsCsv: String? = null,
        onCreated: (Long) -> Unit
    ) {
        val ownerId = sessionState.value.userId ?: return
        viewModelScope.launch {
            val botId = repo.createBotProject(
                ownerUserId = ownerId,
                name = name,
                description = description,
                prefix = prefix,
                style = style,
                rexAvatarId = rexAvatarId,
                templateCommandsCsv = templateCommandsCsv
            )
            advRepo.initializeDefaultsForBot(botId)
            authRepo.setSelectedBotId(botId)
            emitBanner("Created ReXTer bot '$name' with 90+ categorized commands!")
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
            val eligibleCount = commands.count {
                it.enabled && (it.triggerType == "SLASH" || it.triggerType == "BOTH")
            }
            when (val res = restClient.registerGlobalSlashCommands(token, cred.applicationId, commands)) {
                is DiscordApiResult.Success -> {
                    val limitNote = if (eligibleCount > 100) " (Discord global cap is 100; custom commands prioritized)" else ""
                    repo.logActivity(botId, "INFO", "DISCORD_API", "Registered ${res.data} slash command(s) globally on Discord$limitNote.")
                    emitBanner("Registered ${res.data} slash command(s) with Discord API v10!$limitNote")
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

    fun joinDiscordVoiceChannel(botId: Long, guildId: String, voiceChannelId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            when (val res = musicEngine.joinVoiceChannel(botId, guildId, voiceChannelId.trim())) {
                is VoiceConnectOutcome.Connected -> emitBanner("Connected to Discord Voice Channel #$voiceChannelId!")
                is VoiceConnectOutcome.DaveRequired -> emitBanner(res.message, isError = true)
                is VoiceConnectOutcome.Failed -> emitBanner(res.message, isError = true)
            }
            _isBusy.value = false
        }
    }

    fun leaveDiscordVoiceChannel(botId: Long, guildId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            musicEngine.leaveVoiceChannel(botId, guildId)
            emitBanner("Disconnected from Discord Voice Channel.")
            _isBusy.value = false
        }
    }

    fun musicPlayUrl(guildId: String, urlOrLink: String, targetVoiceChannelId: String? = null, botId: Long? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            val requester = currentUser.value?.displayName ?: "Studio DJ"
            val defaultVol = activeMusicConfig.value?.defaultVolume ?: 75
            when (val res = musicEngine.resolveLegalSource(urlOrLink, requester)) {
                is MusicSourceResolution.PlayableTrack -> {
                    val vcId = targetVoiceChannelId?.trim()?.takeIf { it.isNotBlank() }
                    val resolvedBotId = botId ?: activeBot.value?.id
                    if (vcId != null && resolvedBotId != null && guildId != "default") {
                        when (val vcPlay = musicEngine.enqueueAndPlayInDiscordVc(resolvedBotId, guildId, vcId, res.track, defaultVol)) {
                            is VcPlaybackResult.Streaming -> emitBanner("Streaming to Discord VC #$vcId: ${res.track.title}")
                            is VcPlaybackResult.Queued -> emitBanner("Queued #${vcPlay.position} for Discord VC: ${res.track.title}")
                            is VcPlaybackResult.DaveRequired -> emitBanner(vcPlay.message, isError = true)
                            is VcPlaybackResult.Failed -> emitBanner(vcPlay.message, isError = true)
                        }
                    } else {
                        musicEngine.enqueueAndPlay(guildId, res.track, defaultVol)
                        emitBanner("Playing in Phone Monitor: ${res.track.title}")
                    }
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

    // --- Bot-Only Profile & Live Discord Presence Sync ---
    fun updateBotProfileAndSyncDiscord(
        bot: BotProjectEntity,
        newName: String,
        newDescription: String,
        newPrefix: String,
        avatarDataUri: String? = null,
        bannerDataUri: String? = null,
        localAvatarUri: String? = bot.avatarUri,
        localBannerUri: String? = bot.bannerUri,
        pushToDiscordApi: Boolean = true
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val updatedBot = bot.copy(
                name = newName.trim().ifBlank { bot.name },
                description = newDescription.trim(),
                commandPrefix = newPrefix.trim().ifBlank { "!" },
                avatarUri = localAvatarUri,
                bannerUri = localBannerUri
            )
            repo.updateBot(updatedBot)

            if (pushToDiscordApi) {
                val token = repo.decryptBotToken(bot.id)
                if (!token.isNullOrBlank()) {
                    val userRes = restClient.updateBotProfile(
                        rawToken = token,
                        username = updatedBot.name,
                        avatarDataUri = avatarDataUri,
                        bannerDataUri = bannerDataUri
                    )
                    restClient.updateBotApplication(token, updatedBot.description, avatarDataUri)
                    when (userRes) {
                        is DiscordApiResult.Success -> {
                            val id = userRes.data
                            repo.getCredential(bot.id)?.let { cred ->
                                repo.saveEncryptedCredential(
                                    botId = bot.id,
                                    applicationId = cred.applicationId,
                                    rawBotToken = token,
                                    discordBotUserId = id.userId,
                                    verifiedUsername = id.username,
                                    verifiedAvatarUrl = id.avatarUrl
                                )
                            }
                            repo.logActivity(bot.id, "AUDIT", "DISCORD_API", "Synced Bot Profile (@${id.username}) to Discord.")
                            emitBanner("Bot profile saved & synced live to Discord!")
                        }
                        is DiscordApiResult.Failure -> {
                            emitBanner("Saved locally; Discord sync notice: ${userRes.message}", isError = true)
                        }
                    }
                } else {
                    emitBanner("Saved bot appearance locally (connect a token to push to Discord).")
                }
            } else {
                emitBanner("Saved bot profile.")
            }
            _isBusy.value = false
        }
    }

    fun updateBotPresenceLive(bot: BotProjectEntity) {
        viewModelScope.launch {
            repo.updateBot(bot)
            runtimeEngine.sendLivePresenceUpdate(bot)
            emitBanner("Updated bot status (${bot.presenceStatus}) & activity.")
        }
    }

    // --- Channel Moderation Quick Tools (#7, #8) ---
    fun setChannelSlowmode(botId: Long, channelId: String, seconds: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            val token = repo.decryptBotToken(botId)
            if (token.isNullOrBlank() || channelId.isBlank()) {
                emitBanner("Bot token and valid Channel ID are required.", isError = true)
            } else {
                when (val res = restClient.updateChannelSlowmode(token, channelId.trim(), seconds)) {
                    is DiscordApiResult.Success -> emitBanner("Channel slowmode set to ${seconds}s.")
                    is DiscordApiResult.Failure -> emitBanner("Slowmode failed: ${res.message}", isError = true)
                }
            }
            _isBusy.value = false
        }
    }

    fun setChannelLocked(botId: Long, guildId: String, channelId: String, locked: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val token = repo.decryptBotToken(botId)
            if (token.isNullOrBlank() || channelId.isBlank() || guildId.isBlank()) {
                emitBanner("Bot token, Server, and Channel ID are required.", isError = true)
            } else {
                when (val res = restClient.lockOrUnlockChannel(token, channelId.trim(), guildId, locked)) {
                    is DiscordApiResult.Success -> emitBanner(if (locked) "Channel locked." else "Channel unlocked.")
                    is DiscordApiResult.Failure -> emitBanner("Lock toggle failed: ${res.message}", isError = true)
                }
            }
            _isBusy.value = false
        }
    }

    // --- 24/7 Cloud Hosting Control Plane ---
    fun saveCloudHostingSetup(
        botId: Long,
        endpointUrl: String,
        rawApiSecret: String?,
        region: String,
        planTier: String,
        envVarsJson: String,
        autoRecoveryEnabled: Boolean,
        maxRestartsPerHour: Int,
        verifyConnection: Boolean = true
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val dep = ultRepo.saveDeploymentEndpointAndSecret(
                botId = botId,
                endpointUrl = endpointUrl,
                rawApiSecret = rawApiSecret,
                region = region,
                planTier = planTier,
                envVarsJson = envVarsJson,
                autoRecoveryEnabled = autoRecoveryEnabled,
                maxRestartsPerHour = maxRestartsPerHour
            )
            if (verifyConnection && dep.hostingEndpointUrl.isNotBlank()) {
                val secret = ultRepo.decryptHostingSecret(dep).orEmpty()
                when (val health = cloudClient.verifyEndpointHealth(dep.hostingEndpointUrl, secret)) {
                    is CloudHostingResult.Success -> {
                        ultRepo.saveDeployment(dep.copy(lastError = null, lastSyncedAt = System.currentTimeMillis()))
                        repo.logActivity(botId, "INFO", "HOSTING", health.data)
                        emitBanner(health.data)
                    }
                    is CloudHostingResult.Failure -> {
                        ultRepo.saveDeployment(dep.copy(status = "ERROR", lastError = health.message))
                        emitBanner("Saved hosting config, but endpoint check returned: ${health.message}", isError = true)
                    }
                }
            } else {
                emitBanner("Saved Cloud Hosting deployment settings.")
            }
            _isBusy.value = false
        }
    }

    fun deployToCloudHosting(botId: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            val dep = ultRepo.getDeployment(botId)
            if (dep.hostingEndpointUrl.isBlank()) {
                emitBanner("Configure an HTTPS Cloud Hosting Agent endpoint first (or export the Docker package).", isError = true)
                _isBusy.value = false
                return@launch
            }
            val bot = repo.getBot(botId)
            if (bot == null) {
                _isBusy.value = false
                return@launch
            }
            val secret = ultRepo.decryptHostingSecret(dep).orEmpty()
            val payload = org.json.JSONObject().apply {
                put("botId", bot.id)
                put("botName", bot.name)
                put("region", dep.region)
                put("planTier", dep.planTier)
                put("autoRecovery", dep.autoRecoveryEnabled)
                put("maxRestartsPerHour", dep.maxRestartsPerHour)
                put("presenceStatus", bot.presenceStatus)
                put("activityText", bot.activityText)
            }.toString()
            when (val res = cloudClient.deployBotBundle(dep.hostingEndpointUrl, secret, payload)) {
                is CloudHostingResult.Success -> {
                    val t = res.data
                    ultRepo.saveDeployment(
                        dep.copy(
                            remoteDeploymentId = t.deploymentId,
                            status = t.status,
                            cpuUsagePercent = t.cpuPercent,
                            ramUsageMb = t.ramUsageMb,
                            storageUsageMb = t.storageUsageMb,
                            networkUsageMb = t.networkUsageMb,
                            restartCount = t.restartCount,
                            lastRestartAt = System.currentTimeMillis(),
                            lastError = t.lastError,
                            lastSyncedAt = System.currentTimeMillis()
                        )
                    )
                    repo.logActivity(botId, "GATEWAY", "HOSTING", "Deployed '${bot.name}' to 24/7 Cloud Container (${t.region})")
                    emitBanner("Bot deployed to 24/7 Cloud Hosting!")
                }
                is CloudHostingResult.Failure -> {
                    ultRepo.saveDeployment(dep.copy(status = "ERROR", lastError = res.message))
                    emitBanner("Cloud deploy failed: ${res.message}", isError = true)
                }
            }
            _isBusy.value = false
        }
    }

    fun sendCloudLifecycleCommand(botId: Long, action: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val dep = ultRepo.getDeployment(botId)
            if (dep.hostingEndpointUrl.isBlank()) {
                emitBanner("No Cloud Hosting Endpoint configured yet.", isError = true)
                _isBusy.value = false
                return@launch
            }
            val secret = ultRepo.decryptHostingSecret(dep).orEmpty()
            when (val res = cloudClient.sendLifecycleCommand(dep.hostingEndpointUrl, secret, dep.remoteDeploymentId, action)) {
                is CloudHostingResult.Success -> {
                    val t = res.data
                    ultRepo.saveDeployment(
                        dep.copy(
                            status = t.status,
                            cpuUsagePercent = t.cpuPercent,
                            ramUsageMb = t.ramUsageMb,
                            storageUsageMb = t.storageUsageMb,
                            networkUsageMb = t.networkUsageMb,
                            restartCount = t.restartCount,
                            lastRestartAt = if (action == "restart" || action == "redeploy") System.currentTimeMillis() else dep.lastRestartAt,
                            lastError = t.lastError,
                            lastSyncedAt = System.currentTimeMillis()
                        )
                    )
                    repo.logActivity(botId, "INFO", "HOSTING", "Cloud action '$action' -> ${t.status}")
                    emitBanner("Cloud container $action executed (${t.status}).")
                }
                is CloudHostingResult.Failure -> {
                    ultRepo.saveDeployment(dep.copy(lastError = res.message))
                    emitBanner("Cloud $action failed: ${res.message}", isError = true)
                }
            }
            _isBusy.value = false
        }
    }

    fun refreshCloudStatusAndLogs(botId: Long) {
        viewModelScope.launch {
            val dep = ultRepo.getDeployment(botId)
            if (dep.hostingEndpointUrl.isBlank()) {
                emitBanner("Configure a Cloud Hosting Endpoint first to poll live container logs.", isError = true)
                return@launch
            }
            _isBusy.value = true
            val secret = ultRepo.decryptHostingSecret(dep).orEmpty()
            when (val st = cloudClient.fetchTelemetry(dep.hostingEndpointUrl, secret, dep.remoteDeploymentId)) {
                is CloudHostingResult.Success -> {
                    val t = st.data
                    ultRepo.saveDeployment(
                        dep.copy(
                            status = t.status,
                            cpuUsagePercent = t.cpuPercent,
                            ramUsageMb = t.ramUsageMb,
                            storageUsageMb = t.storageUsageMb,
                            networkUsageMb = t.networkUsageMb,
                            restartCount = t.restartCount,
                            lastError = t.lastError,
                            lastSyncedAt = System.currentTimeMillis()
                        )
                    )
                }
                is CloudHostingResult.Failure -> {
                    ultRepo.saveDeployment(dep.copy(status = "ERROR", lastError = st.message))
                    emitBanner("Telemetry refresh failed: ${st.message}", isError = true)
                }
            }
            val logsRes = cloudClient.fetchLogs(dep.hostingEndpointUrl, secret, dep.remoteDeploymentId)
            if (logsRes is CloudHostingResult.Success) {
                _cloudTerminalLogs.value = logsRes.data
            }
            _isBusy.value = false
        }
    }

    // --- VIP Plans, Backups & API Keys ---
    fun selectVipPlan(tierCode: String) {
        val ownerId = sessionState.value.userId ?: return
        viewModelScope.launch {
            ultRepo.selectPlanTier(ownerId, tierCode)
            emitBanner("Active plan switched to $tierCode.")
        }
    }

    fun saveCustomHostingPlan(plan: HostingPlanEntity) {
        viewModelScope.launch {
            ultRepo.saveCustomPlanConfig(plan)
            emitBanner("Updated plan limits & pricing for ${plan.displayName}.")
        }
    }

    fun createBackupSnapshot(botId: Long, reason: String) {
        viewModelScope.launch {
            val snap = ultRepo.createBotBackupSnapshot(botId, reason)
            if (snap != null) emitBanner("Created configuration backup #${snap.id}.")
        }
    }

    fun deleteBackupSnapshot(id: Long) {
        viewModelScope.launch { ultRepo.deleteBackup(id) }
    }

    fun generateApiKey(label: String, scopesCsv: String, hourlyLimit: Int) {
        val ownerId = sessionState.value.userId ?: return
        viewModelScope.launch {
            val res = ultRepo.generateApiKey(ownerId, label, scopesCsv, hourlyLimit)
            _newlyGeneratedApiKey.value = res.plaintextKeyShownOnce
            emitBanner("Generated SHA-256 scoped API key '${res.entity.keyPrefix}'.")
        }
    }

    fun dismissNewlyGeneratedApiKey() {
        _newlyGeneratedApiKey.value = null
    }

    fun revokeApiKey(id: Long) {
        viewModelScope.launch {
            ultRepo.revokeApiKey(id)
            emitBanner("Revoked API key.")
        }
    }

    // --- ReXTer Gemini AI Builder ---
    fun updateAiPrompt(value: String) {
        _aiPrompt.value = value
    }

    fun generateAiBot(promptInput: String) {
        val clean = promptInput.trim()
        if (clean.isBlank()) {
            _aiErrorMessage.value = "Describe the Discord bot or command behavior you want to build."
            return
        }
        _aiPrompt.value = clean
        viewModelScope.launch {
            _isAiStreaming.value = true
            _aiErrorMessage.value = null
            _aiGeneratedCode.value = ""
            _aiBlueprint.value = null
            val sb = StringBuilder()
            try {
                aiService.streamBotCode(clean).collect { chunk ->
                    sb.append(chunk)
                    _aiGeneratedCode.value = sb.toString()
                }
                val bp = aiService.extractDeployableBlueprint(clean, sb.toString())
                _aiBlueprint.value = bp
                _aiGeneratedCode.value = bp.jsCode
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiErrorMessage.value = e.message ?: "Gemini AI generation failed. Check network or Firebase AI Logic status."
            }
            _isAiStreaming.value = false
        }
    }

    fun fixAiBotCode(issueNote: String) {
        val current = _aiGeneratedCode.value
        if (current.isBlank()) {
            _aiErrorMessage.value = "Generate or paste JavaScript code first."
            return
        }
        viewModelScope.launch {
            _isAiStreaming.value = true
            _aiErrorMessage.value = null
            try {
                val fixed = aiService.fixBotCode(current, issueNote)
                _aiGeneratedCode.value = fixed
                _aiBlueprint.value = _aiBlueprint.value?.copy(jsCode = fixed)
                emitBanner("Gemini AI reviewed & fixed your discord.js code!")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiErrorMessage.value = e.message ?: "AI Fix failed."
            }
            _isAiStreaming.value = false
        }
    }

    fun deployAiBlueprintToActiveBot() {
        val bot = activeBot.value ?: run {
            emitBanner("Create or select a bot project first.", isError = true)
            return
        }
        val code = _aiGeneratedCode.value
        if (code.isBlank()) {
            emitBanner("Generate AI bot code first.", isError = true)
            return
        }
        val bp = _aiBlueprint.value
        viewModelScope.launch {
            _isBusy.value = true
            repo.updateBot(
                bot.copy(
                    aiGeneratedCode = code,
                    style = bp?.botStyle ?: bot.style,
                    embedColorHex = bp?.embedColorHex ?: bot.embedColorHex
                )
            )
            bp?.suggestedCommands?.forEach { draft ->
                repo.upsertCommand(
                    BotCommandEntity(
                        botId = bot.id,
                        name = draft.name,
                        description = draft.description,
                        category = draft.category,
                        triggerType = "BOTH",
                        responseType = "EMBED",
                        responseBody = draft.responseBody,
                        embedTitle = "/${draft.name}",
                        embedColorHex = bp.embedColorHex,
                        isBuiltIn = false,
                        enabled = true
                    )
                )
            }
            emitBanner("Deployed AI blueprint (${bp?.suggestedCommands?.size ?: 0} commands) to ${bot.name}!")
            _isBusy.value = false
        }
    }

    // --- Explore Templates Marketplace ---
    fun useExploreTemplate(template: BotTemplateEntity, onCreated: (Long) -> Unit) {
        val ownerId = sessionState.value.userId ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val botId = repo.createBotProject(
                ownerUserId = ownerId,
                name = template.name.take(32),
                description = template.description,
                prefix = template.prefix,
                style = template.style,
                rexAvatarId = template.avatarPresetId,
                templateCommandsCsv = template.commandsCsv
            )
            advRepo.initializeDefaultsForBot(botId)
            rexterRepo.incrementTemplateUses(template.id)
            authRepo.setSelectedBotId(botId)
            emitBanner("Created bot from '${template.name}' template!")
            _isBusy.value = false
            onCreated(botId)
        }
    }

    fun publishActiveBotAsTemplate() {
        val bot = activeBot.value ?: return
        val maker = currentUser.value?.displayName ?: "ReXTer Creator"
        viewModelScope.launch {
            val enabledNames = activeCommands.value.filter { it.enabled }.map { it.name }
            rexterRepo.publishBotAsTemplate(bot, maker, enabledNames)
            emitBanner("Published '${bot.name}' to Explore Templates!")
        }
    }

    fun likeTemplate(id: Long) {
        viewModelScope.launch { rexterRepo.likeTemplate(id) }
    }

    fun toggleTemplateFeatured(id: Long, featured: Boolean) {
        viewModelScope.launch {
            rexterRepo.setTemplateFeatured(id, featured)
            emitBanner(if (featured) "Featured template updated." else "Removed featured badge.")
        }
    }

    fun deleteTemplate(id: Long) {
        viewModelScope.launch {
            rexterRepo.deleteTemplate(id)
            emitBanner("Template removed.")
        }
    }

    // --- Sticky Messages & Admin Moderation ---
    fun saveStickyMessage(botId: Long, guildId: String, channelId: String, title: String, content: String) {
        viewModelScope.launch {
            rexterRepo.saveStickyMessage(StickyMessageEntity(botId = botId, guildId = guildId, channelId = channelId.trim(), title = title.trim(), content = content.trim()))
            emitBanner("Sticky message saved for channel $channelId.")
        }
    }

    fun deleteStickyMessage(botId: Long, channelId: String) {
        viewModelScope.launch {
            rexterRepo.deleteStickyMessage(botId, channelId)
            emitBanner("Removed sticky message.")
        }
    }

    fun blockTarget(targetType: String, targetId: String, reason: String) {
        viewModelScope.launch {
            rexterRepo.blockTarget(targetType, targetId, reason)
            emitBanner("Blocked $targetType ID '$targetId'.")
        }
    }

    fun unblockTarget(id: Long) {
        viewModelScope.launch {
            rexterRepo.unblockTarget(id)
            emitBanner("Unblocked target.")
        }
    }

    fun submitReport(subject: String, details: String) {
        val reporter = currentUser.value?.displayName ?: "Studio User"
        viewModelScope.launch {
            rexterRepo.submitReport(activeBot.value?.id, reporter, subject, details)
            emitBanner("Submitted moderation/support report.")
        }
    }

    fun resolveReport(id: Long) {
        viewModelScope.launch {
            rexterRepo.resolveReport(id, "RESOLVED")
            emitBanner("Report marked RESOLVED.")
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
