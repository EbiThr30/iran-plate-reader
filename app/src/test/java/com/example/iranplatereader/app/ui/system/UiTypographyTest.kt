package com.example.iranplatereader.app.ui.system

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.*
import org.junit.Test

class UiTypographyTest {
    private fun styles(t: Typography) = listOf(
        t.displayLarge, t.displayMedium, t.displaySmall, t.headlineLarge, t.headlineMedium,
        t.headlineSmall, t.titleLarge, t.titleMedium, t.titleSmall, t.bodyLarge, t.bodyMedium,
        t.bodySmall, t.labelLarge, t.labelMedium, t.labelSmall,
    )

    @Test fun allFifteenRolesUseChosenOfflineFontWithoutChangingScaling() {
        val selected = FontFamily.Monospace
        val applied = lpiTypography(selected)
        val defaults = styles(Typography())
        val actual = styles(applied)
        assertEquals(15, actual.size)
        actual.zip(defaults).forEach { (style, default) ->
            assertEquals(selected, style.fontFamily)
            assertEquals(default.fontSize, style.fontSize)
            assertEquals(default.lineHeight, style.lineHeight)
        }
        assertEquals(FontWeight.Bold, applied.headlineLarge.fontWeight)
        assertEquals(FontWeight.Bold, applied.titleLarge.fontWeight)
    }
}
