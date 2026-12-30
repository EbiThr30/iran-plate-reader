package com.example.iranplatereader.app.ui.system

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class UiSystemComponentsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun paletteUsesTheRequestedExactColors() {
        assertEquals(Color(0xFFF1F5FA), UiSystemTokens.LightBackground)
        assertEquals(Color(0xFFFFFFFF), UiSystemTokens.LightSurface)
        assertEquals(Color(0xFF00695F), UiSystemTokens.LightAccent)
        assertEquals(Color(0xFF10253E), UiSystemTokens.LightText)
        assertEquals(Color(0xFF081525), UiSystemTokens.DarkBackground)
        assertEquals(Color(0xFF13283D), UiSystemTokens.DarkSurface)
        assertEquals(Color(0xFF72E5D2), UiSystemTokens.DarkAccent)
        assertEquals(Color(0xFFF2F7FF), UiSystemTokens.DarkText)
    }

    @Test
    fun lightAndDarkTokenCombinationsMeetTextContrast() {
        val light = UiSystemTokens.lightColorScheme()
        val dark = UiSystemTokens.darkColorScheme()
        val combinations = listOf(
            "light background text" to (light.onBackground to light.background),
            "light surface text" to (light.onSurface to light.surface),
            "light accent on background" to (light.primary to light.background),
            "light accent on surface" to (light.primary to light.surface),
            "light text on accent" to (light.onPrimary to light.primary),
            "dark background text" to (dark.onBackground to dark.background),
            "dark surface text" to (dark.onSurface to dark.surface),
            "dark accent on background" to (dark.primary to dark.background),
            "dark accent on surface" to (dark.primary to dark.surface),
            "dark text on accent" to (dark.onPrimary to dark.primary),
            "light active text" to (light.onPrimaryContainer to light.primaryContainer),
            "dark active text" to (dark.onPrimaryContainer to dark.primaryContainer),
            "light secondary tag" to (light.onSecondaryContainer to light.secondaryContainer),
            "dark secondary tag" to (dark.onSecondaryContainer to dark.secondaryContainer),
            "light secondary surface" to (light.onSurfaceVariant to light.surfaceVariant),
            "dark secondary surface" to (dark.onSurfaceVariant to dark.surfaceVariant),
            "light metric text" to (light.onSurface to light.surfaceVariant),
            "dark metric text" to (dark.onSurface to dark.surfaceVariant),
            "light metric accent" to (light.primary to light.surfaceVariant),
            "dark metric accent" to (dark.primary to dark.surfaceVariant),
            "light pending metric" to (light.tertiary to light.surfaceVariant),
            "dark pending metric" to (dark.tertiary to dark.surfaceVariant),
            "light rejected metric" to (light.error to light.surfaceVariant),
            "dark rejected metric" to (dark.error to dark.surfaceVariant),
        )

        combinations.forEach { (name, colors) ->
            val ratio = contrastRatio(colors.first, colors.second)
            assertTrue("$name contrast was $ratio", ratio >= 4.5)
        }
    }

    @Test
    fun demoAndConfidenceAreVisibleAndDescribed() {
        composeRule.setContent {
            MaterialTheme(colorScheme = UiSystemTokens.darkColorScheme()) {
                Column {
                    DemoBanner()
                    ConfidenceIndicator(ConfidenceLevel.HIGH)
                    ConfidenceIndicator(ConfidenceLevel.MEDIUM)
                    ConfidenceIndicator(ConfidenceLevel.LOW)
                }
            }
        }

        composeRule.onNodeWithText("نسخهٔ نمایشی", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText(
            "این برنامه در حالت نمایشی است.",
            useUnmergedTree = true,
        ).assertExists()
        composeRule.onNodeWithContentDescription(
            "نسخهٔ نمایشی. این برنامه در حالت نمایشی است.",
        ).assertExists()

        listOf(
            "اطمینان بالا" to "✓",
            "اطمینان متوسط" to "◐",
            "نیازمند بازبینی" to "!",
        ).forEach { (label, symbol) ->
            composeRule.onNodeWithText(label, useUnmergedTree = true).assertExists()
            composeRule.onNodeWithContentDescription(label).assertExists()
            composeRule.onNodeWithText(symbol, useUnmergedTree = true).assertExists()
        }
    }

    @Test
    fun plateChipKeepsSegmentsSeparateInLtrOrderWithinRtlLayout() {
        val accessibilityDescription = "پلاک: \u2066۱۲ ب ۳۴۵\u2069"
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = UiSystemTokens.lightColorScheme()) {
                    PlateChip(listOf("۱۲", "ب", "۳۴۵"))
                }
            }
        }

        val plateNode = composeRule
            .onNodeWithContentDescription(accessibilityDescription)
            .fetchSemanticsNode()
        assertFalse(plateNode.config.contains(SemanticsActions.SetText))

        val first = composeRule
            .onNodeWithText("۱۲", useUnmergedTree = true)
            .getBoundsInRoot()
        val second = composeRule
            .onNodeWithText("ب", useUnmergedTree = true)
            .getBoundsInRoot()
        val third = composeRule
            .onNodeWithText("۳۴۵", useUnmergedTree = true)
            .getBoundsInRoot()

        assertTrue("The first segment should remain leftmost", first.left < second.left)
        assertTrue("The second segment should precede the third", second.left < third.left)
    }

    private fun contrastRatio(first: Color, second: Color): Double {
        val firstLuminance = relativeLuminance(first)
        val secondLuminance = relativeLuminance(second)
        return (max(firstLuminance, secondLuminance) + 0.05) /
            (min(firstLuminance, secondLuminance) + 0.05)
    }

    private fun relativeLuminance(color: Color): Double =
        0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)

    private fun linearize(channel: Float): Double {
        val value = channel.toDouble()
        return if (value <= 0.04045) {
            value / 12.92
        } else {
            ((value + 0.055) / 1.055).pow(2.4)
        }
    }
}
