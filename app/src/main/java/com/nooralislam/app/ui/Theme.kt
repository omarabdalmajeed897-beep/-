package com.nooralislam.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val EmeraldPrimary = Color(0xFF0F5E4D)
val EmeraldDark = Color(0xFF0B4A3C)
val EmeraldMint = Color(0xFF34D399)
val GoldAccent = Color(0xFFB68A35)
val GoldBright = Color(0xFFFBBF24)
val CreamBg = Color(0xFFFAF8F4)
val DarkBg = Color(0xFF0B1312)
val DarkSurface = Color(0xFF131F1D)

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    secondary = GoldAccent,
    onSecondary = Color.White,
    background = CreamBg,
    surface = Color.White,
    onBackground = Color(0xFF1C2422),
    onSurface = Color(0xFF1C2422),
    surfaceVariant = Color(0xFFF3EFE6),
    onSurfaceVariant = Color(0xFF5B6864)
)

private val DarkColors = darkColorScheme(
    primary = EmeraldMint,
    onPrimary = Color(0xFF06261E),
    secondary = GoldBright,
    onSecondary = Color(0xFF2B1E05),
    background = DarkBg,
    surface = DarkSurface,
    onBackground = Color(0xFFECF1EF),
    onSurface = Color(0xFFECF1EF),
    surfaceVariant = Color(0xFF1A2A27),
    onSurfaceVariant = Color(0xFF9BB0AA)
)

@Composable
fun NoorTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
