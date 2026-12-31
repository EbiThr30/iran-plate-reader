package com.example.iranplatereader.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.app.OperationalNavigation
import com.example.iranplatereader.app.media.VideoImportViewModel
import com.example.iranplatereader.app.theme.ThemeSettings
import com.example.iranplatereader.app.ui.system.UiSystemTokens
import com.example.iranplatereader.app.ui.system.lpiTypography
import com.example.iranplatereader.core.model.DemoFeaturePolicy
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Host layout/semantics checks on real navigation, never start camera or recognition. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ResponsiveOperationalNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun compactRtlLightAtDoubleTextScale() {
        exercise(width = 320.dp, fontScale = 2f, dark = false)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun widerRtlDarkAtDefaultTextScale() {
        exercise(width = 411.dp, fontScale = 1f, dark = true)
    }

    private fun exercise(width: Dp, fontScale: Float, dark: Boolean) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val video = VideoImportViewModel(app)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                MaterialTheme(
                    colorScheme = if (dark) UiSystemTokens.darkColorScheme() else UiSystemTokens.lightColorScheme(),
                    typography = lpiTypography(FontFamily.Default),
                ) {
                    Box(Modifier.width(width).height(640.dp)) {
                        OperationalNavigation(
                            settings = ThemeSettings(), saving = false, videoImport = video,
                            featurePolicy = DemoFeaturePolicy(liveCameraEnabled = true, modelManagerEnabled = true),
                            saveSettings = {},
                        )
                    }
                }
            }
        }
        // Every bottom navigation control remains displayed and meets minimum hit bounds.
        val tabs = listOf("nav_DASHBOARD", "nav_IMPORT", "nav_RESULTS", "nav_MORE")
        val bounds = tabs.map { tag ->
            val node = compose.onNodeWithTag(tag)
            node.assertIsDisplayed()
            node.getBoundsInRoot()
        }
        bounds.forEach {
            assertTrue(it.right - it.left >= 48.dp)
            assertTrue(it.bottom - it.top >= 48.dp)
        }
        // In an RTL layout the home control remains to the right of the More control.
        assertTrue(bounds.first().left > bounds.last().left)
        compose.onNodeWithTag("nav_IMPORT").performClick()
        compose.onNodeWithTag("page-title").assertTextEquals("انتخاب ورودی")
        compose.onNodeWithText("انتخاب فایل ویدئو").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("شروع دوربین موبایل").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("nav_MORE").performClick()
        compose.onNodeWithTag("nav_MODELS").performScrollTo().performClick()
        compose.onNodeWithTag("page-title").assertTextEquals("مدیریت مدل")
        compose.onNodeWithText("انتخاب مدل آفلاین").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("فقط پیش‌نمایش").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("فایل مدل در دسترس نیست؛ فقط مشاهدهٔ فریم‌ها ممکن است.")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("nav_DASHBOARD").performClick()
        compose.onNodeWithTag("page-title").assertTextEquals("داشبورد")
    }
}
