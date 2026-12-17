package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BotProjectEntity
import com.example.data.local.BotTemplateEntity
import com.example.data.model.ReXTerPresets
import com.example.ui.components.BotAvatarView
import com.example.ui.components.CodePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard

@Composable
fun ExploreTemplatesScreen(
    activeBot: BotProjectEntity?,
    templates: List<BotTemplateEntity>,
    isBusy: Boolean,
    onUseTemplate: (BotTemplateEntity) -> Unit,
    onPublishActiveBot: () -> Unit,
    onLikeTemplate: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf("ALL") }

    val filtered = remember(templates, searchQuery, selectedStyle) {
        val q = searchQuery.trim()
        templates.filter { tpl ->
            val styleOk = selectedStyle == "ALL" || tpl.style.equals(selectedStyle, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                tpl.name.contains(q, ignoreCase = true) ||
                tpl.description.contains(q, ignoreCase = true) ||
                tpl.makerName.contains(q, ignoreCase = true) ||
                tpl.commandsCsv.contains(q, ignoreCase = true)
            styleOk && queryOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Explore Bot Templates",
                subtitle = "Launch ready-made Gaming, Music, Study, Moderation, Economy, or AI bots in 1 tap.",
                trailing = {
                    OutlinedButton(
                        onClick = onPublishActiveBot,
                        enabled = activeBot != null && !isBusy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("publish_template_button")
                    ) {
                        Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Publish")
                    }
                }
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search templates (e.g. Music, Study, Economy)") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedStyle == "ALL",
                        onClick = { selectedStyle = "ALL" },
                        label = { Text("All (${templates.size})") }
                    )
                }
                items(ReXTerPresets.botStyles) { style ->
                    FilterChip(
                        selected = selectedStyle == style.key,
                        onClick = { selectedStyle = style.key },
                        label = { Text(style.label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        text = "No templates match \"$searchQuery\". Try clearing filters or publish your own active bot!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { tpl ->
                val starterCmds = remember(tpl.commandsCsv) {
                    tpl.commandsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                }
                StudioCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("template_card_${tpl.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BotAvatarView(
                            avatarUrl = "${ReXTerPresets.AVATAR_URI_PREFIX}${tpl.avatarPresetId}",
                            botName = tpl.name,
                            size = 50.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tpl.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (tpl.isFeatured) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = "Featured template",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "by ${tpl.makerName} • Prefix `${tpl.prefix}`",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        CodePill(tpl.style)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = tpl.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (starterCmds.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(starterCmds.take(6)) { cmd ->
                                CodePill("/$cmd")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onLikeTemplate(tpl.id) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("like_template_${tpl.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = "Like ${tpl.name}",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("${tpl.likesCount}")
                        }

                        Text(
                            text = "${tpl.usesCount} uses",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )

                        Button(
                            onClick = { onUseTemplate(tpl) },
                            enabled = !isBusy,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("use_template_${tpl.id}")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Use This Template")
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
