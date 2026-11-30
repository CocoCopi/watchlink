package dev.cococopi.watchlink.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Mint,
    onPrimary = Color(0xFF002117),
    primaryContainer = Color(0xFF0E3D30),
    onPrimaryContainer = Color(0xFFB6FFE2),
    secondary = Sky,
    onSecondary = Color(0xFF082B57),
    secondaryContainer = Color(0xFF173456),
    onSecondaryContainer = Color(0xFFD6E3FF),
    tertiary = Amber,
    onTertiary = Color(0xFF3A2500),
    background = Ink,
    onBackground = Color(0xFFE8F1EC),
    surface = Night,
    onSurface = Color(0xFFE8F1EC),
    surfaceVariant = Slate,
    onSurfaceVariant = Color(0xFFA5B6AE),
    outline = Color(0xFF3A4A43),
    outlineVariant = Color(0xFF25332D),
    error = Coral,
    onError = Color(0xFF3B0907),
    errorContainer = Color(0xFF4A1512),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF006B52),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA8F2D9),
    onPrimaryContainer = Color(0xFF002019),
    secondary = Color(0xFF3C5F8F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6E3FF),
    onSecondaryContainer = Color(0xFF001B3D),
    tertiary = Color(0xFF7A5900),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF3F8F5),
    onBackground = Color(0xFF101A16),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101A16),
    surfaceVariant = Color(0xFFE3EDE7),
    onSurfaceVariant = Color(0xFF40514A),
    outline = Color(0xFF70837A),
    outlineVariant = Color(0xFFC0CEC7),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

@Composable
fun WatchLinkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = WatchLinkTypography,
        content = content,
    )
}
