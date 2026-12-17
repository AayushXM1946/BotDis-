package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiGeneratedBotBlueprint
import com.example.data.local.BotProjectEntity
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.parseComposeColor
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudioTheme

private val AI_EXAMPLE_PROMPTS = listOf(
    "Welcome + Auto-Role" to "Make a community bot that welcomes new members with a cyan embed, assigns a Member role, and has /rules and /suggest.",
    "Legal Music Bot" to "Build a music bot with /play, /queue, /nowplaying, /skip, /volume, and DJ role checks using legal audio streams.",
    "Moderation Shield" to "Create an anti-spam moderation bot that filters invite links, warns spammers, and supports /warn, /timeout, /clear, and /slowmode.",
    "Economy & Mini-Games" to "Make a fun gaming bot with /daily, /balance, /work, /slots, /rps, and /trivia with coin rewards."
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiBuilderScreen(
    activeBot: BotProjectEntity?,
    prompt: String,
    generatedCode: String,
    blueprint: AiGeneratedBotBlueprint?,
    errorMessage: String?,
    isStreaming: Boolean,
    isBusy: Boolean,
    onPromptChange: (String) -> Unit,
    onGenerate: (String) -> Unit,
    onFixCode: (String) -> Unit,
    onDeployToActiveBot: () -> Unit,
    onOpenWizard: () -> Unit
) {
    val context = LocalContext.current
    var showFixDialog by remember { mutableStateOf(false) }
    var fixNote by remember { mutableStateOf("") }
    var copiedNotice by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 132.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_rexter_hero_1797491900079),
                    contentDescription = "ReXTer AI Bot Builder banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xEE081018), Color(0xCC0A1624), Color(0x5500FFFF))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "GEMINI AI BOT BUILDER",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF00FFFF),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Describe Your Bot. Deploy in Seconds.",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (activeBot != null) "Target project: ${activeBot.name} (${activeBot.style})" else "Generate discord.js v14 code & commands with Gemini",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD6E4F0)
                    )
                }
            }
        }

        item {
            StudioCard {
                SectionHeader(
                    title = "1. Prompt ReXTer AI",
                    subtitle = "Pick a starter idea or write your own bot behavior."
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AI_EXAMPLE_PROMPTS.forEach { (chipLabel, fullPrompt) ->
                        AssistChip(
                            onClick = { onPromptChange(fullPrompt) },
                            label = { Text(chipLabel) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = prompt,
                    onValueChange = onPromptChange,
                    label = { Text("Describe your bot...") },
                    placeholder = { Text("e.g., Make a bot that welcomes members, awards XP, and plays legal music streams") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_prompt_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { copiedNotice = false; onGenerate(prompt) },
                    enabled = !isStreaming && !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("ai_generate_button")
                ) {
                    if (isStreaming) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Streaming discord.js Code...")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Bot Code")
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "AI generation warning",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        if (generatedCode.isNotBlank()) {
            item {
                StudioCard(containerColor = StudioTheme.colors.codeSurface) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "discord.js v14 Code Preview",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${generatedCode.lines().size} lines • token-safe env config",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("ReXTer AI Bot Code", generatedCode))
                                    copiedNotice = true
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy JS code", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (copiedNotice) "Copied" else "Copy")
                            }
                            OutlinedButton(
                                onClick = { showFixDialog = true },
                                enabled = !isStreaming,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("ai_fix_button")
                            ) {
                                Icon(Icons.Rounded.Build, contentDescription = "Fix code with AI", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Fix")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .padding(12.dp)
                            .horizontalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = generatedCode.take(4000),
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        if (blueprint != null) {
            item {
                val accent = parseComposeColor(blueprint.embedColorHex, fallback = Color(0xFF00FFFF))
                StudioCard {
                    Text(
                        text = "LIVE DISCORD EMBED PREVIEW",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioTheme.colors.codeSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(108.dp)
                                .background(accent)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = blueprint.previewTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                CodePill(blueprint.botStyle)
                            }
                            Text(
                                text = blueprint.previewBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Made by ReXTer",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (blueprint.suggestedCommands.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Generated Slash Commands (${blueprint.suggestedCommands.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            blueprint.suggestedCommands.forEach { cmd ->
                                CodePill("/${cmd.name} • ${cmd.category}")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    if (activeBot != null) {
                        Button(
                            onClick = onDeployToActiveBot,
                            enabled = !isStreaming && !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("ai_deploy_button")
                        ) {
                            Icon(Icons.Rounded.RocketLaunch, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("1-Tap Deploy to ${activeBot.name}")
                        }
                    } else {
                        OutlinedButton(
                            onClick = onOpenWizard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Create a Bot Project First to Deploy")
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showFixDialog) {
        AlertDialog(
            onDismissRequest = { showFixDialog = false },
            title = { Text("Fix Code with ReXTer AI") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Describe any error or issue (or leave blank for a full syntax & Discord.js v14 check).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = fixNote,
                        onValueChange = { fixNote = it },
                        label = { Text("Error details (optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFixDialog = false
                        onFixCode(fixNote)
                        fixNote = ""
                    }
                ) {
                    Text("Fix Code")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFixDialog = false }) { Text("Cancel") }
            }
        )
    }
}
