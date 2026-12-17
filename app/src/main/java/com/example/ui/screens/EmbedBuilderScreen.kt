package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.BotProjectEntity
import com.example.data.local.DiscordServerEntity
import com.example.data.local.EmbedTemplateEntity
import com.example.data.model.EmbedFieldSpec
import com.example.data.model.StudioJson
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.parseComposeColor
import com.example.ui.theme.StudioTheme

private val EMBED_COLOR_SWATCHES = listOf("#5865F2", "#23A55A", "#F0B232", "#F23F43", "#EB459E", "#00A8FC")

@Composable
fun EmbedBuilderScreen(
    bot: BotProjectEntity,
    servers: List<DiscordServerEntity>,
    templates: List<EmbedTemplateEntity>,
    isBusy: Boolean,
    onSaveTemplate: (EmbedTemplateEntity) -> Unit,
    onDeleteTemplate: (Long) -> Unit,
    onSendLive: (channelId: String, EmbedTemplateEntity) -> Unit
) {
    var editingId by remember { mutableLongStateOf(0L) }
    var templateName by remember { mutableStateOf("Announcement Embed") }
    var title by remember { mutableStateOf("Server Announcement") }
    var description by remember { mutableStateOf("Craft rich Discord embeds visually and dispatch them live to any channel.") }
    var colorHex by remember { mutableStateOf("#5865F2") }
    var authorName by remember { mutableStateOf(bot.name) }
    var authorIconUrl by remember { mutableStateOf("") }
    var thumbnailUrl by remember { mutableStateOf("") }
    var imageUrl by remember { mutableStateOf("") }
    var footerText by remember { mutableStateOf("Sent via Discord Bot Studio") }
    var showTimestamp by remember { mutableStateOf(true) }
    val fields = remember { mutableStateListOf<EmbedFieldSpec>() }

    var newFieldName by remember { mutableStateOf("") }
    var newFieldValue by remember { mutableStateOf("") }
    var newFieldInline by remember { mutableStateOf(true) }
    var targetChannelId by remember { mutableStateOf("") }

    val availableChannels = remember(servers) {
        servers.flatMap { StudioJson.decodeChannels(it.channelsJson) }
            .filter { it.type == 0 || it.type == 5 }
    }

    fun currentEntity(): EmbedTemplateEntity = EmbedTemplateEntity(
        id = editingId,
        botId = bot.id,
        templateName = templateName.trim().ifBlank { title.ifBlank { "Untitled Embed" } },
        title = title.trim(),
        description = description.trim(),
        colorHex = colorHex.trim().ifBlank { "#5865F2" },
        authorName = authorName.trim(),
        authorIconUrl = authorIconUrl.trim(),
        thumbnailUrl = thumbnailUrl.trim(),
        imageUrl = imageUrl.trim(),
        footerText = footerText.trim(),
        showTimestamp = showTimestamp,
        fieldsJson = StudioJson.encodeEmbedFields(fields.toList())
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Visual Embed Designer",
                subtitle = "Real-time Discord embed preview with live channel dispatch"
            )
        }

        // Saved Templates Strip
        if (templates.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(templates, key = { it.id }) { tpl ->
                        FilterChip(
                            selected = editingId == tpl.id,
                            onClick = {
                                editingId = tpl.id
                                templateName = tpl.templateName
                                title = tpl.title
                                description = tpl.description
                                colorHex = tpl.colorHex
                                authorName = tpl.authorName
                                authorIconUrl = tpl.authorIconUrl
                                thumbnailUrl = tpl.thumbnailUrl
                                imageUrl = tpl.imageUrl
                                footerText = tpl.footerText
                                showTimestamp = tpl.showTimestamp
                                fields.clear()
                                fields.addAll(StudioJson.decodeEmbedFields(tpl.fieldsJson))
                            },
                            label = { Text(tpl.templateName) }
                        )
                    }
                }
            }
        }

        // Real-Time Discord Embed Preview
        item {
            val accentColor = parseComposeColor(colorHex)
            StudioCard(
                containerColor = StudioTheme.colors.codeSurface,
                borderColor = StudioTheme.colors.cardBorder
            ) {
                Text("REAL-TIME DISCORD PREVIEW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(if (imageUrl.isNotBlank()) 240.dp else 160.dp)
                            .background(accentColor)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (authorName.isNotBlank()) {
                                    Text(authorName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                }
                                if (title.isNotBlank()) {
                                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                if (description.isNotBlank()) {
                                    Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (thumbnailUrl.isNotBlank()) {
                                AsyncImage(
                                    model = thumbnailUrl,
                                    contentDescription = "Embed thumbnail preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                        }

                        if (fields.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            val chunked = fields.chunked(2)
                            chunked.forEach { pair ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    pair.forEach { f ->
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(f.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            Text(f.value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }

                        if (imageUrl.isNotBlank()) {
                            AsyncImage(
                                model = imageUrl,
                                contentDescription = "Embed main image preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }

                        if (footerText.isNotBlank() || showTimestamp) {
                            Text(
                                text = listOfNotNull(
                                    footerText.takeIf { it.isNotBlank() },
                                    if (showTimestamp) "Today at Live" else null
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Editor Form
        item {
            StudioCard {
                Text("Embed Content & Styling", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(value = templateName, onValueChange = { templateName = it }, label = { Text("Template Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("embed_title_input"))
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 3, modifier = Modifier.fillMaxWidth().testTag("embed_desc_input"))
                Spacer(modifier = Modifier.height(10.dp))

                Text("Accent Color", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    EMBED_COLOR_SWATCHES.forEach { hex ->
                        val c = parseComposeColor(hex)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (colorHex.equals(hex, ignoreCase = true)) 3.dp else 1.dp,
                                    color = if (colorHex.equals(hex, ignoreCase = true)) MaterialTheme.colorScheme.onSurface else StudioTheme.colors.cardBorder,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = colorHex, onValueChange = { colorHex = it }, label = { Text("Custom Hex Color") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = authorName, onValueChange = { authorName = it }, label = { Text("Author Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = thumbnailUrl, onValueChange = { thumbnailUrl = it }, label = { Text("Thumbnail HTTPS URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = imageUrl, onValueChange = { imageUrl = it }, label = { Text("Main Image HTTPS URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(value = footerText, onValueChange = { footerText = it }, label = { Text("Footer Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Include Live Timestamp", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showTimestamp, onCheckedChange = { showTimestamp = it })
                }
            }
        }

        // Embed Fields Builder
        item {
            StudioCard {
                Text("Fields (${fields.size}/25)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                fields.forEachIndexed { idx, field ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${field.name}${if (field.inline) " (Inline)" else ""}", style = MaterialTheme.typography.titleSmall)
                            Text(field.value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { fields.removeAt(idx) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove field")
                        }
                    }
                }
                OutlinedTextField(value = newFieldName, onValueChange = { newFieldName = it }, label = { Text("Field Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = newFieldValue, onValueChange = { newFieldValue = it }, label = { Text("Field Value") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = newFieldInline, onCheckedChange = { newFieldInline = it })
                    Text("Inline field", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            if (newFieldName.isNotBlank() && newFieldValue.isNotBlank() && fields.size < 25) {
                                fields.add(EmbedFieldSpec(newFieldName.trim(), newFieldValue.trim(), newFieldInline))
                                newFieldName = ""
                                newFieldValue = ""
                            }
                        }
                    ) { Text("+ Add Field") }
                }
            }
        }

        // Save Template & Live Send Bar
        item {
            StudioCard {
                Text("Save & Send Live via Bot", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                if (availableChannels.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableChannels.take(12)) { ch ->
                            FilterChip(
                                selected = targetChannelId == ch.id,
                                onClick = { targetChannelId = ch.id },
                                label = { Text("#${ch.name}") }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = targetChannelId,
                    onValueChange = { targetChannelId = it.filter(Char::isDigit) },
                    label = { Text("Target Discord Channel ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("embed_channel_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { onSaveTemplate(currentEntity()) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("save_embed_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Template")
                    }
                    Button(
                        onClick = { onSendLive(targetChannelId, currentEntity()) },
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("send_embed_live_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Send Live")
                    }
                }
                if (editingId != 0L) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = {
                            onDeleteTemplate(editingId)
                            editingId = 0L
                        }
                    ) {
                        Text("Delete Selected Template", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
