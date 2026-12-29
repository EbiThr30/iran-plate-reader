package com.example.iranplatereader.app.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.app.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DemoScopeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun operationalAppOffersOptInCameraAndHidesDemoControls() {
        compose.onNodeWithContentDescription("نسخهٔ نمایشی. این برنامه در حالت نمایشی است.").assertDoesNotExist()
        listOf("nav_PROCESSING", "nav_VEHICLE", "nav_SAVED").forEach { compose.onNodeWithTag(it).assertDoesNotExist() }
        compose.onNodeWithTag("nav_MODELS").assertExists()
        compose.onNodeWithTag("nav_IMPORT").performScrollTo().performClick()
        compose.onNodeWithText("شروع دوربین موبایل").assertExists()
        compose.onNodeWithTag("nav_RESULTS").performScrollTo().performClick()
        compose.onNodeWithText("کد تخلف نمونه").assertDoesNotExist()
        compose.onNodeWithText("اعمال گروهی نمونه").assertDoesNotExist()
    }
}
