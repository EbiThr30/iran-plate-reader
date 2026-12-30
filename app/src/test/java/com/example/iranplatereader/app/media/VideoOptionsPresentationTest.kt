package com.example.iranplatereader.app.media

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.app.ui.system.UiSystemTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class VideoOptionsPresentationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun compactRtlOptionsRetainSelectedSemanticsAndDisabledState() {
        val options = mutableStateOf(VideoProcessingOptions())
        val editable = mutableStateOf(true)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density.density, fontScale = 2f),
            ) {
                MaterialTheme(colorScheme = UiSystemTokens.lightColorScheme()) {
                    Column(Modifier.width(320.dp).verticalScroll(rememberScrollState())) {
                        VideoProcessingOptionsContent(options.value, editable.value) { options.value = it }
                    }
                }
            }
        }
        compose.onNodeWithTag("sampling_STANDARD").assertIsSelected()
        val economy = compose.onNodeWithTag("sampling_ECONOMY")
        economy.performScrollTo()
        val bounds = economy.getBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top >= 48.dp)
        economy.performClick().assertIsSelected()
        compose.onNodeWithTag("resolution_STANDARD").performScrollTo().performClick().assertIsSelected()
        compose.runOnIdle {
            assertEquals(VideoProcessingOptions(VideoSampling.ECONOMY, EvidenceResolution.STANDARD), options.value)
            editable.value = false
        }
        economy.assertIsNotEnabled().assertIsSelected()
        compose.onNodeWithTag("resolution_DETAIL").assertIsNotEnabled()
        compose.onNodeWithText("برای تغییر تنظیمات ابتدا ویدئو را تمام یا لغو کنید.").assertExists()
    }
}
