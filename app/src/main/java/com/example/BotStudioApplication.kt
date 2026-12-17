package com.example

import android.app.Application
import android.content.Context
import com.example.ai.ReXTerAiService
import com.example.data.local.BotStudioDatabase
import com.example.data.repository.AdvancedModulesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.BotStudioRepository
import com.example.data.repository.ReXTerRepository
import com.example.data.repository.UltimateFeaturesRepository
import com.example.discord.DiscordRestClient
import com.example.hosting.CloudHostingClient
import com.example.runtime.AdvancedEventRouter
import com.example.runtime.BotRuntimeEngine
import com.example.runtime.CommandAndAutomationProcessor
import com.example.runtime.LegalMusicPlayerEngine
import com.example.runtime.NodeJsProjectExporter
import com.example.security.EncryptedTokenVault
import com.example.security.SessionPreferences

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: BotStudioDatabase = BotStudioDatabase.getInstance(appContext)
    val tokenVault: EncryptedTokenVault = EncryptedTokenVault()
    val sessionPreferences: SessionPreferences = SessionPreferences(appContext)
    val authRepository: AuthRepository = AuthRepository(
        userDao = database.userDao(),
        analyticsDao = database.analyticsDao(),
        sessionPreferences = sessionPreferences
    )
    val studioRepository: BotStudioRepository = BotStudioRepository(
        db = database,
        vault = tokenVault
    )
    val advancedRepository: AdvancedModulesRepository = AdvancedModulesRepository(database)
    val ultimateRepository: UltimateFeaturesRepository = UltimateFeaturesRepository(
        db = database,
        vault = tokenVault
    )
    val rexterRepository: ReXTerRepository = ReXTerRepository(database)
    val rexterAiService: ReXTerAiService = ReXTerAiService(appContext)
    val discordRestClient: DiscordRestClient = DiscordRestClient()
    val cloudHostingClient: CloudHostingClient = CloudHostingClient()
    val musicEngine: LegalMusicPlayerEngine = LegalMusicPlayerEngine(discordRestClient)
    val advancedRouter: AdvancedEventRouter = AdvancedEventRouter(
        baseRepo = studioRepository,
        advRepo = advancedRepository,
        ultimateRepo = ultimateRepository,
        rexterRepo = rexterRepository,
        aiService = rexterAiService,
        restClient = discordRestClient,
        musicEngine = musicEngine
    )
    val processor: CommandAndAutomationProcessor = CommandAndAutomationProcessor(
        repository = studioRepository,
        restClient = discordRestClient,
        advancedRouter = advancedRouter
    )
    val runtimeEngine: BotRuntimeEngine = BotRuntimeEngine(
        appContext = appContext,
        repository = studioRepository,
        ultimateRepository = ultimateRepository,
        rexterRepository = rexterRepository,
        restClient = discordRestClient,
        processor = processor,
        advancedRouter = advancedRouter
    )
    val nodeExporter: NodeJsProjectExporter = NodeJsProjectExporter(appContext)

    init {
        musicEngine.voiceBridge = runtimeEngine
    }
}

class BotStudioApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
