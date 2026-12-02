package com.safarsaathi.rides.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    secondary = SoftTeal,
    onSecondary = Ink,
    background = Canvas,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    outline = Border,
    error = Color(0xFFA83E38),
)

private val DarkColors = darkColorScheme(
    primary = LightAction,
    onPrimary = DarkCanvas,
    secondary = Color(0xFF2B4D46),
    onSecondary = Color(0xFFF7F8F5),
    background = DarkCanvas,
    onBackground = Color(0xFFF7F8F5),
    surface = DarkSurface,
    onSurface = Color(0xFFF7F8F5),
    outline = Color(0xFF607A71),
    error = Color(0xFFF1AAA4),
)

@Composable
fun SafarSaathiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
