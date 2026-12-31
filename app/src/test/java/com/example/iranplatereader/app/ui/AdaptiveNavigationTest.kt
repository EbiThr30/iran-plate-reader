package com.example.iranplatereader.app.ui

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.app.OperationalNavigation
import com.example.iranplatereader.app.media.VideoImportViewModel
import com.example.iranplatereader.app.theme.ThemeSettings
import com.example.iranplatereader.app.ui.system.UiSystemTokens
import com.example.iranplatereader.core.model.DemoFeaturePolicy
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Synthetic viewport checks. No system font/rotation modifications or camera/model actions. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AdaptiveNavigationTest {
    @get:Rule val compose = createComposeRule()

    private fun renderAtLargeFont() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val videoImport = VideoImportViewModel(application)
        compose.setContent {
            val currentDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(currentDensity.density, fontScale = 2f),
            ) {
                MaterialTheme(colorScheme = UiSystemTokens.lightColorScheme()) {
                    OperationalNavigation(
                        settings = ThemeSettings(), saving = false, videoImport = videoImport,
                        featurePolicy = DemoFeaturePolicy(liveCameraEnabled = true, modelManagerEnabled = true),
                        saveSettings = {},
                    )
                }
            }
        }
    }

    private fun verifyReachablePrimaryControls() {
        listOf("nav_DASHBOARD", "nav_IMPORT", "nav_RESULTS", "nav_MORE").forEach {
            compose.onNodeWithTag(it).assertIsDisplayed()
        }
        compose.onNodeWithTag("nav_IMPORT").performClick()
        compose.onNodeWithText("انتخاب فایل ویدئو").performScrollTo().assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("شروع دوربین موبایل").performScrollTo().assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("توقف دوربین").assertDoesNotExist()
        // The owner enabled the model, so a larger font must show the import note
        // without exposing a model activation control on the import page.
        compose.onNodeWithText(
            "برای تشخیص، مدل آفلاین معتبر لازم است؛ بدون مدل فقط پیش‌نمایش ممکن است.",
            substring = true,
        ).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("انتخاب مدل آفلاین").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-port")
    fun portraitPrimaryControlsRemainReachableAt200PercentFont() {
        renderAtLargeFont()
        verifyReachablePrimaryControls()
    }

    @Test
    @Config(qualifiers = "w640dp-h320dp-land")
    fun landscapePrimaryControlsRemainReachableAt200PercentFont() {
        renderAtLargeFont()
        verifyReachablePrimaryControls()
    }
}
