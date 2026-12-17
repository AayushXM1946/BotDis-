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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartButton
import androidx.compose.material.icons.rounded.TagFaces
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.StudioDashboardSection
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard

fun iconForSection(section: StudioDashboardSection): ImageVector = when (section) {
    StudioDashboardSection.OVERVIEW -> Icons.Rounded.Dashboard
    StudioDashboardSection.BOT_PROFILE -> Icons.Rounded.Person
    StudioDashboardSection.BOT_PRESENCE -> Icons.Rounded.Sensors
    StudioDashboardSection.CLOUD_HOSTING -> Icons.Rounded.Cloud
    StudioDashboardSection.VIP_MEMBERSHIP -> Icons.Rounded.WorkspacePremium
    StudioDashboardSection.API_ACCESS -> Icons.Rounded.Key
    StudioDashboardSection.WELCOME -> Icons.Rounded.WavingHand
    StudioDashboardSection.AUTO_MODERATION -> Icons.Rounded.Shield
    StudioDashboardSection.MODERATION -> Icons.Rounded.Gavel
    StudioDashboardSection.REACTION_ROLES -> Icons.Rounded.TagFaces
    StudioDashboardSection.BUTTON_ROLES -> Icons.Rounded.SmartButton
    StudioDashboardSection.LEVELING -> Icons.Rounded.EmojiEvents
    StudioDashboardSection.CUSTOM_COMMANDS -> Icons.Rounded.Terminal
    StudioDashboardSection.AUTORESPONDER -> Icons.Rounded.Forum
    StudioDashboardSection.LOGGING -> Icons.Rounded.ReceiptLong
    StudioDashboardSection.MUSIC -> Icons.Rounded.LibraryMusic
    StudioDashboardSection.TICKETS -> Icons.Rounded.ConfirmationNumber
    StudioDashboardSection.GIVEAWAYS -> Icons.Rounded.CardGiftcard
    StudioDashboardSection.POLLS -> Icons.Rounded.Poll
    StudioDashboardSection.SERVER_STATS -> Icons.Rounded.BarChart
    StudioDashboardSection.EMBEDS -> Icons.Rounded.Palette
    StudioDashboardSection.AUTOMATION -> Icons.Rounded.AutoFixHigh
    StudioDashboardSection.BOT_SETTINGS -> Icons.Rounded.Settings
    StudioDashboardSection.ANALYTICS -> Icons.Rounded.Analytics
    StudioDashboardSection.AI_BUILDER -> Icons.Rounded.AutoAwesome
    StudioDashboardSection.EXPLORE_TEMPLATES -> Icons.Rounded.Explore
    StudioDashboardSection.ADMIN_PANEL -> Icons.Rounded.AdminPanelSettings
}

/**
 * Interactive module directory screen allowing 1-tap navigation to every dedicated dashboard page.
 */
@Composable
fun ModulesDirectoryScreen(
    activeBotName: String,
    onSelectSection: (StudioDashboardSection) -> Unit
) {
    val grouped = StudioDashboardSection.entries.groupBy { it.group }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "All Bot Modules & Studio Controls",
                subtitle = "Configure every independent Sapphire, ProBot, Music, nQN, Ticket, Giveaway, Cloud Hosting, and VIP module for $activeBotName."
            )
        }
        grouped.forEach { (groupName, sections) ->
            item {
                Text(
                    text = groupName.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            items(sections, key = { it.key }) { sec ->
                StudioCard(
                    onClick = { onSelectSection(sec) },
                    modifier = Modifier.fillMaxWidth().testTag("module_card_${sec.key}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = iconForSection(sec),
                            contentDescription = sec.title,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sec.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(sec.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open ${sec.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
