package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ReXTerPresets
import com.example.data.model.StudioDashboardSection
import com.example.ui.components.RexMascotCrest
import com.example.ui.screens.BotControlCenterScreen
import com.example.ui.screens.BotCreationWizardScreen
import com.example.ui.screens.CommandBuilderScreen
import com.example.ui.screens.LocalAuthScreen
import com.example.ui.screens.ModulesDirectoryScreen
import com.example.ui.screens.RuntimeConsoleScreen
import com.example.ui.screens.ServerManagementScreen
import com.example.ui.screens.StudioSettingsHubScreen
import com.example.ui.screens.iconForSection
import com.example.ui.theme.DiscordBotStudioTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class StudioNavRoot(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    BOT("bot", "Bot", Icons.Rounded.SmartToy, Icons.Outlined.SmartToy),
    COMMANDS("commands", "Cmds", Icons.Rounded.Terminal, Icons.Outlined.Terminal),
    MODULES("modules", "Modules", Icons.Rounded.Apps, Icons.Outlined.Apps),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscordBotStudioApp(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val bots by viewModel.bots.collectAsStateWithLifecycle()
    val activeBot by viewModel.activeBot.collectAsStateWithLifecycle()
    val allCredentials by viewModel.allCredentials.collectAsStateWithLifecycle()
    val activeCredential by viewModel.activeCredential.collectAsStateWithLifecycle()
    val activeServers by viewModel.activeServers.collectAsStateWithLifecycle()
    val activeCommands by viewModel.activeCommands.collectAsStateWithLifecycle()
    val activeLogs by viewModel.activeLogs.collectAsStateWithLifecycle()
    val runtimeStates by viewModel.runtimeStates.collectAsStateWithLifecycle()
    val vipSubscription by viewModel.vipSubscription.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val hasAccounts by viewModel.hasAccounts.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var currentRoot by rememberSaveable { mutableStateOf(StudioNavRoot.HOME) }
    var activeModuleSection by rememberSaveable { mutableStateOf<StudioDashboardSection?>(null) }
    var activeUtilityView by rememberSaveable { mutableStateOf<String?>(null) }
    var isWizardOpen by rememberSaveable { mutableStateOf(false) }
    var isWizardCreatingNew by rememberSaveable { mutableStateOf(false) }
    var showBotSwitcher by remember { mutableStateOf(false) }
    var pendingStartBotId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        if (showSplash) {
            delay(1100L)
            showSplash = false
        }
    }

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

    fun openSection(section: StudioDashboardSection) {
        activeUtilityView = null
        when (section) {
            StudioDashboardSection.OVERVIEW -> {
                currentRoot = StudioNavRoot.HOME
                activeModuleSection = null
            }
            StudioDashboardSection.BOT_PROFILE -> {
                currentRoot = StudioNavRoot.BOT
                activeModuleSection = null
            }
            StudioDashboardSection.CUSTOM_COMMANDS -> {
                currentRoot = StudioNavRoot.COMMANDS
                activeModuleSection = null
            }
            else -> {
                currentRoot = StudioNavRoot.MODULES
                activeModuleSection = section
            }
        }
        scope.launch { drawerState.close() }
    }

    fun openUtilityView(viewKey: String) {
        activeModuleSection = null
        activeUtilityView = viewKey
        scope.launch { drawerState.close() }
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
        Box(modifier = Modifier.fillMaxSize()) {
            if (session.userId == null) {
                LocalAuthScreen(
                    hasExistingAccounts = hasAccounts,
                    isBusy = isBusy,
                    errorMessage = authError,
                    isDarkTheme = session.isDarkTheme,
                    onToggleTheme = viewModel::toggleDarkTheme,
                    onClearError = viewModel::clearAuthError,
                    onSignIn = viewModel::signInLocalAccount,
                    onRegister = viewModel::registerLocalAccount,
                    onGuestDemo = viewModel::enterGuestDemoMode
                )
            } else {

        // Back button closes drawer, exits utility/module overlay, or returns to Home
        if (drawerState.isOpen) {
            BackHandler { scope.launch { drawerState.close() } }
        } else if (!isWizardOpen && activeUtilityView != null) {
            BackHandler { activeUtilityView = null }
        } else if (!isWizardOpen && activeModuleSection != null) {
            BackHandler { activeModuleSection = null }
        } else if (!isWizardOpen && currentRoot != StudioNavRoot.HOME) {
            BackHandler { currentRoot = StudioNavRoot.HOME }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !isWizardOpen,
            drawerContent = {
                ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 12.dp)
                    ) {
                        Text(
                            text = activeBot?.name ?: stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                        Text(
                            text = "Bot Control, Cloud Hosting & Modules",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider()

                        Text(
                            text = "DEVELOPER TOOLS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                        NavigationDrawerItem(
                            label = { Text("Live Runtime Console") },
                            selected = activeUtilityView == "RUNTIME_CONSOLE",
                            onClick = { openUtilityView("RUNTIME_CONSOLE") },
                            icon = { Icon(Icons.Rounded.Terminal, contentDescription = "Live Runtime Console") },
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .testTag("drawer_runtime_console")
                        )
                        NavigationDrawerItem(
                            label = { Text("Connected Servers") },
                            selected = activeUtilityView == "CONNECTED_SERVERS",
                            onClick = { openUtilityView("CONNECTED_SERVERS") },
                            icon = { Icon(Icons.Rounded.Dns, contentDescription = "Connected Servers") },
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .testTag("drawer_connected_servers")
                        )

                        val grouped = remember { StudioDashboardSection.entries.groupBy { it.group } }
                        grouped.forEach { (groupName, sections) ->
                            Text(
                                text = groupName.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                            sections.forEach { sec ->
                                val isSelected = activeUtilityView == null && (
                                    (sec == StudioDashboardSection.OVERVIEW && currentRoot == StudioNavRoot.HOME) ||
                                        (sec == StudioDashboardSection.BOT_PROFILE && currentRoot == StudioNavRoot.BOT) ||
                                        (sec == StudioDashboardSection.CUSTOM_COMMANDS && currentRoot == StudioNavRoot.COMMANDS) ||
                                        (currentRoot == StudioNavRoot.MODULES && activeModuleSection == sec)
                                    )
                                NavigationDrawerItem(
                                    label = { Text(sec.title) },
                                    selected = isSelected,
                                    onClick = { openSection(sec) },
                                    icon = { Icon(iconForSection(sec), contentDescription = sec.title) },
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp)
                                        .testTag("drawer_section_${sec.key}")
                                )
                            }
                        }
                    }
                }
            }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        if (!isWizardOpen) {
                            val topTitle = when (activeUtilityView) {
                                "RUNTIME_CONSOLE" -> "Live Runtime Console"
                                "CONNECTED_SERVERS" -> "Connected Servers"
                                else -> activeModuleSection?.title
                                    ?: activeBot?.name
                                    ?: stringResource(R.string.app_name)
                            }
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background
                                ),
                                navigationIcon = {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("open_modules_drawer")
                                    ) {
                                        Icon(Icons.Rounded.Menu, contentDescription = "Open studio navigation menu")
                                    }
                                },
                                title = {
                                    if (activeModuleSection == null && activeUtilityView == null) {
                                        Box {
                                            TextButton(
                                                onClick = { if (bots.isNotEmpty()) showBotSwitcher = true },
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                                modifier = Modifier.testTag("top_bot_switcher")
                                            ) {
                                                Text(
                                                    text = topTitle,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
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
                                    } else {
                                        Text(
                                            text = topTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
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
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                StudioNavRoot.entries.forEach { tab ->
                                    val selected = activeUtilityView == null && currentRoot == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            activeUtilityView = null
                                            currentRoot = tab
                                            if (tab != StudioNavRoot.MODULES) activeModuleSection = null
                                            else if (selected) activeModuleSection = null
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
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
                                StudioNavRoot.entries.forEach { tab ->
                                    val selected = activeUtilityView == null && currentRoot == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            activeUtilityView = null
                                            currentRoot = tab
                                            if (tab != StudioNavRoot.MODULES) activeModuleSection = null
                                            else if (selected) activeModuleSection = null
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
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
                                    onExportNodeJs = viewModel::exportNodeJsBundle,
                                    onCreateBotWithStyle = { name, desc, prefix, style, rexAvatarId, starterCsv, onCreated ->
                                        viewModel.createBotWithStyle(name, desc, prefix, style, rexAvatarId, starterCsv) { newId ->
                                            isWizardCreatingNew = false
                                            onCreated(newId)
                                        }
                                    }
                                )
                            } else if (activeUtilityView == "RUNTIME_CONSOLE") {
                                RuntimeConsoleScreen(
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
                            } else if (activeUtilityView == "CONNECTED_SERVERS") {
                                ServerManagementScreen(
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
                            } else {
                                when (currentRoot) {
                                    StudioNavRoot.HOME -> RenderDashboardSection(
                                        section = StudioDashboardSection.OVERVIEW,
                                        viewModel = viewModel,
                                        activeBot = activeBot,
                                        onStartBot = { startBotWithNotificationCheck(it) },
                                        onOpenWizard = { createNew ->
                                            isWizardCreatingNew = createNew
                                            isWizardOpen = true
                                        },
                                        onOpenModulesDirectory = {
                                            currentRoot = StudioNavRoot.MODULES
                                            activeModuleSection = null
                                        },
                                        onNavigateSection = { openSection(it) }
                                    )

                                    StudioNavRoot.BOT -> BotControlCenterScreen(
                                        bot = activeBot,
                                        credential = activeCredential,
                                        runtime = activeBot?.let { runtimeStates[it.id] },
                                        isBusy = isBusy,
                                        focusPresenceOnly = false,
                                        onStartBot = { startBotWithNotificationCheck(it) },
                                        onStopBot = viewModel::stopBot,
                                        onRestartBot = viewModel::restartBot,
                                        onSaveAndSyncProfile = { bot, name, desc, prefix, avData, banData, localAv, localBan ->
                                            viewModel.updateBotProfileAndSyncDiscord(
                                                bot = bot,
                                                newName = name,
                                                newDescription = desc,
                                                newPrefix = prefix,
                                                avatarDataUri = avData,
                                                bannerDataUri = banData,
                                                localAvatarUri = localAv,
                                                localBannerUri = localBan,
                                                pushToDiscordApi = true
                                            )
                                        },
                                        onUpdatePresenceLive = viewModel::updateBotPresenceLive,
                                        onOpenWizard = {
                                            isWizardCreatingNew = activeBot == null
                                            isWizardOpen = true
                                        },
                                        onOpenCloudHosting = { openSection(StudioDashboardSection.CLOUD_HOSTING) }
                                    )

                                    StudioNavRoot.COMMANDS -> {
                                        val bot = activeBot
                                        if (bot == null) {
                                            EmptyBotModulePrompt(
                                                sectionTitle = "Command Builder",
                                                onCreateClick = {
                                                    isWizardCreatingNew = true
                                                    isWizardOpen = true
                                                }
                                            )
                                        } else {
                                            CommandBuilderScreen(
                                                bot = bot,
                                                commands = activeCommands,
                                                isBusy = isBusy,
                                                onSaveCommand = viewModel::saveCommand,
                                                onDeleteCommand = { cid, cname -> viewModel.deleteCommand(bot.id, cid, cname) },
                                                onSyncSlashCommands = { viewModel.syncSlashCommandsToDiscord(bot.id) }
                                            )
                                        }
                                    }

                                    StudioNavRoot.MODULES -> {
                                        val selectedMod = activeModuleSection
                                        if (selectedMod == null) {
                                            ModulesDirectoryScreen(
                                                activeBotName = activeBot?.name ?: "your bot",
                                                onSelectSection = { openSection(it) }
                                            )
                                        } else {
                                            RenderDashboardSection(
                                                section = selectedMod,
                                                viewModel = viewModel,
                                                activeBot = activeBot,
                                                onStartBot = { startBotWithNotificationCheck(it) },
                                                onOpenWizard = { createNew ->
                                                    isWizardCreatingNew = createNew
                                                    isWizardOpen = true
                                                },
                                                onOpenModulesDirectory = { activeModuleSection = null },
                                                onNavigateSection = { openSection(it) }
                                            )
                                        }
                                    }

                                    StudioNavRoot.SETTINGS -> StudioSettingsHubScreen(
                                        activeBot = activeBot,
                                        credential = activeCredential,
                                        isDarkTheme = session.isDarkTheme,
                                        activePlanTier = vipSubscription?.planTier ?: "FREE",
                                        isBusy = isBusy,
                                        onToggleDarkTheme = viewModel::toggleDarkTheme,
                                        onOpenSection = { openSection(it) },
                                        onOpenRuntimeConsole = { openUtilityView("RUNTIME_CONSOLE") },
                                        onOpenServers = { openUtilityView("CONNECTED_SERVERS") },
                                        onOpenWizard = {
                                            isWizardCreatingNew = activeBot == null
                                            isWizardOpen = true
                                        },
                                        onExportNodeJs = { activeBot?.let { viewModel.exportNodeJsBundle(it.id) } },
                                        onSignOut = viewModel::signOut
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
            }

            AnimatedVisibility(
                visible = showSplash,
                exit = fadeOut(animationSpec = tween(350))
            ) {
                ReXTerSplashOverlay()
            }
        }
    }
}

@Composable
private fun ReXTerSplashOverlay() {
    var scaleUp by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (scaleUp) 1f else 0.78f,
        animationSpec = tween(650),
        label = "rexter_splash_scale"
    )
    LaunchedEffect(Unit) { scaleUp = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.scale(scale)
        ) {
            RexMascotCrest(
                preset = ReXTerPresets.twentyRexAvatars.first(),
                size = 96.dp
            )
            Text(
                text = "ReXTer",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Loading Studio Workspace...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
