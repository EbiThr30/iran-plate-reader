package com.example.iranplatereader.app.ui.batch

import android.app.Activity
import android.content.ActivityNotFoundException
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import com.example.iranplatereader.app.ui.export.ExportScreen
import com.example.iranplatereader.app.ui.export.isEligibleForExport
import com.example.iranplatereader.app.ui.export.writeBatch
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import com.example.iranplatereader.app.media.EvidenceStore
import com.example.iranplatereader.app.media.DecodeStatus
import com.example.iranplatereader.app.media.VideoImportState
import com.example.iranplatereader.app.media.VideoRecognitionMode
import com.example.iranplatereader.app.ui.dashboard.DashboardLiveStats
import com.example.iranplatereader.app.ui.dashboard.rememberDashboardSnapshot
import com.example.iranplatereader.app.ui.LocalUiDatabase
import com.example.iranplatereader.core.export.EvidenceImageId
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.core.database.BatchEntity
import com.example.iranplatereader.core.database.PlateEntryEntity
import com.example.iranplatereader.core.database.PlateObservationEntity
import com.example.iranplatereader.app.ui.system.UiSystemTokens
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.database.ProjectEntity
import com.example.iranplatereader.core.database.VehicleResultEntity
import com.example.iranplatereader.core.database.VehicleTrackEntity
import com.example.iranplatereader.core.database.ViolationTypeEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomBatchScreenTest {
    @get:Rule val compose = createComposeRule()
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), PlateReaderDatabase::class.java,
    ).build()

    @After fun close() = db.close()

    @Test
    fun dashboardReadsHistoryOnlyOnTriggersWhileLiveDecodeCountersChange() {
        val foreground = mutableStateOf(true)
        val refresh = mutableStateOf(0)
        val video = mutableStateOf(VideoImportState(decodeStatus = DecodeStatus.RUNNING,
            recognized = 2, decodedFrames = 20, recognitionMode = VideoRecognitionMode.LOCAL_MODEL))
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val activeModes = mutableListOf<Boolean>()
        compose.setContent {
            MaterialTheme {
                val state = video.value
                val snapshot = rememberDashboardSnapshot(foreground.value, state.decodeStatus, refresh.value) { active ->
                    activeModes += active
                    listOf(calls.incrementAndGet())
                }
                Column {
                    Text(snapshot.counts?.firstOrNull()?.toString() ?: "—", Modifier.testTag("snapshot_count"))
                    DashboardLiveStats(state)
                }
            }
        }
        fun expectReads(expected: Int) {
            compose.waitUntil(5_000) { calls.get() >= expected }
            compose.onNodeWithTag("snapshot_count").assertTextEquals(expected.toString())
            assertEquals(expected, calls.get())
        }
        expectReads(1)
        compose.onNodeWithTag("dashboard_live_session").assertIsDisplayed()
        compose.onNodeWithTag("dashboard_snapshot_notice").assertIsDisplayed()
        compose.onNodeWithTag("dashboard_live_frames").assertTextEquals("فریم‌های خوانده‌شده در این ویدئو: 20")
        compose.onNodeWithTag("dashboard_live_records").assertTextEquals("گروه‌های ثبت‌شده برای بازبینی در این ویدئو: 2")
        // Multiple old three-second intervals pass, and many frame updates recompose the
        // actual dashboard helpers. The full-history loader must still be called only once.
        repeat(4) { n ->
            compose.runOnIdle { video.value = video.value.copy(decodedFrames = 30L + n, recognized = 3 + n) }
            compose.mainClock.advanceTimeBy(3_100L)
            compose.waitForIdle()
        }
        assertEquals(1, calls.get())
        compose.onNodeWithTag("snapshot_count").assertTextEquals("1")
        compose.onNodeWithTag("dashboard_live_frames").assertTextEquals("فریم‌های خوانده‌شده در این ویدئو: 33")
        compose.onNodeWithTag("dashboard_live_records").assertTextEquals("گروه‌های ثبت‌شده برای بازبینی در این ویدئو: 6")
        compose.runOnIdle { refresh.value++ }
        expectReads(2)
        compose.runOnIdle { video.value = video.value.copy(recognitionMode = VideoRecognitionMode.DECODE_ONLY) }
        compose.onNodeWithTag("dashboard_live_records").assertTextEquals("فقط رمزگشایی؛ تشخیص پلاک اجرا نشده است.")
        assertEquals(2, calls.get())
        compose.runOnIdle { video.value = video.value.copy(decodeStatus = DecodeStatus.PAUSED) }
        expectReads(3)
        compose.onNodeWithTag("dashboard_live_session").assertDoesNotExist()
        compose.runOnIdle { foreground.value = false }
        compose.onNodeWithTag("snapshot_count").assertTextEquals("—")
        assertEquals(3, calls.get())
        compose.runOnIdle { foreground.value = true }
        expectReads(4)
        compose.runOnIdle { assertEquals(listOf(true, true, false, false), activeModes) }
    }

    @Test
    fun exportPickerFailureAndCancellationClearPendingWithoutClaimingSuccess() {
        var requests = 0
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                requests++
                if (requests == 1) throw ActivityNotFoundException("synthetic picker failure")
                dispatchResult(requestCode, Activity.RESULT_CANCELED, null)
            }
        }
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = registry
        }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                MaterialTheme {
                    // Only the presentation's destination error/cancel contract.
                    // No actual record, external provider, URI or export write.
                    ExportScreen("synthetic-batch", db, setOf("synthetic-test"), true, emptyList())
                }
            }
        }
        compose.onNodeWithTag("export_csv").performClick()
        compose.onNodeWithText("باز کردن انتخاب مقصد ممکن نشد؛ خروجی جدیدی ذخیره نشد.").assertExists()
        compose.onNodeWithTag("export_csv").performClick()
        compose.onNodeWithText("انتخاب مقصد لغو شد؛ خروجی جدیدی ذخیره نشد.").assertExists()
        compose.onNodeWithText("ذخیره شد", substring = true).assertDoesNotExist()
        compose.runOnIdle { assertEquals(2, requests) }
        assertEquals(0, runBlocking { db.plateEntryDao().countAll() })
    }


    @Test
    fun emptyDatabaseDoesNotShowSampleData() {
        compose.setContent { MaterialTheme { RoomBatchScreen(db) } }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("هیچ گروه ذخیره‌شده‌ای وجود ندارد.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("خودرو نمونه ۱").assertDoesNotExist()
        compose.onNodeWithTag("review_groups_panel").assertExists()
        compose.onNodeWithTag("review_date_panel").assertExists()
        compose.onNodeWithText("تعداد گروه‌های نمایش‌داده‌شده: 0").assertExists()
        compose.onNodeWithTag("date_start").performScrollTo().performTextInput("invalid-date")
        val warning = "بازهٔ تاریخ نامعتبر است؛ تاریخ ابتدا نباید پس از انتها باشد."
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(warning).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(LiveRegionMode.Polite,
            compose.onNodeWithText(warning).fetchSemanticsNode().config[SemanticsProperties.LiveRegion])
        compose.onNodeWithTag("date_start").performTextClearance()
    }

    @Test
    fun historyNameAndSourceFiltersCombineAndClear() {
        runBlocking {
            db.projectDao().insert(ProjectEntity("video", "synthetic video", 1, 0, "VIDEO_FILE", null, 1, 1))
            db.projectDao().insert(ProjectEntity("camera", "synthetic camera", 1, 0, "LIVE_CAMERA", null, 1, 1))
            db.batchDao().upsert(BatchEntity("v", "گروه ۱۲", "video", 1, 0))
            db.batchDao().upsert(BatchEntity("c", "گروه ۱۲", "camera", 1, 0))
            db.batchDao().upsert(BatchEntity("other", "گروه ۹۹", "video", 1, 0))
        }
        compose.setContent { MaterialTheme { RoomBatchScreen(db, pageTitle = "تاریخچه", historyView = true) } }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("batch_v").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("history_search").performScrollTo().performTextInput("12")
        compose.onNodeWithTag("batch_v").assertExists()
        compose.onNodeWithTag("batch_c").assertExists()
        compose.onNodeWithTag("batch_other").assertDoesNotExist()
        compose.onNodeWithTag("history_source_VIDEO_FILE").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("batch_v").assertExists()
        compose.onNodeWithTag("batch_c").assertDoesNotExist()
        compose.onNodeWithTag("history_clear_filters").performScrollTo().performClick()
        compose.onNodeWithTag("history_source_all").assertIsSelected()
        compose.onNodeWithTag("batch_v").assertExists()
        compose.onNodeWithTag("batch_c").assertExists()
        compose.onNodeWithTag("batch_other").assertExists()
    }

    /** Default UI handle remains usable after real composition removal. Run
     * only on the synthetic, empty disposable emulator, never an operator DB. */
    @Test
    fun defaultUiDatabaseSurvivesReviewScreenRemovalAndRemount() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val shared = LocalUiDatabase.get(context)
        runBlocking { assertEquals(0, shared.plateEntryDao().countAll()) }
        val visible = mutableStateOf(true)
        compose.setContent {
            MaterialTheme { if (visible.value) RoomBatchScreen() }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("هیچ گروه ذخیره‌شده‌ای وجود ندارد.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle { visible.value = false }
        compose.waitForIdle()
        compose.onNodeWithTag("review_groups_panel").assertDoesNotExist()
        assertSame(shared, LocalUiDatabase.get(context))
        assertTrue(shared.isOpen)
        // A separate caller-owned handle remains usable, too.
        val independent = PlateReaderDatabase.create(context)
        try {
            runBlocking { assertEquals(0, independent.plateEntryDao().countAll()) }
        } finally { independent.close() }
        compose.runOnIdle { visible.value = true }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("هیچ گروه ذخیره‌شده‌ای وجود ندارد.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertSame(shared, LocalUiDatabase.get(context))
        assertTrue(shared.isOpen)
    }

    @Test
    fun rowWithMissingEvidenceDisplaysSafeWarningInsteadOfAnotherImage() {
        val store = EvidenceStore(ApplicationProvider.getApplicationContext<Context>())
        val bitmap = Bitmap.createBitmap(24, 12, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.MAGENTA)
        val unrelated = try { runBlocking { store.save(bitmap) } } finally { bitmap.recycle() }
        try {
            runBlocking {
                db.projectDao().insert(ProjectEntity("p", "Synthetic", 1, 0, "LIVE_CAMERA", null, 1, 1))
                db.vehicleTrackDao().upsert(VehicleTrackEntity("t", "p", 0, 1, 1, 1, 1))
                db.vehicleResultDao().upsert(VehicleResultEntity("r", "t", null, null, null, "OPAQUE", 0.4,
                    "needs_review", null, null, frameImageId = java.util.UUID.randomUUID().toString(),
                    cropImageId = java.util.UUID.randomUUID().toString()))
                db.batchDao().upsert(BatchEntity("b", "batch", "p", 1, 0))
                db.plateEntryDao().upsert(PlateEntryEntity("e", "b", "t", "r"))
            }
            compose.setContent { MaterialTheme { RoomBatchScreen(db) } }
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("batch_b").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("batch_b").performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("record_e").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("record_e").performScrollTo().performClick()
            val warning = "فایل شواهد در دسترس یا معتبر نیست."
            compose.waitUntil(10_000) { compose.onAllNodesWithText(warning).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(warning).performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("فریم کامل").assertDoesNotExist()
            compose.onNodeWithContentDescription("برش پلاک").assertDoesNotExist()
            compose.onNodeWithText("نمایش بزرگ‌تر فریم کامل").assertDoesNotExist()
            compose.onNodeWithText("نمایش بزرگ‌تر برش پلاک").assertDoesNotExist()
            assertTrue(store.openImage(unrelated)?.inputStream?.use { true } == true)
        } finally { runBlocking { store.delete(unrelated) } }
    }

    @Test
    fun largerEvidenceViewOpensAndClosesWithoutChangingSyntheticFiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EvidenceStore(context)
        val ids = mutableListOf<EvidenceImageId>()
        try {
            runBlocking {
                suspend fun blank(width: Int, height: Int): EvidenceImageId {
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.GRAY)
                    return try { store.save(bitmap).also { ids += it } } finally { bitmap.recycle() }
                }
                val frame = blank(64, 48)
                val crop = blank(24, 12)
                db.projectDao().insert(ProjectEntity("p", "project", 1, 0, "LIVE_CAMERA", null, 1, 1))
                db.vehicleTrackDao().upsert(VehicleTrackEntity("t", "p", 0, 1, 1, 1, 1))
                db.vehicleResultDao().upsert(VehicleResultEntity("r", "t", null, null, null, "OPAQUE", 0.4,
                    "needs_review", null, null, frameImageId = frame.toString(), cropImageId = crop.toString(),
                    bboxX1 = .25, bboxY1 = .25, bboxX2 = .625, bboxY2 = .5))
                db.batchDao().upsert(BatchEntity("b", "batch", "p", 1, 0))
                db.violationTypeDao().upsert(ViolationTypeEntity("v", "synthetic", "synthetic violation"))
                db.plateEntryDao().upsert(PlateEntryEntity("e", "b", "t", "r",
                    manualPlateText = "OPAQUE", violationTypeId = "v", addressOverride = "synthetic address"))
                val repository = RoomBatchRepository(db, store)
                val legacy = repository.load("b").records.single()
                val status = repository.reviewEvidenceStatus(legacy)
                assertEquals(ReviewEvidenceStatus.DISPLAY_ONLY_LEGACY_UNBOUND, status)
                assertTrue(status.displayable)
                assertFalse(status.approvable)
                assertTrue(runCatching { repository.decideReviewed(legacy, true) }.exceptionOrNull() is IllegalArgumentException)
                assertEquals(legacy, repository.load("b").records.single())
                val forced = legacy.entry.copy(reviewStatus = "human_confirmed")
                db.plateEntryDao().upsert(forced)
                try {
                    assertFalse(repository.load("b").records.single().isEligibleForExport())
                    for (format in listOf("csv", "xlsx", "zip")) {
                        var opened = false
                        assertTrue(runCatching {
                            writeBatch(db, "b", format, store, setOf("e")) {
                                opened = true
                                java.io.ByteArrayOutputStream()
                            }
                        }.exceptionOrNull() is IllegalArgumentException)
                        assertFalse(opened)
                    }
                } finally { db.plateEntryDao().upsert(legacy.entry) }
                // A dangling non-null ID cannot enter the display-only legacy path, even
                // with exactly the same valid DB-referenced JPEGs and dimensions.
                val dangling = requireNotNull(legacy.result).copy(selectedObservationId = java.util.UUID.randomUUID().toString())
                val danglingStatus = verifyReviewEvidence(store, dangling, null)
                assertEquals(ReviewEvidenceStatus.INVALID, danglingStatus)
                assertFalse(danglingStatus.displayable)
                assertFalse(danglingStatus.approvable)
            }
            val originals = ids.map { requireNotNull(store.openImage(it)).inputStream.use { input -> input.readBytes() } }
            compose.setContent { MaterialTheme { RoomBatchScreen(db) } }
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("batch_b").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("batch_b").performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("record_e").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("record_e").performScrollTo().performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("نمایش بزرگ‌تر فریم کامل").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("نمایش بزرگ‌تر فریم کامل").performScrollTo().performClick()
            compose.onNodeWithText("فقط اندازهٔ نمایش تغییر می‌کند؛ فایل اصلی بدون تغییر است.").assertExists()
            compose.onNodeWithText("بستن نمای بزرگ‌تر").performScrollTo().performClick()
            compose.onNodeWithText("بستن نمای بزرگ‌تر").assertDoesNotExist()
            compose.onNodeWithText("این تصاویر قدیمی به مشاهده‌ای متصل نیستند؛ فقط برای نمایش هستند و تأیید یا خروجی آن‌ها مجاز نیست.")
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("تأیید دستی").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
            ids.forEachIndexed { index, id ->
                assertArrayEquals(originals[index], requireNotNull(store.openImage(id)).inputStream.use { it.readBytes() })
            }
        } finally {
            runBlocking { ids.forEach { store.delete(it) } }
        }
    }

    /** Narrow, 200%-text RTL Compose layout test, on opaque in-memory fixture only.
     *  Overrides local font density; it does not change device settings or measure TalkBack.
     */
    @Test
    fun largeTextRtlReviewControlsAreReachableAndStateIsAccessible() {
        runBlocking {
            db.projectDao().insert(ProjectEntity("p", "Synthetic", 1, 0, "VIDEO_FILE", null, 1, 1))
            db.vehicleTrackDao().upsert(VehicleTrackEntity("t", "p", 0, 1, 1, 1, 1))
            db.vehicleResultDao().upsert(VehicleResultEntity("r", "t", null, null, null, "OPAQUE", 0.4,
                "needs_review", null, null))
            db.batchDao().upsert(BatchEntity("b", "Synthetic group", "p", 1, 0))
            db.plateEntryDao().upsert(PlateEntryEntity("e", "b", "t", "r"))
        }
        compose.setContent {
            val current = LocalDensity.current
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(current.density, fontScale = 2f),
            ) {
                MaterialTheme {
                    Box(Modifier.widthIn(max = 300.dp).fillMaxHeight()) { RoomBatchScreen(db) }
                }
            }
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("batch_b").fetchSemanticsNodes().isNotEmpty() }
        val heading = compose.onNodeWithTag("page-title").fetchSemanticsNode()
        assertTrue(heading.config.contains(SemanticsProperties.Heading))
        compose.onNodeWithTag("batch_b").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("review_status_all").fetchSemanticsNodes().isNotEmpty()
        }
        val all = compose.onNodeWithTag("review_status_all")
        val pending = compose.onNodeWithTag("review_status_needs_review")
        all.performScrollTo().assertIsDisplayed().assertIsSelected()
        pending.performScrollTo().assertIsDisplayed().assertIsNotSelected()
        val pendingBounds = pending.getBoundsInRoot()
        assertTrue(pendingBounds.bottom - pendingBounds.top >= 48.dp)
        pending.performClick().assertIsSelected()
        all.assertIsNotSelected()
        val zip = compose.onNodeWithTag("export_zip")
        zip.performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        val zipBounds = zip.getBoundsInRoot()
        assertTrue(zipBounds.bottom - zipBounds.top >= 48.dp)
        compose.onNodeWithTag("record_e").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("review_manual_panel").fetchSemanticsNodes().isNotEmpty()
        }
        val approve = compose.onNodeWithText("تأیید دستی")
        approve.performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        val approveBounds = approve.getBoundsInRoot()
        assertTrue(approveBounds.bottom - approveBounds.top >= 48.dp)
        compose.onNodeWithText("رد").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun navigatesAndSavesManualPlate() {
        runBlocking {
            db.projectDao().insert(ProjectEntity("p", "project", 1, 0, "LIVE_CAMERA", null, 1, 1))
            db.vehicleTrackDao().upsert(VehicleTrackEntity("t", "p", 0, 1, 1, 1, 1))
            db.vehicleResultDao().upsert(VehicleResultEntity("r", "t", null, "01ب33405", "01ب33405", "01ب33405", 0.8, "needs_review", null, null))
            db.batchDao().upsert(BatchEntity("b", "batch", "p", 1, 0))
            db.plateEntryDao().upsert(PlateEntryEntity("e", "b", "t", "r"))
        }
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme { RoomBatchScreen(db) }
            }
        }
        fun assertSlotOrder() {
            val fields = listOf("prefix" to "01", "letter" to "ب", "serial" to "334", "region" to "05")
            val positions = fields.map { (slot, content) ->
                compose.onNodeWithTag("plate_$slot").assertTextEquals(content).fetchSemanticsNode().positionInRoot.x
            }
            assertTrue(positions.zipWithNext().all { (left, right) -> left < right })
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("batch_b").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("batch_b").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("record_e").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("review_summary_panel").assertExists()
        compose.onNodeWithTag("review_filters_panel").assertExists()
        compose.onNodeWithTag("review_selection_panel").assertExists()
        compose.onNodeWithTag("review_export_panel").assertExists()
        compose.onNodeWithTag("plate_prefix").performScrollTo()
        assertSlotOrder()
        compose.onNodeWithTag("record_e").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("review_manual_panel").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("review_detail_panel").assertExists()
        compose.onNodeWithTag("review_evidence_panel").assertExists()
        compose.onNodeWithTag("review_observations_panel").assertExists()
        compose.onNodeWithTag("plate_prefix").performScrollTo()
        assertSlotOrder()
        val editor = compose.onNodeWithTag("manual_plate").performScrollTo()
        assertEquals("01ب33405", editor.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        editor.performTextClearance()
        compose.onNodeWithTag("manual_plate").performTextInput("corrected")
        compose.onNodeWithText("ذخیره پلاک و نیازمند بازبینی").performScrollTo().performClick()
        compose.waitUntil(10_000) {
            runBlocking { db.plateEntryDao().findById("e")?.manualPlateText == "corrected" }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("ذخیره پلاک و نیازمند بازبینی").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("needs_review", runBlocking { db.vehicleResultDao().findById("r")?.status })
    }

    @Test
    fun rawOnlyAndMissingResultStayDistinctAndBulkConfirmationCannotFollowSelection() {
        runBlocking {
            db.projectDao().insert(ProjectEntity("p", "Synthetic", 1, 0, "VIDEO_FILE", null, 1, 1))
            db.vehicleTrackDao().upsert(VehicleTrackEntity("ta", "p", 0, 1, 1, 1, 2))
            db.vehicleTrackDao().upsert(VehicleTrackEntity("tb", "p", 0, 1, 1, 1, 0))
            db.plateObservationDao().upsert(PlateObservationEntity("oa", "ta", 0, 1, 1, "12[D]34567", null, .7, "needs_review"))
            db.plateObservationDao().upsert(PlateObservationEntity("ob", "ta", 1, 1, 1, "", null, .7, "needs_review"))
            db.vehicleResultDao().upsert(VehicleResultEntity("ra", "ta", "oa", "12[D]34567", null, null, .7,
                "needs_review", null, null))
            db.batchDao().upsert(BatchEntity("b", "batch", "p", 1, 0))
            db.plateEntryDao().upsert(PlateEntryEntity("ea", "b", "ta", "ra"))
            db.plateEntryDao().upsert(PlateEntryEntity("eb", "b", "tb", null))
        }
        val dark = mutableStateOf(false)
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = if (dark.value) UiSystemTokens.darkColorScheme() else UiSystemTokens.lightColorScheme()) {
                    RoomBatchScreen(db, initialBatchId = "b")
                }
            }
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("record_ea").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("بازبینی — فقط خوانش پیشنهادی ثبت شده").assertExists()
        compose.onNodeWithText("بازبینی — نتیجهٔ تشخیص متصل نیست").assertExists()
        compose.onNodeWithText("خوانش پیشنهادی تأییدنشده:", substring = true).assertExists()
        val first = compose.onNodeWithTag("record_select_ea")
        val second = compose.onNodeWithTag("record_select_eb")
        val confirm = compose.onNodeWithTag("confirm_changes")
        val bulkCommit = compose.onNodeWithText("ثبت تغییرات دستی")
        first.performScrollTo().assertIsOff().performClick().assertIsOn()
        compose.onNodeWithTag("change_address").performScrollTo().performClick().assertIsOn()
        // Select the row label, not a difficult-to-hit unlabeled checkbox.
        confirm.performScrollTo().assertIsEnabled().performClick().assertIsOn()
        bulkCommit.assertIsEnabled()
        compose.runOnIdle { dark.value = true }
        confirm.assertIsOn()
        second.performScrollTo().performClick().assertIsOn()
        confirm.performScrollTo().assertIsOff()
        bulkCommit.assertIsNotEnabled()
        second.performScrollTo().performClick().assertIsOff()
        confirm.performScrollTo().assertIsOff() // Returning to the earlier IDs does not restore authorization.
        confirm.performClick().assertIsOn()
        compose.onNodeWithTag("filter_plate").performScrollTo().performTextInput("not-matching")
        confirm.performScrollTo().assertIsOff().assertIsNotEnabled()
        compose.onNodeWithTag("clear_review_filters").performScrollTo().performClick()
        confirm.performScrollTo().assertIsOff()
        bulkCommit.assertIsNotEnabled()
        compose.onNodeWithTag("record_ea").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("review_ocr_agreement").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("page-title").assertIsDisplayed() // opening detail does not inherit the low list offset
        compose.onNodeWithText("بدون متن ثبت‌شده: 1", substring = true).assertExists()
        compose.onNodeWithText("متن قابل اتکا ثبت نشده؛ علت مشخص نیست.", substring = true).assertExists()
        compose.onNodeWithText("بازگشت به رکوردها").performScrollTo().performClick()
        compose.onNodeWithTag("record_eb").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("مشاهده‌ای ثبت نشده است؛ توافق خوانش‌ها قابل محاسبه نیست.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("review_ocr_agreement").assertDoesNotExist()
        assertEquals(listOf("needs_review", "needs_review"), runBlocking { db.plateEntryDao().getByBatch("b").map { it.reviewStatus } })
    }

}
