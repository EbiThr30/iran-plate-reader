package com.example.iranplatereader.app

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DemoNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun navigationOpensDemoPages() {
        val pages = listOf(
            "IMPORT" to "انتخاب ورودی",
            "PROCESSING" to "پردازش نمونه",
            "RESULTS" to "نتایج نمونه",
            "VEHICLE" to "جزئیات خودرو نمونه",
            "REPORTS" to "گزارش و خروجی",
            "HISTORY" to "تاریخچه",
            "SETTINGS" to "تنظیمات",
            "ABOUT" to "درباره",
            "DASHBOARD" to "داشبورد",
        )
        for ((route, title) in pages) {
            compose.onNodeWithTag("nav_$route").performScrollTo().performClick()
            compose.onNodeWithTag("page-title").assertTextEquals(title)
        }
    }

    @Test
    fun themeChoicePersistsAcrossActivityRecreation() {
        compose.onNodeWithTag("nav_SETTINGS").performScrollTo().performClick()
        compose.onNodeWithTag("theme_DARK").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("✓ تیره")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("theme_DARK").assertTextContains("✓ تیره")
    }

    @Test
    fun cameraIsOptInOnImportPage() {
        compose.onNodeWithTag("nav_IMPORT").performScrollTo().performClick()
        compose.onNodeWithText("شروع دوربین موبایل").performScrollTo().assertIsDisplayed()
    }
}
