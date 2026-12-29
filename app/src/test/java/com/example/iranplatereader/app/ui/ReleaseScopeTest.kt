package com.example.iranplatereader.app.ui

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.app.DemoNavigation
import com.example.iranplatereader.app.media.VideoImportViewModel
import com.example.iranplatereader.app.theme.ThemeSettings
import com.example.iranplatereader.core.model.DemoFeaturePolicy
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ReleaseScopeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun nonDemoNavigationHidesSamplesAndOffersOptInCamera() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val videoImport = VideoImportViewModel(application)
        compose.setContent {
            MaterialTheme {
                DemoNavigation(
                    settings = ThemeSettings(),
                    saving = false,
                    videoImport = videoImport,
                    demoMode = false,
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
