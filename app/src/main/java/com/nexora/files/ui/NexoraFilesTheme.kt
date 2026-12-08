package com.nexora.files.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

object NexoraColors {
    val Background = Color(0xFF060709)
    val SurfaceDark = Color(0xFF0E1017)
    val CardDefault = Color(0xFF131620)
    val CardFocused = Color(0xFF1E2330)
    val BorderSubtle = Color(0xFF222733)
    val BorderFocused = Color(0xFFFFFFFF)
    
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val White = Color(0xFFFFFFFF)
    val LightGray = Color(0xFFE2E8F0)
    val RedDanger = Color(0xFFEF4444)
    val GreenSuccess = Color(0xFF22C55E)
}

@Composable
fun NexoraFilesTheme(
    uiScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        background = NexoraColors.Background,
        surface = NexoraColors.SurfaceDark,
        onBackground = NexoraColors.TextPrimary,
        onSurface = NexoraColors.TextPrimary,
        primary = NexoraColors.White,
        onPrimary = NexoraColors.Background
    )

    val currentDensity = LocalDensity.current
    val customDensity = Density(
        density = currentDensity.density * uiScale,
        fontScale = currentDensity.fontScale * uiScale
    )

    CompositionLocalProvider(LocalDensity provides customDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
