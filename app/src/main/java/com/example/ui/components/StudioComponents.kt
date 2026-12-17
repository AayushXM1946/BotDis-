package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import coil.compose.AsyncImage
import com.example.data.model.ReXTerPresets
import com.example.data.model.RexterAvatarPreset
import com.example.runtime.RuntimeConnectionStatus
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudioTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = StudioTheme.colors.cardBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else modifier
    Card(
        modifier = cardModifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
fun RuntimeStatusBadge(
    status: RuntimeConnectionStatus,
    modifier: Modifier = Modifier
) {
    val studioColors = StudioTheme.colors
    val (dotColor, bgColor, textColor) = when (status) {
        RuntimeConnectionStatus.ONLINE -> Triple(studioColors.online, studioColors.onlineContainer, studioColors.online)
        RuntimeConnectionStatus.CONNECTING,
        RuntimeConnectionStatus.RECONNECTING -> Triple(studioColors.idle, studioColors.idle.copy(alpha = 0.16f), studioColors.idle)
        RuntimeConnectionStatus.ERROR -> Triple(studioColors.dnd, MaterialTheme.colorScheme.errorContainer, studioColors.dnd)
        RuntimeConnectionStatus.OFFLINE -> Triple(studioColors.offline, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    val pulseAlpha = if (status == RuntimeConnectionStatus.ONLINE || status == RuntimeConnectionStatus.CONNECTING) {
        val transition = rememberInfiniteTransition(label = "status_pulse")
        val alpha by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "pulse_alpha"
        )
        alpha
    } else 1f

    Surface(
        modifier = modifier,
        color = bgColor,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun RexMascotCrest(
    preset: RexterAvatarPreset,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val primary = Color(preset.primaryHex)
    val accent = Color(preset.accentHex)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(primary.copy(alpha = 0.28f), accent)))
            .border(1.5.dp, primary.copy(alpha = 0.85f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.68f)) {
            val w = this.size.width
            val h = this.size.height
            // Geometric Cyber T-Rex silhouette head + visor + jaw
            val headPath = Path().apply {
                moveTo(w * 0.18f, h * 0.85f)
                lineTo(w * 0.24f, h * 0.32f)
                lineTo(w * 0.42f, h * 0.14f)
                lineTo(w * 0.88f, h * 0.18f)
                lineTo(w * 0.92f, h * 0.44f)
                lineTo(w * 0.56f, h * 0.48f)
                lineTo(w * 0.82f, h * 0.58f)
                lineTo(w * 0.76f, h * 0.72f)
                lineTo(w * 0.46f, h * 0.68f)
                lineTo(w * 0.48f, h * 0.88f)
                close()
            }
            drawPath(headPath, color = primary)
            // Cyber visor slit
            drawRoundRect(
                color = Color(0xFF04101A),
                topLeft = Offset(w * 0.46f, h * 0.24f),
                size = Size(w * 0.34f, h * 0.11f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            // Glowing eye dot
            drawCircle(
                color = Color.White,
                radius = w * 0.045f,
                center = Offset(w * 0.58f, h * 0.295f)
            )
        }
    }
}

@Composable
fun BotAvatarView(
    avatarUrl: String?,
    botName: String,
    size: Dp = 44.dp,
    statusDotColor: Color? = null
) {
    val preset = ReXTerPresets.findAvatar(avatarUrl)
    Box(modifier = Modifier.size(size)) {
        if (preset != null) {
            RexMascotCrest(preset = preset, size = size)
        } else if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = "$botName avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .border(1.dp, StudioTheme.colors.cardBorder, CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SmartToy,
                    contentDescription = "$botName icon",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(size * 0.55f)
                )
            }
        }
        if (statusDotColor != null) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(statusDotColor)
            )
        }
    }
}

@Composable
fun StatMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    StudioCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun CodePill(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = StudioTheme.colors.codeSurface,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, StudioTheme.colors.cardBorder)
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun formatTimestampShort(epochMs: Long): String {
    val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    return sdf.format(Date(epochMs))
}

fun parseComposeColor(hex: String, fallback: Color = Color(0xFF5865F2)): Color {
    val clean = hex.trim().removePrefix("#")
    return runCatching {
        val rgb = clean.toLong(16).toInt()
        Color(0xFF000000.toInt() or rgb)
    }.getOrDefault(fallback)
}
