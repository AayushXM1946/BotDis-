package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.BotCredentialEntity
import com.example.data.local.BotProjectEntity
import com.example.data.local.CloudDeploymentEntity
import com.example.data.local.HostingPlanEntity
import com.example.hosting.CloudTerminalLogLine
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.StudioTheme

/**
 * 24/7 Cloud Bot Hosting Control Plane & 8-Step Deployment Wizard.
 * Connects over HTTPS to the containerized `hosting-agent.js` included in the exported bundle.
 * Never claims the bot is online when unconfigured or disconnected.
 */
@Composable
fun CloudHostingScreen(
    bot: BotProjectEntity?,
    credential: BotCredentialEntity?,
    deployment: CloudDeploymentEntity?,
    plans: List<HostingPlanEntity>,
    terminalLogs: List<CloudTerminalLogLine>,
    isBusy: Boolean,
    onSaveSetup: (
        botId: Long,
        endpointUrl: String,
        rawApiSecret: String?,
        region: String,
        planTier: String,
        envVarsJson: String,
        autoRecovery: Boolean,
        maxRestartsPerHour: Int
    ) -> Unit,
    onDeploy: (Long) -> Unit,
    onLifecycleCommand: (botId: Long, action: String) -> Unit,
    onRefreshLogs: (Long) -> Unit,
    onBackupConfig: (Long) -> Unit,
    onExportDockerBundle: (Long) -> Unit
) {
    if (bot == null) {
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            item {
                StudioCard {
                    Text("Select a Bot First", style = MaterialTheme.typography.titleLarge)
                    Text("Create or select a Discord bot project to configure 24/7 cloud container hosting.")
                }
            }
        }
        return
    }

    val dep = deployment ?: CloudDeploymentEntity(botId = bot.id)
    val plan = plans.firstOrNull { it.tierCode == dep.planTier } ?: plans.firstOrNull()
    val ramLimit = plan?.ramMb ?: 256
    val storageLimit = plan?.storageMb ?: 512
    val netLimit = plan?.networkBandwidthMb ?: 2048

    var showWizard by remember { mutableStateOf(false) }
    var wizardStep by remember { mutableIntStateOf(1) }

    var endpointUrl by remember(dep) { mutableStateOf(dep.hostingEndpointUrl) }
    var apiSecret by remember { mutableStateOf("") }
    var region by remember(dep) { mutableStateOf(dep.region) }
    var planTier by remember(dep) { mutableStateOf(dep.planTier) }
    var envVars by remember(dep) { mutableStateOf(dep.envVarsJson) }
    var autoRecovery by remember(dep) { mutableStateOf(dep.autoRecoveryEnabled) }
    var maxRestarts by remember(dep) { mutableStateOf(dep.maxRestartsPerHour.toString()) }

    var logFilter by remember { mutableStateOf("ALL") }
    var logSearch by remember { mutableStateOf("") }

    val filteredLogs = remember(terminalLogs, logFilter, logSearch) {
        terminalLogs.filter { line ->
            (logFilter == "ALL" || line.level.equals(logFilter, ignoreCase = true)) &&
                (logSearch.isBlank() || line.message.contains(logSearch, ignoreCase = true))
        }
    }

    if (showWizard) {
        CloudDeployWizardDialog(
            step = wizardStep,
            bot = bot,
            credential = credential,
            endpointUrl = endpointUrl,
            apiSecret = apiSecret,
            region = region,
            planTier = planTier,
            plans = plans,
            envVars = envVars,
            deploymentStatus = dep.status,
            lastError = dep.lastError,
            onStepChange = { wizardStep = it },
            onEndpointChange = { endpointUrl = it },
            onSecretChange = { apiSecret = it },
            onRegionChange = { region = it },
            onPlanChange = { planTier = it },
            onEnvChange = { envVars = it },
            onSaveAndVerify = {
                onSaveSetup(
                    bot.id, endpointUrl, apiSecret.takeIf { it.isNotBlank() },
                    region, planTier, envVars, autoRecovery,
                    maxRestarts.toIntOrNull()?.coerceIn(1, 30) ?: 5
                )
            },
            onTriggerDeploy = { onDeploy(bot.id) },
            onVerifyGateway = { onRefreshLogs(bot.id) },
            onDismiss = { showWizard = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "24/7 Cloud Hosting",
                subtitle = "Containerized remote runtime with auto crash recovery, CPU/RAM meters, and real-time logs.",
                trailing = {
                    Button(
                        onClick = { wizardStep = 1; showWizard = true },
                        modifier = Modifier.testTag("open_cloud_wizard_btn")
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("8-Step Wizard")
                    }
                }
            )
        }

        // Honest Connection & 24/7 Status Banner
        item {
            val isOnline = dep.status == "ONLINE"
            StudioCard(
                borderColor = if (isOnline) StudioTheme.colors.online else StudioTheme.colors.cardBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = if (isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (isOnline) StudioTheme.colors.online else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column {
                            Text(
                                text = "Cloud Container: ${dep.status}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (dep.hostingEndpointUrl.isBlank()) {
                                    "Unconfigured — deploy Docker/Node package & connect HTTPS endpoint"
                                } else {
                                    "${dep.region} • Plan ${dep.planTier} • Restarts: ${dep.restartCount}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    CodePill(dep.planTier)
                }

                if (dep.lastRestartAt != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Last restart: ${formatTimestampShort(dep.lastRestartAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!dep.lastError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small) {
                        Text(
                            dep.lastError,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onDeploy(bot.id) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("cloud_deploy_btn")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Deploy")
                    }
                    OutlinedButton(
                        onClick = { onRefreshLogs(bot.id) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync Status")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { onLifecycleCommand(bot.id, "start") },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Text("Start")
                    }
                    OutlinedButton(
                        onClick = { onLifecycleCommand(bot.id, "stop") },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null)
                        Text("Stop")
                    }
                    OutlinedButton(
                        onClick = { onLifecycleCommand(bot.id, "restart") },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                        Text("Restart")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onBackupConfig(bot.id) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Backup")
                    }
                    OutlinedButton(
                        onClick = { onExportDockerBundle(bot.id) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Docker ZIP")
                    }
                }
            }
        }

        // Resource Allocation & Live Telemetry Meters
        item {
            StudioCard {
                Text("Container Resources (${dep.planTier} Quota)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(10.dp))
                ResourceMeterRow("CPU Usage", "${dep.cpuUsagePercent}%", (dep.cpuUsagePercent / 100f).coerceIn(0f, 1f))
                Spacer(modifier = Modifier.height(8.dp))
                ResourceMeterRow("Memory (RAM)", "${dep.ramUsageMb} / $ramLimit MB", (dep.ramUsageMb.toFloat() / ramLimit.coerceAtLeast(1)).coerceIn(0f, 1f))
                Spacer(modifier = Modifier.height(8.dp))
                ResourceMeterRow("Storage", "${dep.storageUsageMb} / $storageLimit MB", (dep.storageUsageMb.toFloat() / storageLimit.coerceAtLeast(1)).coerceIn(0f, 1f))
                Spacer(modifier = Modifier.height(8.dp))
                ResourceMeterRow("Network Bandwidth", "${dep.networkUsageMb} / $netLimit MB", (dep.networkUsageMb.toFloat() / netLimit.coerceAtLeast(1)).coerceIn(0f, 1f))
            }
        }

        // Crash Recovery & Endpoint Configuration
        item {
            StudioCard {
                Text("Cloud Control Plane & Crash Recovery", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = endpointUrl,
                    onValueChange = { endpointUrl = it },
                    label = { Text("HTTPS Cloud Agent URL (from Docker/Render/VPS)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("cloud_endpoint_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiSecret,
                    onValueChange = { apiSecret = it },
                    label = { Text(if (dep.maskedApiSecret.isNotBlank()) "Hosting Secret (${dep.maskedApiSecret})" else "HOSTING_AGENT_API_SECRET") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automatic Crash Recovery", style = MaterialTheme.typography.titleSmall)
                        Text("Auto-restart worker with loop guard if bot crashes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = autoRecovery, onCheckedChange = { autoRecovery = it })
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = maxRestarts,
                    onValueChange = { maxRestarts = it.filter(Char::isDigit) },
                    label = { Text("Max Auto-Restarts / Hour (Loop Guard)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onSaveSetup(
                            bot.id, endpointUrl, apiSecret.takeIf { it.isNotBlank() },
                            region, planTier, envVars, autoRecovery,
                            maxRestarts.toIntOrNull()?.coerceIn(1, 30) ?: 5
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_cloud_endpoint_btn")
                ) {
                    Text("Save & Test Cloud Connection")
                }
            }
        }

        // Terminal Log Viewer
        item {
            StudioCard {
                Text("Cloud Terminal Logs (${filteredLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALL", "INFO", "GATEWAY", "WARN", "ERROR").forEach { lvl ->
                        FilterChip(selected = logFilter == lvl, onClick = { logFilter = lvl }, label = { Text(lvl) })
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = logSearch,
                    onValueChange = { logSearch = it },
                    label = { Text("Search logs...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (filteredLogs.isEmpty()) {
                    Text(
                        "No remote terminal logs loaded yet. Connect your HTTPS hosting agent and tap Sync Status.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    filteredLogs.takeLast(30).reversed().forEach { line ->
                        Text(
                            "[${line.level}] ${line.message}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (line.level == "ERROR") StudioTheme.colors.dnd else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun ResourceMeterRow(label: String, valueText: String, progress: Float) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun CloudDeployWizardDialog(
    step: Int,
    bot: BotProjectEntity,
    credential: BotCredentialEntity?,
    endpointUrl: String,
    apiSecret: String,
    region: String,
    planTier: String,
    plans: List<HostingPlanEntity>,
    envVars: String,
    deploymentStatus: String,
    lastError: String?,
    onStepChange: (Int) -> Unit,
    onEndpointChange: (String) -> Unit,
    onSecretChange: (String) -> Unit,
    onRegionChange: (String) -> Unit,
    onPlanChange: (String) -> Unit,
    onEnvChange: (String) -> Unit,
    onSaveAndVerify: () -> Unit,
    onTriggerDeploy: () -> Unit,
    onVerifyGateway: () -> Unit,
    onDismiss: () -> Unit
) {
    val titles = listOf(
        "1. Select Bot Project",
        "2. Connect Discord Token",
        "3. Select Hosting Region",
        "4. Select Resource Plan",
        "5. Env Vars & Endpoint",
        "6. Deploy to Cloud Container",
        "7. Verify Discord Gateway",
        "8. Live 24/7 Hosting Status"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(titles.getOrElse(step - 1) { "Cloud Wizard" }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(progress = { step / 8f }, modifier = Modifier.fillMaxWidth())
                when (step) {
                    1 -> Text("Selected Bot: ${bot.name} (Prefix: ${bot.commandPrefix}).")
                    2 -> Text(
                        if (credential != null) "Encrypted Token Ready: @${credential.verifiedUsername} (App ${credential.applicationId})."
                        else "No token linked yet — connect your token in Bot Setup before deploying."
                    )
                    3 -> {
                        Text("Choose nearest Discord Gateway region:")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("us-east", "us-west", "eu-central", "ap-southeast")) { r ->
                                FilterChip(selected = region == r, onClick = { onRegionChange(r) }, label = { Text(r) })
                            }
                        }
                    }
                    4 -> {
                        Text("Choose container quota tier:")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(plans) { p ->
                                FilterChip(selected = planTier == p.tierCode, onClick = { onPlanChange(p.tierCode) }, label = { Text("${p.tierCode} (${p.ramMb}MB)") })
                            }
                        }
                    }
                    5 -> {
                        OutlinedTextField(value = endpointUrl, onValueChange = onEndpointChange, label = { Text("HTTPS Hosting Agent URL") }, singleLine = true)
                        OutlinedTextField(value = apiSecret, onValueChange = onSecretChange, label = { Text("API Secret") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                        OutlinedTextField(value = envVars, onValueChange = onEnvChange, label = { Text("Extra Env JSON") }, singleLine = true)
                    }
                    6 -> {
                        Text("Save connection & push bot bundle to $region container.")
                        Button(onClick = { onSaveAndVerify(); onTriggerDeploy() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Save & Deploy Container")
                        }
                    }
                    7 -> {
                        Text("Poll live container health and Discord WebSocket readiness.")
                        OutlinedButton(onClick = onVerifyGateway, modifier = Modifier.fillMaxWidth()) {
                            Text("Verify Live Gateway & Logs")
                        }
                    }
                    8 -> {
                        Text("Current Cloud Status: $deploymentStatus")
                        if (!lastError.isNullOrBlank()) Text("Notice: $lastError", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            if (step < 8) {
                Button(onClick = { onStepChange(step + 1) }) { Text("Next") }
            } else {
                Button(onClick = onDismiss) { Text("Finish") }
            }
        },
        dismissButton = {
            if (step > 1) {
                TextButton(onClick = { onStepChange(step - 1) }) { Text("Back") }
            } else {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
