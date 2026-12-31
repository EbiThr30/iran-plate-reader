package com.example.iranplatereader.app.ui

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.app.OperationalNavigation
import com.example.iranplatereader.app.media.VideoImportViewModel
import com.example.iranplatereader.app.theme.ThemeSettings
import com.example.iranplatereader.core.model.DemoFeaturePolicy
import org.junit.Rule
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ReleaseScopeTest {
    @get:Rule
    val compose = createComposeRule()

    /** Host stress test of the actual navigation entry point, not a physical-device claim. */
    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun narrowLargeTextRtlKeepsOperationalNavigationReachable() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val videoImport = VideoImportViewModel(application)
        compose.setContent {
            val current = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(current.density, fontScale = 2f),
                LocalLayoutDirection provides LayoutDirection.Rtl,
            ) {
                MaterialTheme {
                    OperationalNavigation(
                        settings = ThemeSettings(),
                        saving = false,
                        videoImport = videoImport,
                        featurePolicy = DemoFeaturePolicy(liveCameraEnabled = true),
                        saveSettings = {},
                    )
                }
            }
        }
        for (route in listOf("DASHBOARD", "IMPORT", "RESULTS", "MORE")) {
            val node = compose.onNodeWithTag("nav_$route").assertIsDisplayed()
            val bounds = node.getBoundsInRoot()
            assertTrue("$route touch target", bounds.right - bounds.left >= 48.dp && bounds.bottom - bounds.top >= 48.dp)
        }
        compose.onNodeWithTag("nav_DASHBOARD").assertIsSelected()
        compose.onNodeWithTag("nav_MORE").assertIsNotSelected().performClick()
        compose.onNodeWithTag("nav_REPORTS").assertIsDisplayed().performClick()
        compose.onNodeWithTag("page-title").assertTextEquals("گزارش و خروجی")
        compose.onNodeWithTag("nav_MORE").assertIsSelected()
        compose.onNodeWithTag("nav_RESULTS").performClick().assertIsSelected()
        compose.onNodeWithTag("page-title").assertTextEquals("گروه‌ها و بازبینی")
        compose.onNodeWithTag("nav_PROCESSING").assertDoesNotExist()
    }

    /** Invalid theme choice must stay visible and must not save until corrected. */
    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun invalidScheduledThemeShowsPersistentAccessibleError() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val videoImport = VideoImportViewModel(application)
        var saves = 0
        compose.setContent {
            val current = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(current.density, fontScale = 2f),
                LocalLayoutDirection provides LayoutDirection.Rtl,
            ) {
                MaterialTheme {
                    OperationalNavigation(
                        settings = ThemeSettings(),
                        saving = false,
                        videoImport = videoImport,
                        featurePolicy = DemoFeaturePolicy(liveCameraEnabled = true),
                        saveSettings = { saves++ },
                    )
                }
            }
        }
        compose.onNodeWithTag("nav_MORE").performClick()
        compose.onNodeWithTag("nav_SETTINGS").performScrollTo().performClick()
        compose.onNodeWithTag("theme_schedule_error").assertDoesNotExist()
        compose.onNodeWithTag("theme_SCHEDULED").performScrollTo().performClick()
        val error = compose.onNodeWithTag("theme_schedule_error")
        error.performScrollTo().assertIsDisplayed()
            .assertTextEquals("ابتدا دو زمان متفاوت انتخاب کنید.")
        assertEquals(LiveRegionMode.Polite, error.fetchSemanticsNode().config[SemanticsProperties.LiveRegion])
        compose.onNodeWithTag("theme_SCHEDULED").assertIsNotSelected()
        compose.onNodeWithTag("theme_SYSTEM").assertIsSelected()
        compose.runOnIdle { assertEquals(0, saves) }
        compose.onNodeWithTag("theme_SYSTEM").performScrollTo().performClick()
        error.assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, saves) }
    }

    @Test
    fun nonDemoNavigationHidesSamplesAndOffersOptInCamera() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val videoImport = VideoImportViewModel(application)
        compose.setContent {
            MaterialTheme {
                OperationalNavigation(
                    settings = ThemeSettings(),
                    saving = false,
                    videoImport = videoImport,
                    featurePolicy = DemoFeaturePolicy(liveCameraEnabled = true),
                    saveSettings = {},
                )
            }
        }
        compose.onNodeWithTag("nav_RESULTS").assertExists()
        compose.onNodeWithTag("nav_PROCESSING").assertDoesNotExist()
        compose.onNodeWithTag("nav_MORE").performClick()
        listOf("REPORTS", "HISTORY", "SETTINGS", "ABOUT").forEach {
            compose.onNodeWithTag("nav_$it").assertExists()
        }
        compose.onNodeWithTag("nav_SETTINGS").performClick()
        compose.onNodeWithText("حساب و قفل").assertExists()
        compose.onNodeWithText("خودرو نمونه ۱").assertDoesNotExist()
        compose.onNodeWithTag("nav_IMPORT").performClick()
        compose.onNodeWithText("شروع دوربین موبایل").assertExists()
        compose.onNodeWithText("نمایش نمونه پردازش").assertDoesNotExist()
    }
}
