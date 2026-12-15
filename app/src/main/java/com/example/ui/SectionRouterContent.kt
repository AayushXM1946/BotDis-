package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BotProjectEntity
import com.example.data.model.StudioDashboardSection
import com.example.ui.components.StudioCard
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AutomationBuilderScreen
import com.example.ui.screens.AutoresponderScreen
import com.example.ui.screens.BotSettingsPermissionsScreen
import com.example.ui.screens.CommandBuilderScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmbedBuilderScreen
import com.example.ui.screens.GiveawaysScreen
import com.example.ui.screens.LevelingScreen
import com.example.ui.screens.LoggingScreen
import com.example.ui.screens.MusicStudioScreen
import com.example.ui.screens.PollsEngagementScreen
import com.example.ui.screens.RolePanelsScreen
import com.example.ui.screens.ServerStatsAndModulesScreen
import com.example.ui.screens.TicketsScreen
import com.example.ui.screens.WelcomeModerationScreen

/**
 * Renders the dedicated configuration page for each of the 19 StudioDashboardSection modules.
 */
@Composable
fun RenderDashboardSection(
    section: StudioDashboardSection,
    viewModel: StudioViewModel,
    activeBot: BotProjectEntity?,
    onStartBot: (Long) -> Unit,
    onOpenWizard: (createNew: Boolean) -> Unit,
    onOpenModulesDirectory: () -> Unit
) {
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val bots by viewModel.bots.collectAsStateWithLifecycle()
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
    val globalLogs by viewModel.globalRecentLogs.collectAsStateWithLifecycle()
    val runtimeStates by viewModel.runtimeStates.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val rolePanels by viewModel.activeRolePanels.collectAsStateWithLifecycle()
    val autoresponders by viewModel.activeAutoresponders.collectAsStateWithLifecycle()
    val leveling by viewModel.activeLeveling.collectAsStateWithLifecycle()
    val leaderboard by viewModel.activeLeaderboard.collectAsStateWithLifecycle()
    val logging by viewModel.activeLogging.collectAsStateWithLifecycle()
    val musicConfig by viewModel.activeMusicConfig.collectAsStateWithLifecycle()
    val playlists by viewModel.activePlaylists.collectAsStateWithLifecycle()
    val guildQueues by viewModel.guildMusicQueues.collectAsStateWithLifecycle()
    val ticketConfig by viewModel.activeTicketConfig.collectAsStateWithLifecycle()
    val tickets by viewModel.activeTickets.collectAsStateWithLifecycle()
    val giveaways by viewModel.activeGiveaways.collectAsStateWithLifecycle()
    val polls by viewModel.activePolls.collectAsStateWithLifecycle()
    val suggestions by viewModel.activeSuggestions.collectAsStateWithLifecycle()
    val permissionProfile by viewModel.activePermissionProfile.collectAsStateWithLifecycle()
    val serverModuleConfigs by viewModel.activeServerModuleConfigs.collectAsStateWithLifecycle()

    if (section == StudioDashboardSection.OVERVIEW) {
        DashboardScreen(
            user = user,
            bots = bots,
            activeBotId = activeBot?.id,
            credentialsByBot = allCredentials,
            runtimeStates = runtimeStates,
            totalServers = ownerTotalServers,
            totalCommandsExecuted = ownerTotalCommands,
            recentLogs = globalLogs,
            onQuickCreateBot = { onOpenWizard(true) },
            onSelectBot = viewModel::selectBot,
            onOpenWizardForBot = { id ->
                viewModel.selectBot(id)
                onOpenWizard(false)
            },
            onOpenBuilders = onOpenModulesDirectory,
            onStartBot = onStartBot,
            onStopBot = viewModel::stopBot,
            onDeleteBot = viewModel::deleteBot
        )
        return
    }

    if (section == StudioDashboardSection.ANALYTICS) {
        AnalyticsScreen(
            bot = activeBot,
            runtime = activeBot?.let { runtimeStates[it.id] },
            commandsExecuted = activeCommandCount,
            activeServersCount = activeServers.size,
            activeUsersCount = activeUsersCount,
            errorCount = activeErrorCount,
            topCommands = topCommands,
            recentEvents = recentAnalytics
        )
        return
    }

    val bot = activeBot
    if (bot == null) {
        EmptyBotModulePrompt(
            sectionTitle = section.title,
            onCreateClick = { onOpenWizard(true) }
        )
        return
    }

    when (section) {
        StudioDashboardSection.WELCOME -> WelcomeModerationScreen(
            bot = bot,
            servers = activeServers,
            welcomeConfig = activeWelcome,
            moderationConfig = activeModeration,
            warnings = activeWarnings,
            onUpdateBot = viewModel::updateBot,
            onSaveWelcome = viewModel::saveWelcome,
            onSaveModeration = viewModel::saveModeration,
            onExecuteManualAction = { gid, uid, act, reason, mins ->
                viewModel.executeManualModerationAction(bot.id, gid, uid, act, reason, mins)
            },
            onAddWarning = { gid, uid, uname, reason -> viewModel.addManualWarning(bot.id, gid, uid, uname, reason) },
            onRemoveWarning = viewModel::removeWarning,
            initialMode = 0
        )
        StudioDashboardSection.AUTO_MODERATION -> WelcomeModerationScreen(
            bot = bot,
            servers = activeServers,
            welcomeConfig = activeWelcome,
            moderationConfig = activeModeration,
            warnings = activeWarnings,
            onUpdateBot = viewModel::updateBot,
            onSaveWelcome = viewModel::saveWelcome,
            onSaveModeration = viewModel::saveModeration,
            onExecuteManualAction = { gid, uid, act, reason, mins ->
                viewModel.executeManualModerationAction(bot.id, gid, uid, act, reason, mins)
            },
            onAddWarning = { gid, uid, uname, reason -> viewModel.addManualWarning(bot.id, gid, uid, uname, reason) },
            onRemoveWarning = viewModel::removeWarning,
            initialMode = 1
        )
        StudioDashboardSection.MODERATION -> WelcomeModerationScreen(
            bot = bot,
            servers = activeServers,
            welcomeConfig = activeWelcome,
            moderationConfig = activeModeration,
            warnings = activeWarnings,
            onUpdateBot = viewModel::updateBot,
            onSaveWelcome = viewModel::saveWelcome,
            onSaveModeration = viewModel::saveModeration,
            onExecuteManualAction = { gid, uid, act, reason, mins ->
                viewModel.executeManualModerationAction(bot.id, gid, uid, act, reason, mins)
            },
            onAddWarning = { gid, uid, uname, reason -> viewModel.addManualWarning(bot.id, gid, uid, uname, reason) },
            onRemoveWarning = viewModel::removeWarning,
            initialMode = 2
        )
        StudioDashboardSection.REACTION_ROLES -> RolePanelsScreen(
            bot = bot,
            servers = activeServers,
            panels = rolePanels,
            isReactionMode = true,
            isBusy = isBusy,
            onSavePanel = viewModel::saveRolePanel,
            onDeletePanel = viewModel::deleteRolePanel,
            onPublishLive = viewModel::publishRolePanelLive
        )
        StudioDashboardSection.BUTTON_ROLES -> RolePanelsScreen(
            bot = bot,
            servers = activeServers,
            panels = rolePanels,
            isReactionMode = false,
            isBusy = isBusy,
            onSavePanel = viewModel::saveRolePanel,
            onDeletePanel = viewModel::deleteRolePanel,
            onPublishLive = viewModel::publishRolePanelLive
        )
        StudioDashboardSection.LEVELING -> LevelingScreen(
            bot = bot,
            config = leveling,
            leaderboard = leaderboard,
            onSaveConfig = viewModel::saveLevelingConfig,
            onResetLeaderboard = { viewModel.resetLeaderboard(bot.id) }
        )
        StudioDashboardSection.CUSTOM_COMMANDS -> CommandBuilderScreen(
            bot = bot,
            commands = activeCommands,
            isBusy = isBusy,
            onSaveCommand = viewModel::saveCommand,
            onDeleteCommand = { cid, cname -> viewModel.deleteCommand(bot.id, cid, cname) },
            onSyncSlashCommands = { viewModel.syncSlashCommandsToDiscord(bot.id) }
        )
        StudioDashboardSection.AUTORESPONDER -> AutoresponderScreen(
            bot = bot,
            autoresponders = autoresponders,
            onSave = viewModel::saveAutoresponder,
            onDelete = viewModel::deleteAutoresponder
        )
        StudioDashboardSection.LOGGING -> LoggingScreen(
            bot = bot,
            config = logging,
            isBusy = isBusy,
            onSaveConfig = viewModel::saveLoggingConfig,
            onPublishRulesLive = { chId, rules -> viewModel.publishServerRulesLive(bot.id, chId, rules) }
        )
        StudioDashboardSection.MUSIC -> MusicStudioScreen(
            bot = bot,
            servers = activeServers,
            config = musicConfig,
            playlists = playlists,
            guildQueues = guildQueues,
            musicEngine = viewModel.musicEngine,
            isBusy = isBusy,
            onPlayUrl = viewModel::musicPlayUrl,
            onSendNowPlaying = { gid, chId -> viewModel.sendNowPlayingToDiscord(bot.id, gid, chId) },
            onSaveConfig = viewModel::saveMusicConfig,
            onSavePlaylist = viewModel::savePlaylist,
            onDeletePlaylist = viewModel::deletePlaylist
        )
        StudioDashboardSection.TICKETS -> TicketsScreen(
            bot = bot,
            config = ticketConfig,
            tickets = tickets,
            isBusy = isBusy,
            onSaveConfig = viewModel::saveTicketConfig,
            onPublishPanelLive = viewModel::publishTicketPanelLive,
            onAssignStaff = viewModel::assignTicketStaff,
            onCloseOrReopen = viewModel::closeOrReopenTicket,
            onDeleteTicket = viewModel::deleteTicket
        )
        StudioDashboardSection.GIVEAWAYS -> GiveawaysScreen(
            bot = bot,
            giveaways = giveaways,
            isBusy = isBusy,
            onCreateAndPublish = viewModel::createAndPublishGiveaway,
            onFinishOrReroll = viewModel::finishOrRerollGiveaway,
            onDeleteGiveaway = viewModel::deleteGiveaway
        )
        StudioDashboardSection.POLLS -> PollsEngagementScreen(
            bot = bot,
            polls = polls,
            suggestions = suggestions,
            isBusy = isBusy,
            onCreatePoll = viewModel::createAndPublishPoll,
            onDeletePoll = viewModel::deletePoll,
            onPublishAnnouncement = { ch, t, body, col -> viewModel.publishAnnouncementLive(bot.id, ch, t, body, col) },
            onUpdateSuggestionStatus = viewModel::updateSuggestionStatus,
            onDeleteSuggestion = viewModel::deleteSuggestion
        )
        StudioDashboardSection.SERVER_STATS -> ServerStatsAndModulesScreen(
            bot = bot,
            servers = activeServers,
            moduleConfigs = serverModuleConfigs,
            isBusy = isBusy,
            onSyncServers = { viewModel.syncDiscordServers(bot.id) },
            onToggleModule = { gid, mod, en -> viewModel.setServerModuleEnabled(bot.id, gid, mod, en) }
        )
        StudioDashboardSection.EMBEDS -> EmbedBuilderScreen(
            bot = bot,
            servers = activeServers,
            templates = activeEmbeds,
            isBusy = isBusy,
            onSaveTemplate = viewModel::saveEmbedTemplate,
            onDeleteTemplate = viewModel::deleteEmbedTemplate,
            onSendLive = { chId, tpl -> viewModel.sendEmbedLive(bot.id, chId, tpl) }
        )
        StudioDashboardSection.AUTOMATION -> AutomationBuilderScreen(
            bot = bot,
            servers = activeServers,
            workflows = activeAutomations,
            onSaveWorkflow = viewModel::saveAutomation,
            onDeleteWorkflow = { wid, wname -> viewModel.deleteAutomation(bot.id, wid, wname) }
        )
        StudioDashboardSection.BOT_SETTINGS -> BotSettingsPermissionsScreen(
            bot = bot,
            credential = activeCredential,
            permissionProfile = permissionProfile,
            isBusy = isBusy,
            onUpdateBot = viewModel::updateBot,
            onSavePermissions = viewModel::savePermissionProfile,
            onOpenWizard = { onOpenWizard(false) },
            onSyncSlashCommands = { viewModel.syncSlashCommandsToDiscord(bot.id) },
            onExportNodeJs = { viewModel.exportNodeJsBundle(bot.id) }
        )
        StudioDashboardSection.OVERVIEW,
        StudioDashboardSection.ANALYTICS -> Unit
    }
}

@Composable
private fun EmptyBotModulePrompt(
    sectionTitle: String,
    onCreateClick: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        StudioCard {
            Text("Create a Bot to Configure $sectionTitle", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Create your first bot project with the 7-step wizard to unlock all 19 independent Discord bot modules.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(onClick = onCreateClick, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Start 7-Step Bot Wizard")
            }
        }
    }
}
