package com.example.iranplatereader.app.ui.batch

import android.content.Context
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
    fun emptyDatabaseDoesNotShowSampleData() {
        compose.setContent { MaterialTheme { RoomBatchScreen(db) } }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("هیچ گروه ذخیره‌شده‌ای وجود ندارد؛ ورودی فعلی هنوز گروه یا تشخیص ایجاد نمی‌کند.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("خودرو نمونه ۱").assertDoesNotExist()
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
        compose.onNodeWithTag("record_e").performScrollTo().performClick()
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
