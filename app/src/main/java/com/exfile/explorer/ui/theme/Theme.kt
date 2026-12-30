package com.exfile.explorer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object CxColors {
    val PrimaryBlue = Color(0xFF1976D2)
    val AccentCyan = Color(0xFF38BDF8)
    val FolderAmber = Color(0xFFFFA726)
    val ImagePink = Color(0xFFEC407A)
    val AudioPurple = Color(0xFF7E57C2)
    val VideoRed = Color(0xFFEF5350)
    val DocBlue = Color(0xFF42A5F5)
    val AppGreen = Color(0xFF66BB6A)
    val ArchiveOrange = Color(0xFFFF7043)
    val CloudTeal = Color(0xFF26A69A)
    val SynologyBlue = Color(0xFF0288D1)
    val AnalyzeCyan = Color(0xFF29B6F6)
    val TrashSlate = Color(0xFF78909C)
}

private val LightColors = lightColorScheme(
    primary = CxColors.PrimaryBlue,
    onPrimary = Color.White,
    secondary = CxColors.CloudTeal,
    background = Color(0xFFF6F8FB),
    surface = Color.White,
    surfaceVariant = Color(0xFFEDF1F7),
    onBackground = Color(0xFF1A1F2C),
    onSurface = Color(0xFF1A1F2C)
)

private val DarkColors = darkColorScheme(
    primary = CxColors.AccentCyan,
    onPrimary = Color(0xFF082F49),
    secondary = CxColors.CloudTeal,
    background = Color(0xFF0F141C),
    surface = Color(0xFF18202C),
    surfaceVariant = Color(0xFF222D3D),
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFE2E8F0)
)

@Composable
fun ExFileTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
