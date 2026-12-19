package com.example.iranplatereader.app.ui.system

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme as materialDarkColorScheme
import androidx.compose.material3.lightColorScheme as materialLightColorScheme
import androidx.compose.ui.graphics.Color

object UiSystemTokens {
    val LightBackground = Color(0xFFF4F6F9)
    val LightSurface = Color(0xFFFFFFFF)
    val LightAccent = Color(0xFF0F766E)
    val LightText = Color(0xFF0F172A)

    val DarkBackground = Color(0xFF0B1526)
    val DarkSurface = Color(0xFF121F36)
    val DarkAccent = Color(0xFF2DD4BF)
    val DarkText = Color(0xFFE6EDF7)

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
