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

    @Test
    fun dashboardDarkTheme() {
        compose.onNodeWithTag("nav_SETTINGS").performScrollTo().performClick()
        compose.onNodeWithTag("theme_DARK").performScrollTo().performClick()
        compose.onNodeWithTag("nav_DASHBOARD").performScrollTo().performClick()
        compose.onRoot().captureRoboImage("dashboard_dark.png")
    }

    @Test
    fun dashboardLightTheme() {
        compose.onNodeWithTag("nav_SETTINGS").performScrollTo().performClick()
        compose.onNodeWithTag("theme_LIGHT").performScrollTo().performClick()
        compose.onNodeWithTag("nav_DASHBOARD").performScrollTo().performClick()
        compose.onRoot().captureRoboImage("dashboard_light.png")
    }

    @Test
    fun resultsWithMockData() {
        compose.onNodeWithTag("nav_RESULTS").performScrollTo().performClick()
        compose.onRoot().captureRoboImage("results_with_data.png")
    }

    @Test
    fun resultsEmptyState() {
        compose.onNodeWithTag("nav_IMPORT").performScrollTo().performClick()
        compose.onRoot().captureRoboImage("results_empty.png")
    }

    @Test
    fun settingsScreen() {
        compose.onNodeWithTag("nav_SETTINGS").performScrollTo().performClick()
        compose.onRoot().captureRoboImage("settings.png")
    }

    @Test
    fun vehicleDetailScreen() {
        compose.onNodeWithTag("nav_VEHICLE").performScrollTo().performClick()
        compose.onRoot().captureRoboImage("vehicle_detail.png")
    }
}
