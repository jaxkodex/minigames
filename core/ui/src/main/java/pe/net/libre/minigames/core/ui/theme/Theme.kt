package pe.net.libre.minigames.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val Scheme = lightColorScheme(
    primary = Accent,
    onPrimary = Surface,
    background = Ground,
    onBackground = Ink,
    surface = Surface,
    onSurface = Ink,
    onSurfaceVariant = InkSoft,
    secondary = Ink,
    onSecondary = Surface,
)

/**
 * Fixed house palette. The hues are part of the look, so the theme does not follow
 * Material You wallpaper colors. Arcade games wrap their content in their own theme.
 */
@Composable
fun MinigamesTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = Typography, content = content)
}
