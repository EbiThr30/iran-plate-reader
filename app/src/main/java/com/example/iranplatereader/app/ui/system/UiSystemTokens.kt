package com.example.iranplatereader.app.ui.system

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme as materialDarkColorScheme
import androidx.compose.material3.lightColorScheme as materialLightColorScheme
import androidx.compose.ui.graphics.Color

object UiSystemTokens {
    val LightBackground = Color(0xFFF1F5FA)
    val LightSurface = Color(0xFFFFFFFF)
    val LightAccent = Color(0xFF00695F)
    val LightText = Color(0xFF10253E)

    val DarkBackground = Color(0xFF081525)
    val DarkSurface = Color(0xFF13283D)
    val DarkAccent = Color(0xFF72E5D2)
    val DarkText = Color(0xFFF2F7FF)

    fun lightColorScheme(): ColorScheme = materialLightColorScheme(
        primary = LightAccent,
        onPrimary = Color.White,
        secondary = LightAccent,
        onSecondary = Color.White,
        background = LightBackground,
        onBackground = LightText,
        surface = LightSurface,
        onSurface = LightText,
        surfaceVariant = LightSurface,
        onSurfaceVariant = LightText,
        outline = LightAccent,
        outlineVariant = LightAccent,
    )

    fun darkColorScheme(): ColorScheme = materialDarkColorScheme(
        primary = DarkAccent,
        onPrimary = DarkBackground,
        secondary = DarkAccent,
        onSecondary = DarkBackground,
        background = DarkBackground,
        onBackground = DarkText,
        surface = DarkSurface,
        onSurface = DarkText,
        surfaceVariant = DarkSurface,
        onSurfaceVariant = DarkText,
        outline = DarkAccent,
        outlineVariant = DarkAccent,
    )
}
