package com.example.iranplatereader.app.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.app.MainActivity
import com.example.iranplatereader.app.theme.AndroidThemeSettingsStorage
import com.example.iranplatereader.app.theme.ThemeMode
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1080dp-h1920dp")
class ScreenshotTests {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetTheme() {
        check(AndroidThemeSettingsStorage(compose.activity).write(emptyMap()))
    }

    private fun navigate(route: String) {
        if (route in setOf("REPORTS", "HISTORY", "MODELS", "SETTINGS", "ABOUT")) {
            compose.onNodeWithTag("nav_MORE").performClick()
        }
        compose.onNodeWithTag("nav_$route").performClick()
    }

    @Test
    fun dashboardDarkTheme() {
        navigate("SETTINGS")
        compose.onNodeWithTag("theme_DARK").performScrollTo().performClick()
        navigate("DASHBOARD")
        compose.onRoot().captureRoboImage("dashboard_dark.png")
    }

    @Test
    fun dashboardLightTheme() {
        navigate("SETTINGS")
        compose.onNodeWithTag("theme_LIGHT").performScrollTo().performClick()
        navigate("DASHBOARD")
        compose.onRoot().captureRoboImage("dashboard_light.png")
    }

    @Test
    fun reportsScreen() {
        navigate("REPORTS")
        compose.onRoot().captureRoboImage("reports.png")
    }

    @Test
    fun resultsEmptyState() {
        navigate("RESULTS")
        compose.onRoot().captureRoboImage("results_empty.png")
    }

    @Test
    fun settingsScreen() {
        navigate("SETTINGS")
        compose.onRoot().captureRoboImage("settings.png")
    }

    @Test
    fun modelManagerScreen() {
        navigate("MODELS")
        compose.onRoot().captureRoboImage("models.png")
    }
}
