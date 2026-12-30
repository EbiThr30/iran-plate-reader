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
        primaryContainer = Color(0xFFD4F1EB),
        onPrimaryContainer = Color(0xFF004D46),
        secondary = LightAccent,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE0EDF1),
        onSecondaryContainer = LightText,
        background = LightBackground,
        onBackground = LightText,
        surface = LightSurface,
        onSurface = LightText,
        surfaceVariant = Color(0xFFE8EFF5),
        onSurfaceVariant = Color(0xFF344A5D),
        surfaceContainer = Color(0xFFEAF1F6),
        surfaceContainerHigh = Color(0xFFE0EBF3),
        outline = Color(0xFF55717B),
        outlineVariant = Color(0xFFC0D3DA),
        tertiary = Color(0xFF795300),
        error = Color(0xFFAB2828),
    )

    fun darkColorScheme(): ColorScheme = materialDarkColorScheme(
        primary = DarkAccent,
        onPrimary = DarkBackground,
        primaryContainer = Color(0xFF234D4D),
        onPrimaryContainer = Color(0xFFD0FFF4),
        secondary = DarkAccent,
        onSecondary = DarkBackground,
        secondaryContainer = Color(0xFF294459),
        onSecondaryContainer = DarkText,
        background = DarkBackground,
        onBackground = DarkText,
        surface = DarkSurface,
        onSurface = DarkText,
        surfaceVariant = Color(0xFF1A354B),
        onSurfaceVariant = Color(0xFFC2D4E1),
        surfaceContainer = Color(0xFF142B3F),
        surfaceContainerHigh = Color(0xFF203C51),
        outline = Color(0xFF7896A7),
        outlineVariant = Color(0xFF315064),
        tertiary = Color(0xFFFFCB73),
        error = Color(0xFFFFB4AB),
    )
}
