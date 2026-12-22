package com.dukaankhata.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

/** All colours live here so the palette can be changed in one place. */
object DK {
    val Bg = Color(0xFF0D1422)
    val Surface = Color(0xFF17263B)
    val Elevated = Color(0xFF202D40)
    val Text = Color(0xFFFFFFFF)
    val Muted = Color(0xFFAAB7CC)
    val Green = Color(0xFF55D6A4)
    val GreenSurface = Color(0xFF174B3B)
    val Coral = Color(0xFFFF9C84)
    val CoralSurface = Color(0xFF49302C)
    val Divider = Color(0xFF34445A)
}

private val scheme = darkColorScheme(
    primary = DK.Green, onPrimary = DK.Bg,
    primaryContainer = DK.GreenSurface, onPrimaryContainer = DK.Green,
    secondary = DK.Coral, onSecondary = DK.Bg,
    secondaryContainer = DK.CoralSurface, onSecondaryContainer = DK.Coral,
    tertiary = DK.Green, onTertiary = DK.Bg,
    background = DK.Bg, onBackground = DK.Text,
    surface = DK.Surface, onSurface = DK.Text,
    surfaceVariant = DK.Elevated, onSurfaceVariant = DK.Muted,
    surfaceContainerLowest = DK.Bg, surfaceContainerLow = DK.Surface, surfaceContainer = DK.Surface,
    surfaceContainerHigh = DK.Elevated, surfaceContainerHighest = DK.Elevated,
    outline = DK.Divider, outlineVariant = DK.Divider,
    error = DK.Coral, onError = DK.Bg, errorContainer = DK.CoralSurface, onErrorContainer = DK.Coral
)

/** Amounts line up in columns when tabular numerals are used. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

@Composable
fun DukaanTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
