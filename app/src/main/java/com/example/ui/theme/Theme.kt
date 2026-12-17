package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class StudioExtendedColors(
    val online: Color,
    val onlineContainer: Color,
    val idle: Color,
    val dnd: Color,
    val offline: Color,
    val codeSurface: Color,
    val cardBorder: Color,
    val heroGlow: Color
)

private val DarkExtended = StudioExtendedColors(
    online = OnlineGreen,
    onlineContainer = OnlineGreenContainerDark,
    idle = IdleAmber,
    dnd = DndCrimson,
    offline = OfflineSlate,
    codeSurface = DarkCodeSurface,
    cardBorder = DarkOutline,
    heroGlow = Color(0x3800FFFF)
)

private val LightExtended = StudioExtendedColors(
    online = OnlineGreen,
    onlineContainer = OnlineGreenContainerLight,
    idle = Color(0xFFB8800C),
    dnd = Color(0xFFD92D32),
    offline = OfflineSlate,
    codeSurface = LightCodeSurface,
    cardBorder = LightOutline,
    heroGlow = Color(0x220099B8)
)

val LocalStudioColors = staticCompositionLocalOf { DarkExtended }

private val DarkColorScheme = darkColorScheme(
    primary = BlurplePrimary,
    onPrimary = Color(0xFF042129),
    primaryContainer = BlurpleContainerDark,
    onPrimaryContainer = Color(0xFFB6F9FF),
    secondary = OnlineGreen,
    onSecondary = Color.White,
    secondaryContainer = OnlineGreenContainerDark,
    onSecondaryContainer = Color(0xFF9AF0BE),
    tertiary = IdleAmber,
    onTertiary = Color(0xFF1F1600),
    background = DarkCanvas,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceHigh,
    surfaceContainerHigh = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = Color(0xFF282C38),
    error = DndCrimson,
    onError = Color.White,
    errorContainer = DndContainerDark,
    onErrorContainer = Color(0xFFFFB4B4)
)

private val LightColorScheme = lightColorScheme(
    primary = BlurpleDeep,
    onPrimary = Color.White,
    primaryContainer = BlurpleContainerLight,
    onPrimaryContainer = Color(0xFF1D246B),
    secondary = OnlineGreen,
    onSecondary = Color.White,
    secondaryContainer = OnlineGreenContainerLight,
    onSecondaryContainer = Color(0xFF0A3D20),
    tertiary = Color(0xFFB8800C),
    onTertiary = Color.White,
    background = LightCanvas,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceHigh,
    surfaceContainerHigh = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = Color(0xFFE3E6F0),
    error = Color(0xFFD92D32),
    onError = Color.White,
    errorContainer = DndContainerLight,
    onErrorContainer = Color(0xFF5C0B0E)
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun DiscordBotStudioTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkExtended else LightExtended

    CompositionLocalProvider(LocalStudioColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = StudioShapes,
            content = content
        )
    }
}

object StudioTheme {
    val colors: StudioExtendedColors
        @Composable
        get() = LocalStudioColors.current
}
