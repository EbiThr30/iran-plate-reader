package com.example.iranplatereader.app

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.iranplatereader.core.database.BatchEntity
import com.example.iranplatereader.core.database.PlateEntryEntity
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.database.ProjectEntity
import com.example.iranplatereader.core.database.VehicleResultEntity
import com.example.iranplatereader.core.database.VehicleTrackEntity
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Real installed-app screens on a disposable emulator, only with empty or invented data.
 *  Never run against a physical device or a database containing operator records.
 */
@RunWith(AndroidJUnit4::class)
class OperationalScreensAuditTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun screen(route: String, title: String) {
        if (route in setOf("REPORTS", "HISTORY", "MODELS", "SETTINGS", "ABOUT")) compose.onNodeWithTag("nav_MORE").performClick()
        compose.onNodeWithTag("nav_$route").performClick()
        compose.onNodeWithTag("page-title").performScrollTo().assertTextEquals(title)
    }

    private fun expect(text: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForViolationCatalog() {
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("violation_title") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("violation_title").assertIsEnabled()
    }

    /** Set the real editable TextField in one semantics operation, then close IME
     * before interacting with a separate control in the small emulator viewport. */
    private fun enterViolationTitle(value: String) {
        waitForViolationCatalog()
        val field = compose.onNodeWithTag("violation_title").performScrollTo()
            .assertIsDisplayed().assertIsEnabled()
        field.performTextReplacement(value)
        compose.waitForIdle()
        assertEquals(value, field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        hideIme()
        assertEquals(value, field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    private fun clickViolationAction(matcher: SemanticsMatcher) {
        compose.waitUntil(10_000) {
            compose.onAllNodes(matcher and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(matcher).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
    }

    private fun finishViolationChange() {
        waitForViolationCatalog()
        compose.onNodeWithText("خواندن یا ذخیرهٔ فهرست انجام نشد.").assertDoesNotExist()
    }

    private fun selectDarkTheme() {
        screen("SETTINGS", "تنظیمات")
        compose.onNodeWithTag("theme_DARK").performScrollTo().performClick()
        expect("✓ تیره")
        compose.onNodeWithTag("theme_DARK").assertTextContains("✓ تیره")
    }

    private fun hideIme() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val window = compose.activity.window
        instrumentation.runOnMainSync {
            WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.ime())
        }
        compose.waitUntil(5_000) {
            var hidden = false
            instrumentation.runOnMainSync {
                hidden = ViewCompat.getRootWindowInsets(window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) == false
            }
            hidden
        }
        compose.waitForIdle()
    }

    private data class ForegroundState(val focused: Boolean, val activePackage: String?) {
        fun matches(target: String) = focused && activePackage == target
    }

    /** A valid PNG is not proof of an unobstructed app screen. In particular a
     * launcher ANR can sit over the app while its Compose semantics still pass. */
    private fun foregroundState(): ForegroundState {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var focused = false
        instrumentation.runOnMainSync { focused = compose.activity.window.decorView.hasWindowFocus() }
        val root = instrumentation.uiAutomation.rootInActiveWindow
        val activePackage = root?.packageName?.toString()
        @Suppress("DEPRECATION")
        root?.recycle()
        return ForegroundState(focused, activePackage)
    }

    private fun snap(name: String, anchor: SemanticsNodeInteraction? = null) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val target = instrumentation.targetContext.packageName
        val directory = File(instrumentation.targetContext.filesDir, "synthetic-screenshots")
        check(directory.isDirectory || directory.mkdirs())
        val outputFile = File(directory, "$name.png")
        // A failed recapture must not leave the old PNG eligible for the manifest.
        check(!outputFile.exists() || outputFile.delete())
        hideIme()
        anchor?.performScrollTo()?.assertIsDisplayed()
        compose.waitForIdle()
        instrumentation.waitForIdleSync()

        // Accessibility root can be briefly absent during navigation even when
        // the Activity has focus. Wait, but never accept a null/foreign root or
        // missing focus. If a capture loses this guarantee, discard it and try
        // a fresh capture within the same bounded deadline. No dialogs hidden.
        val deadline = SystemClock.elapsedRealtime() + 8_000L
        var last: ForegroundState
        do {
            last = foregroundState()
            if (last.matches(target)) {
                val bitmap = instrumentation.uiAutomation.takeScreenshot()
                if (bitmap != null) {
                    try {
                        last = foregroundState()
                        if (last.matches(target)) {
                            outputFile.outputStream().use { output ->
                                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                            }
                            return
                        }
                    } catch (failure: Throwable) {
                        outputFile.delete()
                        throw failure
                    } finally { bitmap.recycle() }
                }
            }
            SystemClock.sleep(100L)
        } while (SystemClock.elapsedRealtime() < deadline)
        error("Screenshot $name is not an unobstructed app window after waiting: focus=${last.focused}, activePackage=${last.activePackage}")
    }

    private fun requireEmptyDb() {
        val db = PlateReaderDatabase.create(compose.activity.applicationContext)
        try { runBlocking { assertEquals(0, db.plateEntryDao().countAll()) } }
        finally { db.close() }
    }

    @Test fun captureOperationalMenusAndSettings() {
        requireEmptyDb()
        listOf("nav_PROCESSING", "nav_VEHICLE", "nav_SAVED").forEach {
            compose.onNodeWithTag(it).assertDoesNotExist()
        }
        selectDarkTheme()
        screen("DASHBOARD", "داشبورد")
        compose.onNodeWithTag("app-brand-icon").assertIsDisplayed()
        expect("پیش‌نمایش و رمزگشایی محلی")
        expect("برای خواندن پلاک، مدل آفلاین را در «بیشتر ← مدیریت مدل» نصب و آزمایش کنید. نتیجه‌ها نیاز به بازبینی دارند.")
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("dashboard_count_0") and hasText("0")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dashboard_count_0").assertTextEquals("0")
        expect("هنوز رکوردی در حافظهٔ محلی ثبت نشده است.")
        expect("این آمار فقط رکوردهای ذخیره‌شده را می‌شمارد؛ تعداد فریم‌های پیش‌نمایش نیست.")
        compose.onNode(hasTestTag("page-title") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertIsDisplayed()
        compose.onNode(hasText("هنوز رکوردی در حافظهٔ محلی ثبت نشده است.") and SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)).assertExists()
        expect("سوابق ذخیره‌شده و بازبینی دستی")
        snap("01-dashboard", compose.onNodeWithTag("page-title"))
        screen("IMPORT", "انتخاب ورودی")
        compose.onNodeWithText("انتخاب فایل ویدئو").assertIsEnabled()
        expect("برای تشخیص، مدل آفلاین معتبر لازم است؛ بدون مدل فقط پیش‌نمایش ممکن است")
        compose.onNodeWithText("انتخاب مدل آفلاین").performScrollTo().assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("جایگزینی فایل مدل نامعتبر").assertDoesNotExist()
        snap("02-import", compose.onNodeWithTag("page-title"))
        compose.onNodeWithTag("sampling_ECONOMY").performScrollTo().performClick()
        compose.onNodeWithTag("sampling_ECONOMY").assertTextContains("✓", substring = true)
        expect("بدون مدل معتبر فقط پیش‌نمایش ممکن است")
        // Sampling choices are independent and require no camera permission to configure.
        compose.onNodeWithTag("camera_sampling_ECONOMY").performScrollTo().assertTextContains("✓", substring = true)
        compose.onNodeWithTag("camera_sampling_DETAIL").performScrollTo().performClick()
        compose.onNodeWithTag("camera_sampling_DETAIL").assertTextContains("✓", substring = true)
        compose.onNodeWithTag("sampling_ECONOMY").performScrollTo().assertTextContains("✓", substring = true)
        compose.onNodeWithTag("camera_measured_rate").assertDoesNotExist()
        compose.onNodeWithTag("camera_sampling_ECONOMY").performScrollTo().performClick()
        compose.onNodeWithTag("camera_start").performScrollTo().assertIsDisplayed().assertIsEnabled()
        snap("03-import-camera")
        screen("RESULTS", "گروه‌ها و بازبینی")
        expect("هیچ گروه ذخیره‌شده‌ای وجود ندارد.")
        compose.onNodeWithTag("review_date_panel").assertDoesNotExist()
        snap("04-results-empty", compose.onNodeWithTag("page-title"))
        screen("REPORTS", "گزارش و خروجی")
        expect("هیچ گروه ذخیره‌شده‌ای وجود ندارد.")
        compose.onNodeWithTag("date_start").performScrollTo().performTextInput("2026-02-31")
        expect("بازهٔ تاریخ نامعتبر")
        compose.onNodeWithTag("date_start").performTextClearance()
        snap("05-reports-empty", compose.onNodeWithTag("page-title"))
        screen("HISTORY", "تاریخچه")
        expect("تعداد گروه‌های نمایش‌داده‌شده")
        snap("06-history-empty", compose.onNodeWithTag("page-title"))
        screen("MODELS", "مدیریت مدل")
        expect("وضعیت مدل آفلاین")
        expect("فقط پیش‌نمایش")
        compose.onNodeWithText("اجرای مدل تأیید شد").assertDoesNotExist()
        expect("فایل مدل در دسترس نیست؛ فقط مشاهدهٔ فریم‌ها ممکن است.")
        compose.onNodeWithText("انتخاب مدل آفلاین").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("بررسی دوبارهٔ وضعیت فایل").performScrollTo().performClick()
        expect("فقط پیش‌نمایش")
        compose.onNodeWithText("اجرای مدل تأیید شد").assertDoesNotExist()
        expect("فایل مدل در دسترس نیست؛ فقط مشاهدهٔ فریم‌ها ممکن است.")
        compose.onNodeWithText("انتخاب مدل آفلاین").performScrollTo().assertIsDisplayed()
        snap("07-models")
        screen("SETTINGS", "تنظیمات")
        expect("✓ تیره")
        snap("08-settings-general", compose.onNodeWithTag("page-title"))
        compose.onNodeWithTag("sampling_ECONOMY").performScrollTo().assertTextContains("✓", substring = true)
        compose.onNodeWithTag("resolution_STANDARD").performScrollTo().performClick()
        compose.onNodeWithTag("resolution_STANDARD").assertTextContains("✓", substring = true)
        snap("09-settings-processing")
        compose.onNodeWithTag("page-title").performScrollTo()
        compose.onNodeWithText("تخلفات").performScrollTo().performClick()
        expect("انواع تخلف دستی")
        waitForViolationCatalog()
        expect("هنوز عنوانی ثبت نشده است.")
        compose.onNodeWithTag("violation_add").assertIsNotEnabled()
        snap("10-settings-violations-empty", compose.onNodeWithTag("page-title"))
        val prefix = "عنوان آزمایشی UI"
        val db = PlateReaderDatabase.create(compose.activity.applicationContext)
        try {
            // The test starts from an empty disposable catalog, not operator data.
            assertTrue(runBlocking { db.violationTypeDao().getAll().isEmpty() })
            enterViolationTitle(prefix)
            clickViolationAction(hasTestTag("violation_add"))
            finishViolationChange()
            val added = runBlocking { db.violationTypeDao().getAll().single() }
            assertEquals(prefix, added.label)
            assertTrue(added.isActive)
            expect("$prefix • فعال")
            compose.onNodeWithText("$prefix • فعال").performScrollTo()
            snap("11-settings-violation-added")

            val replacementTitle = "$prefix جدید"
            enterViolationTitle(replacementTitle)
            clickViolationAction(hasText("جایگزینی با عنوان جدید"))
            finishViolationChange()
            val replaced = runBlocking { db.violationTypeDao().getAll() }
            assertFalse(replaced.single { it.id == added.id }.isActive)
            val replacement = replaced.single { it.label == replacementTitle }
            assertTrue(replacement.isActive)
            assertNotEquals(added.id, replacement.id)
            expect("$prefix جدید • فعال")

            clickViolationAction(hasText("غیرفعال کردن"))
            finishViolationChange()
            assertFalse(runBlocking { db.violationTypeDao().getAll().single { it.id == replacement.id }.isActive })
            expect("$prefix جدید • غیرفعال")
        } finally {
            try {
                runBlocking {
                    db.violationTypeDao().getAll().filter { it.label.startsWith(prefix) }.forEach {
                        db.violationTypeDao().deleteById(it.id)
                    }
                }
            } finally { db.close() }
        }
        compose.onNodeWithTag("page-title").performScrollTo()
        compose.onNodeWithText("منابع ورودی").performScrollTo().performClick()
        expect("دوربین خارجی / شبکه‌ای: در این نسخه متصل نمی‌شود")
        snap("12-settings-sources", compose.onNodeWithTag("page-title"))
        compose.onNodeWithTag("page-title").performScrollTo()
        compose.onNodeWithText("حساب و قفل").performScrollTo().performClick()
        expect("قفل محلی برنامه")
        snap("13-settings-account-lock", compose.onNodeWithTag("page-title"))
        screen("ABOUT", "درباره")
        expect("هیچ ادعایی درباره دقت")
        snap("14-about", compose.onNodeWithTag("page-title"))
        compose.onNodeWithText("مشاهده متن مجوز فونت").performScrollTo().performClick()
        compose.onNodeWithText("بستن متن مجوز فونت").assertExists()
        snap("15-about-license")

        // The previous dark captures remain mandatory; capture a real light
        // theme selected through the existing persisted settings UI as well.
        screen("SETTINGS", "تنظیمات")
        compose.onNodeWithText("عمومی").performScrollTo().performClick()
        compose.onNodeWithTag("theme_LIGHT").performScrollTo().performClick()
        expect("✓ روشن")
        compose.onNodeWithTag("theme_LIGHT").assertTextContains("✓ روشن")
        snap("21-light-settings", compose.onNodeWithTag("page-title"))
        screen("DASHBOARD", "داشبورد")
        compose.onNodeWithTag("app-brand-icon").assertIsDisplayed()
        expect("پیش‌نمایش و رمزگشایی محلی")
        expect("برای خواندن پلاک، مدل آفلاین را در «بیشتر ← مدیریت مدل» نصب و آزمایش کنید. نتیجه‌ها نیاز به بازبینی دارند.")
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("dashboard_count_0") and hasText("0")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("dashboard_count_0").assertTextEquals("0")
        expect("هنوز رکوردی در حافظهٔ محلی ثبت نشده است.")
        snap("22-light-dashboard", compose.onNodeWithTag("page-title"))
        screen("IMPORT", "انتخاب ورودی")
        compose.onNodeWithText("انتخاب فایل ویدئو").assertIsEnabled()
        expect("برای تشخیص، مدل آفلاین معتبر لازم است؛ بدون مدل فقط پیش‌نمایش ممکن است")
        compose.onNodeWithText("انتخاب مدل آفلاین").performScrollTo().assertIsDisplayed().assertIsEnabled()
        snap("23-light-import", compose.onNodeWithTag("page-title"))
        screen("REPORTS", "گزارش و خروجی")
        expect("فقط انتخاب‌های تأییدشده و دارای شواهد قابل خروجی‌اند.")
        expect("هیچ گروه ذخیره‌شده‌ای وجود ندارد.")
        snap("24-light-reports", compose.onNodeWithTag("page-title"))
        screen("SETTINGS", "تنظیمات")
        compose.onNodeWithText("عمومی").performScrollTo().performClick()
        compose.onNodeWithTag("theme_DARK").performScrollTo().performClick()
        expect("✓ تیره")
    }

    @Test fun dashboardRefreshReadsLocalChangesAndReloadsAfterNavigation() {
        requireEmptyDb()
        fun expectCounts(total: String, pending: String) {
            compose.waitUntil(10_000) {
                compose.onAllNodes(hasTestTag("dashboard_count_0") and hasText(total)).fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodes(hasTestTag("dashboard_count_1") and hasText(pending)).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("dashboard_count_0").assertTextEquals(total)
            compose.onNodeWithTag("dashboard_count_1").assertTextEquals(pending)
        }
        screen("DASHBOARD", "داشبورد")
        expectCounts("0", "0")
        val db = PlateReaderDatabase.create(compose.activity.applicationContext)
        try {
            runBlocking {
                db.projectDao().insert(ProjectEntity("ui-dash-p","Synthetic dashboard fixture",1,0,"VIDEO_FILE",null,1,1))
                db.vehicleTrackDao().upsert(VehicleTrackEntity("ui-dash-t","ui-dash-p",0,1,1,1,1))
                db.vehicleResultDao().upsert(VehicleResultEntity("ui-dash-r","ui-dash-t",null,null,null,"SYNTHETIC",0.0,"needs_review",null,null))
                db.batchDao().upsert(BatchEntity("ui-dash-b","Synthetic dashboard batch","ui-dash-p",1,0))
                db.plateEntryDao().upsert(PlateEntryEntity("ui-dash-e","ui-dash-b","ui-dash-t","ui-dash-r"))
            }
            // A second Room handle writes; the visible snapshot must refresh on request.
            compose.onNodeWithTag("dashboard_refresh").performScrollTo().assertIsEnabled().performClick()
            expectCounts("1", "1")
            screen("IMPORT", "انتخاب ورودی")
            runBlocking { assertEquals(1, db.projectDao().deleteById("ui-dash-p")) }
            // Re-entering Home refreshes without an explicit button press.
            screen("DASHBOARD", "داشبورد")
            expectCounts("0", "0")
        } finally {
            // A failed fixture cleanup must still release its independently opened handle.
            try { runBlocking { db.projectDao().deleteById("ui-dash-p") } }
            finally { db.close() }
        }
    }

    @Test fun captureSyntheticRecordAndVerifyApprovalGates() {
        requireEmptyDb()
        selectDarkTheme()
        val db = PlateReaderDatabase.create(compose.activity.applicationContext)
        try {
            runBlocking {
                db.projectDao().insert(ProjectEntity("ui-audit-p","نوبت آزمایشی UI",1,0,"VIDEO_FILE",null,1,1))
                db.vehicleTrackDao().upsert(VehicleTrackEntity("ui-audit-t","ui-audit-p",0,1,1,1,1))
                db.vehicleResultDao().upsert(VehicleResultEntity("ui-audit-r","ui-audit-t",null,null,null,"TEST-ONLY",0.0,"needs_review",null,null))
                db.batchDao().upsert(BatchEntity("ui-audit-b","گروه آزمایشی UI","ui-audit-p",1,0))
                db.plateEntryDao().upsert(PlateEntryEntity("ui-audit-e","ui-audit-b","ui-audit-t","ui-audit-r"))
            }
            screen("RESULTS", "گروه‌ها و بازبینی")
            expect("گروه آزمایشی UI")
            compose.onNodeWithTag("batch_ui-audit-b").performScrollTo()
            snap("16-results-fixture")
            compose.onNodeWithTag("batch_ui-audit-b").performClick()
            expect("کل: 1")
            compose.onNodeWithTag("export_zip").performScrollTo().assertIsNotEnabled()
            compose.onNodeWithTag("filter_plate").performScrollTo().performTextInput("not-present")
            expect("رکوردی با این فیلتر پیدا نشد")
            snap("17-report-filters", compose.onNodeWithText("رکوردی با این فیلتر پیدا نشد", substring = true))
            compose.onNodeWithTag("filter_plate").performTextClearance()
            expect("TEST-ONLY")
            compose.onNodeWithTag("record_ui-audit-e").performScrollTo().performClick()
            expect("بازبینی رکورد")
            compose.onNodeWithText("بازبینی رکورد").performScrollTo()
            snap("18-review-detail")
            // Replace the synthetic fixture in one semantics operation and verify it
            // before closing the IME and interacting with the separate save control.
            val field = compose.onNodeWithTag("manual_plate").performScrollTo()
                .assertIsDisplayed().assertIsEnabled()
            field.performTextReplacement("TEST-CORRECTED")
            compose.waitForIdle()
            assertEquals("TEST-CORRECTED", field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
            hideIme()
            assertEquals("TEST-CORRECTED", field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
            compose.onNodeWithText("ذخیره پلاک و نیازمند بازبینی").performScrollTo()
                .assertIsDisplayed().assertIsEnabled().performClick()
            compose.waitUntil(10_000) { runBlocking { db.plateEntryDao().findById("ui-audit-e")?.manualPlateText == "TEST-CORRECTED" } }
            expect("پلاک دستی و تصمیم")
            compose.onNodeWithText("تأیید دستی").performScrollTo().assertIsNotEnabled()
            snap("19-review-edit", compose.onNodeWithText("تأیید دستی"))
            compose.onNodeWithText("رد").performScrollTo().performClick()
            expect("بازکردن دوباره برای بازبینی")
            compose.onNodeWithText("بازکردن دوباره برای بازبینی").performScrollTo()
            snap("20-review-rejected")
            compose.onNodeWithText("بازکردن دوباره برای بازبینی").performClick()
            expect("ذخیره پلاک و نیازمند بازبینی")
        } finally {
            // A failed fixture cleanup must still release its independently opened handle.
            try { runBlocking { db.projectDao().deleteById("ui-audit-p") } }
            finally { db.close() }
        }
    }
}
