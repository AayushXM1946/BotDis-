package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.StudioCard
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AutomationBuilderScreen
import com.example.ui.screens.BotCreationWizardScreen
import com.example.ui.screens.CommandBuilderScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmbedBuilderScreen
import com.example.ui.screens.LocalAuthScreen
import com.example.ui.screens.RuntimeConsoleScreen
import com.example.ui.screens.ServerManagementScreen
import com.example.ui.screens.WelcomeModerationScreen
import com.example.ui.theme.DiscordBotStudioTheme

private enum class StudioTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", "Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    BUILDERS("builders", "Builders", Icons.Rounded.Build, Icons.Outlined.Build),
    SERVERS("servers", "Servers", Icons.Rounded.Dns, Icons.Outlined.Dns),
    RUNTIME("runtime", "Runtime", Icons.Rounded.Terminal, Icons.Outlined.Terminal),
    ANALYTICS("analytics", "Analytics", Icons.Rounded.Analytics, Icons.Outlined.Analytics)
}

private val BUILDER_SUBTABS = listOf("Commands", "Automations", "Embeds", "Welcome & Mod")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscordBotStudioApp(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val bots by viewModel.bots.collectAsStateWithLifecycle()
    val activeBot by viewModel.activeBot.collectAsStateWithLifecycle()
    val allCredentials by viewModel.allCredentials.collectAsStateWithLifecycle()
    val activeCredential by viewModel.activeCredential.collectAsStateWithLifecycle()
    val activeServers by viewModel.activeServers.collectAsStateWithLifecycle()
    val ownerTotalServers by viewModel.ownerTotalServers.collectAsStateWithLifecycle()
    val ownerTotalCommands by viewModel.ownerTotalCommandsExecuted.collectAsStateWithLifecycle()
    val activeCommands by viewModel.activeCommands.collectAsStateWithLifecycle()
    val activeAutomations by viewModel.activeAutomations.collectAsStateWithLifecycle()
    val activeWelcome by viewModel.activeWelcome.collectAsStateWithLifecycle()
    val activeModeration by viewModel.activeModeration.collectAsStateWithLifecycle()
    val activeWarnings by viewModel.activeWarnings.collectAsStateWithLifecycle()
    val activeEmbeds by viewModel.activeEmbeds.collectAsStateWithLifecycle()
    val activeCommandCount by viewModel.activeCommandCount.collectAsStateWithLifecycle()
    val activeErrorCount by viewModel.activeErrorCount.collectAsStateWithLifecycle()
    val activeUsersCount by viewModel.activeUsersCount.collectAsStateWithLifecycle()
    val topCommands by viewModel.topCommands.collectAsStateWithLifecycle()
    val recentAnalytics by viewModel.recentAnalytics.collectAsStateWithLifecycle()
    val activeLogs by viewModel.activeLogs.collectAsStateWithLifecycle()
    val globalLogs by viewModel.globalRecentLogs.collectAsStateWithLifecycle()
    val runtimeStates by viewModel.runtimeStates.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val hasAccounts by viewModel.hasAccounts.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(StudioTab.DASHBOARD) }
    var builderSubTab by rememberSaveable { mutableIntStateOf(0) }
    var isWizardOpen by rememberSaveable { mutableStateOf(false) }
    var isWizardCreatingNew by rememberSaveable { mutableStateOf(false) }
    var showBotSwitcher by remember { mutableStateOf(false) }
    var pendingStartBotId by remember { mutableStateOf<Long?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        pendingStartBotId?.let { botId ->
            viewModel.startBot(botId)
            pendingStartBotId = null
        }
    }

    fun startBotWithNotificationCheck(botId: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingStartBotId = botId
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.startBot(botId)
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { banner ->
            snackbarHostState.showSnackbar(banner.message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.exportEvents.collect { bundle ->
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, bundle.fileUri)
                putExtra(Intent.EXTRA_SUBJECT, bundle.fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching {
                context.startActivity(
                    Intent.createChooser(shareIntent, context.getString(R.string.export_share_title))
                )
            }
        }
    }

    DiscordBotStudioTheme(darkTheme = session.isDarkTheme) {
        if (session.userId == null) {
            LocalAuthScreen(
                hasExistingAccounts = hasAccounts,
                isBusy = isBusy,
                errorMessage = authError,
                isDarkTheme = session.isDarkTheme,
                onToggleTheme = viewModel::toggleDarkTheme,
                onClearError = viewModel::clearAuthError,
                onSignIn = viewModel::signInLocalAccount,
                onRegister = viewModel::registerLocalAccount
            )
            return@DiscordBotStudioTheme
        }

        // Back button returns from secondary tabs to Dashboard
        if (!isWizardOpen && currentTab != StudioTab.DASHBOARD) {
            BackHandler { currentTab = StudioTab.DASHBOARD }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    if (!isWizardOpen) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            ),
                            title = {
                                Box {
                                    TextButton(
                                        onClick = { if (bots.isNotEmpty()) showBotSwitcher = true },
                                        modifier = Modifier.testTag("top_bot_switcher")
                                    ) {
                                        Text(
                                            text = activeBot?.name ?: stringResource(R.string.app_name),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (bots.size > 1) {
                                            Icon(
                                                Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Switch active bot",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = showBotSwitcher,
                                        onDismissRequest = { showBotSwitcher = false }
                                    ) {
                                        bots.forEach { b ->
                                            DropdownMenuItem(
                                                text = { Text(b.name) },
                                                onClick = {
                                                    viewModel.selectBot(b.id)
                                                    showBotSwitcher = false
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("+ New Bot Project") },
                                            onClick = {
                                                showBotSwitcher = false
                                                isWizardCreatingNew = true
                                                isWizardOpen = true
                                            }
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = {
                                        isWizardCreatingNew = true
                                        isWizardOpen = true
                                    },
                                    modifier = Modifier.testTag("topbar_create_bot")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Create new bot")
                                }
                                IconButton(
                                    onClick = viewModel::toggleDarkTheme,
                                    modifier = Modifier.testTag("topbar_theme_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (session.isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                        contentDescription = "Switch theme"
                                    )
                                }
                                IconButton(
                                    onClick = viewModel::signOut,
                                    modifier = Modifier.testTag("topbar_sign_out")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out")
                                }
                            }
                        )
                    }
                },
                bottomBar = {
                    if (!isWizardOpen && !useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            StudioTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (!isWizardOpen && useNavigationRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            Spacer(modifier = Modifier.height(8.dp))
                            StudioTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("rail_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        if (isWizardOpen) {
                            val wizardBot = if (isWizardCreatingNew) null else activeBot
                            BotCreationWizardScreen(
                                existingBot = wizardBot,
                                credential = wizardBot?.let { allCredentials[it.id] },
                                commands = if (wizardBot != null) activeCommands else emptyList(),
                                runtimeSnapshot = wizardBot?.let { runtimeStates[it.id] },
                                isBusy = isBusy,
                                onClose = {
                                    isWizardOpen = false
                                    isWizardCreatingNew = false
                                },
                                onCreateBot = { name, desc, prefix, onCreated ->
                                    viewModel.createBot(name, desc, prefix) { newId ->
                                        isWizardCreatingNew = false
                                        onCreated(newId)
                                    }
                                },
                                onUpdateBot = viewModel::updateBot,
                                onVerifyAndSaveToken = viewModel::verifyAndSaveBotToken,
                                onRevokeToken = viewModel::revokeBotToken,
                                onToggleCommand = viewModel::saveCommand,
                                onSyncSlashCommands = viewModel::syncSlashCommandsToDiscord,
                                onStartBot = { startBotWithNotificationCheck(it) },
                                onExportNodeJs = viewModel::exportNodeJsBundle
                            )
                        } else {
                            when (currentTab) {
                                StudioTab.DASHBOARD -> DashboardScreen(
                                    user = user,
                                    bots = bots,
                                    activeBotId = activeBot?.id,
                                    credentialsByBot = allCredentials,
                                    runtimeStates = runtimeStates,
                                    totalServers = ownerTotalServers,
                                    totalCommandsExecuted = ownerTotalCommands,
                                    recentLogs = globalLogs,
                                    onQuickCreateBot = {
                                        isWizardCreatingNew = true
                                        isWizardOpen = true
                                    },
                                    onSelectBot = viewModel::selectBot,
                                    onOpenWizardForBot = { id ->
                                        viewModel.selectBot(id)
                                        isWizardCreatingNew = false
                                        isWizardOpen = true
                                    },
                                    onOpenBuilders = { currentTab = StudioTab.BUILDERS },
                                    onStartBot = { startBotWithNotificationCheck(it) },
                                    onStopBot = viewModel::stopBot,
                                    onDeleteBot = viewModel::deleteBot
                                )

                                StudioTab.BUILDERS -> {
                                    val bot = activeBot
                                    if (bot == null) {
                                        EmptyBotSelectedPrompt(
                                            title = "Create a Bot to Use Builders",
                                            subtitle = "Once you create a bot project, you can visually design slash commands, multi-step automations, embeds, welcome cards, and moderation shields.",
                                            onCreateClick = {
                                                isWizardCreatingNew = true
                                                isWizardOpen = true
                                            }
                                        )
                                    } else {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            ScrollableTabRow(
                                                selectedTabIndex = builderSubTab,
                                                containerColor = MaterialTheme.colorScheme.background,
                                                edgePadding = 16.dp
                                            ) {
                                                BUILDER_SUBTABS.forEachIndexed { idx, title ->
                                                    Tab(
                                                        selected = builderSubTab == idx,
                                                        onClick = { builderSubTab = idx },
                                                        text = { Text(title) },
                                                        modifier = Modifier.testTag("builder_tab_$idx")
                                                    )
                                                }
                                            }
                                            Box(modifier = Modifier.weight(1f)) {
                                                when (builderSubTab) {
                                                    0 -> CommandBuilderScreen(
                                                        bot = bot,
                                                        commands = activeCommands,
                                                        isBusy = isBusy,
                                                        onSaveCommand = viewModel::saveCommand,
                                                        onDeleteCommand = { cid, cname -> viewModel.deleteCommand(bot.id, cid, cname) },
                                                        onSyncSlashCommands = { viewModel.syncSlashCommandsToDiscord(bot.id) }
                                                    )
                                                    1 -> AutomationBuilderScreen(
                                                        bot = bot,
                                                        servers = activeServers,
                                                        workflows = activeAutomations,
                                                        onSaveWorkflow = viewModel::saveAutomation,
                                                        onDeleteWorkflow = { wid, wname -> viewModel.deleteAutomation(bot.id, wid, wname) }
                                                    )
                                                    2 -> EmbedBuilderScreen(
                                                        bot = bot,
                                                        servers = activeServers,
                                                        templates = activeEmbeds,
                                                        isBusy = isBusy,
                                                        onSaveTemplate = viewModel::saveEmbedTemplate,
                                                        onDeleteTemplate = viewModel::deleteEmbedTemplate,
                                                        onSendLive = { chId, tpl -> viewModel.sendEmbedLive(bot.id, chId, tpl) }
                                                    )
                                                    else -> WelcomeModerationScreen(
                                                        bot = bot,
                                                        servers = activeServers,
                                                        welcomeConfig = activeWelcome,
                                                        moderationConfig = activeModeration,
                                                        warnings = activeWarnings,
                                                        onUpdateBot = viewModel::updateBot,
                                                        onSaveWelcome = viewModel::saveWelcome,
                                                        onSaveModeration = viewModel::saveModeration,
                                                        onExecuteManualAction = { gid, uid, action, reason, mins ->
                                                            viewModel.executeManualModerationAction(bot.id, gid, uid, action, reason, mins)
                                                        },
                                                        onAddWarning = { gid, uid, uname, reason ->
                                                            viewModel.addManualWarning(bot.id, gid, uid, uname, reason)
                                                        },
                                                        onRemoveWarning = viewModel::removeWarning
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                StudioTab.SERVERS -> ServerManagementScreen(
                                    bot = activeBot,
                                    credential = activeCredential,
                                    servers = activeServers,
                                    isBusy = isBusy,
                                    onSyncServers = { activeBot?.let { viewModel.syncDiscordServers(it.id) } },
                                    onUpdateServer = viewModel::updateServerConfig,
                                    onOpenWizard = {
                                        isWizardCreatingNew = activeBot == null
                                        isWizardOpen = true
                                    }
                                )

                                StudioTab.RUNTIME -> RuntimeConsoleScreen(
                                    bot = activeBot,
                                    credential = activeCredential,
                                    runtime = activeBot?.let { runtimeStates[it.id] },
                                    logs = activeLogs,
                                    isBusy = isBusy,
                                    onStartBot = { activeBot?.let { startBotWithNotificationCheck(it.id) } },
                                    onStopBot = { activeBot?.let { viewModel.stopBot(it.id) } },
                                    onRestartBot = { activeBot?.let { viewModel.restartBot(it.id) } },
                                    onSyncSlashCommands = { activeBot?.let { viewModel.syncSlashCommandsToDiscord(it.id) } },
                                    onExportNodeJs = { activeBot?.let { viewModel.exportNodeJsBundle(it.id) } },
                                    onClearLogs = { activeBot?.let { viewModel.clearBotLogs(it.id) } },
                                    onOpenWizard = {
                                        isWizardCreatingNew = activeBot == null
                                        isWizardOpen = true
                                    }
                                )

                                StudioTab.ANALYTICS -> AnalyticsScreen(
                                    bot = activeBot,
                                    runtime = activeBot?.let { runtimeStates[it.id] },
                                    commandsExecuted = activeCommandCount,
                                    activeServersCount = activeServers.size,
                                    activeUsersCount = activeUsersCount,
                                    errorCount = activeErrorCount,
                                    topCommands = topCommands,
                                    recentEvents = recentAnalytics
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyBotSelectedPrompt(
    title: String,
    subtitle: String,
    onCreateClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        StudioCard {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(14.dp))
            Button(onClick = onCreateClick, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Start 7-Step Bot Wizard")
            }
        }
    }
}
