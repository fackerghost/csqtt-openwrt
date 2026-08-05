package dev.modeminfo.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF58E6B0),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF0A4F3D),
    secondary = Color(0xFF96D5C1),
    tertiary = Color(0xFFFFC266),
    background = Color(0xFF07110F),
    surface = Color(0xFF0D1916),
    surfaceVariant = Color(0xFF15241F),
    onBackground = Color(0xFFE5F3ED),
    onSurface = Color(0xFFE5F3ED),
    outline = Color(0xFF395149),
    error = Color(0xFFFFB4AB),
)

private val OledColors = darkColorScheme(
    primary = Color(0xFF58E6B0),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF073D30),
    secondary = Color(0xFF96D5C1),
    tertiary = Color(0xFFFFC266),
    background = Color.Black,
    surface = Color(0xFF050505),
    surfaceVariant = Color(0xFF0D0D0D),
    onBackground = Color(0xFFF1F7F4),
    onSurface = Color(0xFFF1F7F4),
    outline = Color(0xFF34433E),
    error = Color(0xFFFFB4AB),
)

@Composable
fun ModemInfoTheme(oled: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (oled) OledColors else DarkColors, typography = AppTypography, content = content)
}
