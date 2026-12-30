package com.example.iranplatereader.app.ui.batch

import android.app.Activity
import android.content.ActivityNotFoundException
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.app.ActivityOptionsCompat
import com.example.iranplatereader.app.ui.export.ExportScreen
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import com.example.iranplatereader.app.media.EvidenceStore
import com.example.iranplatereader.core.export.EvidenceImageId
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.core.database.BatchEntity
import com.example.iranplatereader.core.database.PlateEntryEntity
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.database.ProjectEntity
import com.example.iranplatereader.core.database.VehicleResultEntity
import com.example.iranplatereader.core.database.VehicleTrackEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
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
                db.plateEntryDao().upsert(PlateEntryEntity("e", "b", "t", "r"))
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
            ids.forEachIndexed { index, id ->
                assertArrayEquals(originals[index], requireNotNull(store.openImage(id)).inputStream.use { it.readBytes() })
            }
        } finally {
            runBlocking { ids.forEach { store.delete(it) } }
        }
    }

    @Test
    fun navigatesAndSavesManualPlate() {
        runBlocking {
            db.projectDao().insert(ProjectEntity("p", "project", 1, 0, "LIVE_CAMERA", null, 1, 1))
            db.vehicleTrackDao().upsert(VehicleTrackEntity("t", "p", 0, 1, 1, 1, 1))
            db.vehicleResultDao().upsert(VehicleResultEntity("r", "t", null, null, null, "original", 0.8, "needs_review", null, null))
            db.batchDao().upsert(BatchEntity("b", "batch", "p", 1, 0))
            db.plateEntryDao().upsert(PlateEntryEntity("e", "b", "t", "r"))
        }
        compose.setContent { MaterialTheme { RoomBatchScreen(db) } }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("batch_b").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("batch_b").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("record_e").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("review_summary_panel").assertExists()
        compose.onNodeWithTag("review_filters_panel").assertExists()
        compose.onNodeWithTag("review_selection_panel").assertExists()
        compose.onNodeWithTag("review_export_panel").assertExists()
        compose.onNodeWithTag("record_e").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("review_manual_panel").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("review_detail_panel").assertExists()
        compose.onNodeWithTag("review_evidence_panel").assertExists()
        compose.onNodeWithTag("review_observations_panel").assertExists()
        compose.onNodeWithTag("manual_plate").performScrollTo().performTextClearance()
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
}
