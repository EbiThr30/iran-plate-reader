package com.example.iranplatereader.app

import android.Manifest
import android.view.View
import android.widget.TimePicker
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.example.iranplatereader.app.media.DecodeStatus
import com.example.iranplatereader.app.media.VideoImportViewModel
import com.example.iranplatereader.app.media.withSyntheticVideo
import com.example.iranplatereader.app.theme.AndroidThemeSettingsStorage
import com.example.iranplatereader.app.theme.ThemeMode
import com.example.iranplatereader.app.theme.ThemeSettings
import com.example.iranplatereader.app.theme.ThemeSettingsRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.hamcrest.Matcher

@RunWith(AndroidJUnit4::class)
class DemoNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetTheme() {
        check(AndroidThemeSettingsStorage(compose.activity).write(emptyMap()))
        compose.activityRule.scenario.recreate()
    }

    @After
    fun clearTheme() {
        check(AndroidThemeSettingsStorage(compose.activity).write(emptyMap()))
    }

    private fun navigate(route: String) {
        if (route in setOf("REPORTS", "HISTORY", "MODELS", "SETTINGS", "ABOUT")) {
            compose.onNodeWithTag("nav_MORE").performClick()
        }
        compose.onNodeWithTag("nav_$route").performClick()
    }

    @Test
    fun navigationOpensOperationalPages() {
        val pages = listOf(
            "IMPORT" to "انتخاب ورودی",
            "RESULTS" to "گروه‌ها و بازبینی",
            "REPORTS" to "گزارش و خروجی",
            "HISTORY" to "تاریخچه",
            "SETTINGS" to "تنظیمات",
            "MODELS" to "مدیریت مدل",
            "ABOUT" to "درباره",
            "DASHBOARD" to "داشبورد",
        )
        for ((route, title) in pages) {
            navigate(route)
            compose.onNodeWithTag("page-title").assertTextEquals(title)
        }
    }

    @Test
    fun inputLinksToActualReviewAndReports() {
        compose.onNodeWithText("شروع نوبت • دوربین یا ویدئو").performScrollTo().performClick()
        compose.onNodeWithTag("page-title").assertTextEquals("انتخاب ورودی")
        compose.onNodeWithText("سوابق ذخیره‌شده و بازبینی دستی").performScrollTo().performClick()
        compose.onNodeWithTag("page-title").assertTextEquals("گروه‌ها و بازبینی")
        navigate("REPORTS")
        compose.onNodeWithTag("page-title").assertTextEquals("گزارش و خروجی")
        compose.onNodeWithText("فقط انتخاب‌های تأییدشده و دارای شواهد قابل خروجی‌اند.", substring = true).performScrollTo().assertIsDisplayed()
        listOf("nav_PROCESSING", "nav_VEHICLE", "nav_SAVED").forEach { compose.onNodeWithTag(it).assertDoesNotExist() }
    }

    @Test
    fun scheduledThemeAndConfiguredTimesPersistAcrossRecreation() {
        val repository = ThemeSettingsRepository(AndroidThemeSettingsStorage(compose.activity))
        navigate("SETTINGS")
        compose.onNodeWithTag("dark-start").performScrollTo().performClick()
        setDialogTime(21, 15)
        val darkTime = "%02d:%02d".format(21, 15)
        val lightTime = "%02d:%02d".format(6, 30)
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("شروع حالت تیره: $darkTime")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("light-start").performScrollTo().performClick()
        setDialogTime(6, 30)
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("شروع حالت روشن: $lightTime")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("theme_SCHEDULED").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("✓ زمان‌بندی")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("theme_SCHEDULED").assertTextContains("✓ زمان‌بندی")
        compose.onNodeWithTag("dark-start").performScrollTo().assertTextContains("شروع حالت تیره: $darkTime")
        compose.onNodeWithTag("light-start").performScrollTo().assertTextContains("شروع حالت روشن: $lightTime")
        check(repository.load() == ThemeSettings(ThemeMode.SCHEDULED, 21 * 60 + 15, 6 * 60 + 30))
    }

    private fun setDialogTime(hour: Int, minute: Int) {
        onView(isAssignableFrom(TimePicker::class.java)).inRoot(isDialog()).perform(object : ViewAction {
            override fun getConstraints(): Matcher<View> = isAssignableFrom(TimePicker::class.java)
            override fun getDescription(): String = "set schedule time"
            override fun perform(uiController: UiController, view: View) {
                (view as TimePicker).hour = hour
                view.minute = minute
            }
        })
        onView(withText(android.R.string.ok)).inRoot(isDialog()).perform(click())
    }

    @Test
    fun openTimePickerIsDismissedOnRecreationWithoutPersistingUnconfirmedTime() {
        val repository = ThemeSettingsRepository(AndroidThemeSettingsStorage(compose.activity))
        navigate("SETTINGS")
        compose.onNodeWithTag("dark-start").performScrollTo().performClick()
        onView(isAssignableFrom(TimePicker::class.java)).inRoot(isDialog()).check(matches(isDisplayed()))
        // Rotate/recreate while the native picker still owns the foreground window.
        compose.activityRule.scenario.recreate()
        assertNull(repository.load().darkStart)
        // The new activity must be able to open the focused picker and save a choice.
        compose.onNodeWithTag("dark-start").performScrollTo().performClick()
        setDialogTime(21, 15)
        val selected = "شروع حالت تیره: %02d:%02d".format(21, 15)
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText(selected)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dark-start").assertTextContains(selected)
        assertEquals(21 * 60 + 15, repository.load().darkStart)
    }

    @Test
    fun themeChoicePersistsAcrossActivityRecreation() {
        navigate("SETTINGS")
        compose.onNodeWithTag("theme_DARK").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("✓ تیره")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("theme_DARK").assertTextContains("✓ تیره")
    }

    @Test
    fun lightAndSystemChoicesPersistAcrossActivityRecreation() {
        val repository = ThemeSettingsRepository(AndroidThemeSettingsStorage(compose.activity))
        navigate("SETTINGS")
        for ((mode, label) in listOf(ThemeMode.LIGHT to "روشن", ThemeMode.SYSTEM to "پیروی از سیستم")) {
            compose.onNodeWithTag("theme_${mode.name}").performScrollTo().performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(androidx.compose.ui.test.hasText("✓ $label")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.activityRule.scenario.recreate()
            compose.onNodeWithTag("theme_${mode.name}").performScrollTo().assertTextContains("✓ $label")
            check(repository.load().mode == mode)
        }
    }

    @Test
    fun laterScopeFeaturesAreAbsentFromDefaultNavigation() {
        navigate("MODELS")
        compose.onNodeWithTag("page-title").assertTextEquals("مدیریت مدل")
        navigate("SETTINGS")
        compose.onNodeWithText("حساب و قفل").assertExists()
        val cameraPermission = ContextCompat.checkSelfPermission(compose.activity, Manifest.permission.CAMERA)
        navigate("IMPORT")
        compose.onNodeWithText("شروع دوربین موبایل").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("بدون مدل معتبر فقط پیش‌نمایش ممکن است", substring = true)
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("موارد ثبت‌شده برای بازبینی در این نوبت:", substring = true).assertDoesNotExist()
        compose.onNodeWithText("توقف دوربین").assertDoesNotExist()
        compose.onNodeWithText("زمان فریم دوربین:", substring = true).assertDoesNotExist()
        compose.onNodeWithText("برای پیش‌نمایش، اجازهٔ دوربین لازم است.").assertDoesNotExist()
        assertEquals(cameraPermission, ContextCompat.checkSelfPermission(compose.activity, Manifest.permission.CAMERA))
        navigate("RESULTS")
        compose.onNodeWithText("کد تخلف نمونه").assertDoesNotExist()
        compose.onNodeWithText("اعمال گروهی نمونه").assertDoesNotExist()
    }

    @Test
    fun inputReportsCompletedPreviewWithoutRecognition() = withSyntheticVideo("synthetic-abstract-negative-empty.mp4") { _, uri ->
        navigate("IMPORT")
        val activity = compose.activity
        val vm = compose.runOnIdle { ViewModelProvider(activity)[VideoImportViewModel::class.java] }
        try {
            compose.runOnIdle { vm.select(uri) }
            compose.waitUntil(15_000) {
                val state = vm.state.value
                state.error != null || (state.metadata != null && !state.reading)
            }
            assertNull(vm.state.value.error)
            compose.onNodeWithTag("video_start").performScrollTo().performClick()
            compose.waitUntil(25_000) { vm.state.value.decodeStatus in setOf(DecodeStatus.COMPLETE, DecodeStatus.ERROR) }
            assertEquals(DecodeStatus.COMPLETE, vm.state.value.decodeStatus)
            compose.onNodeWithText("رمزگشایی فریم‌ها تمام شد.").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("فقط پیش‌نمایش انجام شد؛ هیچ آزمون تشخیص یا ثبت خودکار انجام نشد.").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("مهر زمانی فایل، نه تاریخ و ساعت واقعی", substring = true).performScrollTo().assertIsDisplayed()
        } finally {
            compose.runOnIdle { vm.cancel() }
        }
    }

    @Test
    fun videoOptionsSurviveNavigationAndThemeChange() {
        navigate("IMPORT")
        compose.onNodeWithTag("sampling_ECONOMY").performScrollTo().performClick()
        compose.onNodeWithTag("resolution_STANDARD").performScrollTo().performClick()
        navigate("SETTINGS")
        compose.onNodeWithTag("theme_DARK").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("✓ تیره")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("sampling_ECONOMY").performScrollTo().assertTextContains("✓", substring = true)
        navigate("IMPORT")
        compose.onNodeWithTag("sampling_ECONOMY").performScrollTo().assertTextContains("✓", substring = true)
        compose.onNodeWithTag("resolution_STANDARD").performScrollTo().assertTextContains("✓", substring = true)
        // Simulate Activity recreation without changing emulator orientation or
        // claiming process-death persistence. The activity-scoped VM must survive.
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("sampling_ECONOMY").performScrollTo().assertTextContains("✓", substring = true)
        compose.onNodeWithTag("resolution_STANDARD").performScrollTo().assertTextContains("✓", substring = true)
        compose.onNodeWithTag("project-name").assertDoesNotExist()
    }
}
