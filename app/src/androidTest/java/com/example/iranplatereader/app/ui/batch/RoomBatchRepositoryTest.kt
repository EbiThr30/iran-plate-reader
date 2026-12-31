package com.example.iranplatereader.app.ui.batch

import androidx.test.core.app.ApplicationProvider
import android.graphics.Bitmap
import android.graphics.Color
import com.example.iranplatereader.app.media.EvidenceStore
import com.example.iranplatereader.core.export.EvidenceImageId
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.core.database.AddressPresetEntity
import com.example.iranplatereader.core.database.BatchEntity
import com.example.iranplatereader.core.database.PlateEntryEntity
import com.example.iranplatereader.core.database.LocalReviewCounts
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.database.ProjectEntity
import com.example.iranplatereader.core.database.VehicleResultEntity
import com.example.iranplatereader.core.database.VehicleTrackEntity
import com.example.iranplatereader.core.database.ViolationTypeEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomBatchRepositoryTest {
    @Test
    fun editsDecisionsDefaultsAndOverridesSurviveReopen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "review-test-${java.util.UUID.randomUUID()}.db"
        var db = PlateReaderDatabase.create(context, name)
        val store = EvidenceStore(context)
        val cleanup = mutableListOf<EvidenceImageId>()
        suspend fun syntheticImage(width: Int, height: Int): EvidenceImageId {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.GRAY)
            try { return store.save(bitmap).also { cleanup += it } } finally { bitmap.recycle() }
        }
        try {
            assertEquals(LocalReviewCounts(0, 0, 0, 0), db.plateEntryDao().localReviewCounts())
            val frame = syntheticImage(32, 24)
            val crop = syntheticImage(16, 8)
            db.projectDao().insert(ProjectEntity("p", "project", 1, 0, "LIVE_CAMERA", null, 1, 1000))
            db.vehicleTrackDao().upsert(VehicleTrackEntity("t", "p", 0, 1, 1, 1000, 1))
            db.vehicleTrackDao().upsert(VehicleTrackEntity("t2", "p", 0, 1, 1, 1000, 0))
            db.plateObservationDao().upsert(com.example.iranplatereader.core.database.PlateObservationEntity(
                "o", "t", 0, 1, 1, "synthetic", null, 0.8, "needs_review"))
            db.vehicleResultDao().upsert(VehicleResultEntity("r", "t", "o", null, null, "12ي345", 0.8, "needs_review", null, null,
                frameImageId = frame.toString(), cropImageId = crop.toString()))
            db.batchDao().upsert(BatchEntity("b", "batch", "p", 1, 0))
            db.plateEntryDao().upsert(PlateEntryEntity("e", "b", "t", "r"))
            db.plateEntryDao().upsert(PlateEntryEntity("e2", "b", "t2", null, gpsLat = 35.0, gpsLon = 51.0))
            assertEquals(LocalReviewCounts(2, 2, 0, 0), db.plateEntryDao().localReviewCounts())
            db.violationTypeDao().upsert(ViolationTypeEntity("v", "v", "manual violation"))
            db.addressPresetDao().upsert(AddressPresetEntity("a", "address", "manual address"))
            var repository = RoomBatchRepository(db, store)
            repository.setDefaults("b", "v", "a")
            repository.setOverrides("b", setOf("e"), "v", null, "custom")
            repository.savePlate("e", "99ی123")
            repository.decide("e", true)
            db.close()
            db = PlateReaderDatabase.create(context, name)
            repository = RoomBatchRepository(db, store)
            val snapshot = repository.load("b")
            val record = snapshot.records.first { it.entry.id == "e" }
            assertEquals("99ی123", record.plate)
            assertEquals("human_confirmed", record.entry.reviewStatus)
            assertEquals(LocalReviewCounts(2, 1, 1, 0), db.plateEntryDao().localReviewCounts())
            assertEquals(com.example.iranplatereader.core.database.DashboardCounts(2, 1, 1, 0, 1, 1, 1, 2), db.plateEntryDao().dashboardCounts())
            assertNotNull(record.entry.reviewedAtSeconds)
            assertEquals("manual violation", record.violation)
            assertEquals("custom", record.address)
            val other = snapshot.records.first { it.entry.id == "e2" }
            assertNull(other.address)
            assertEquals(1, filterRecords(snapshot.records, "99ي", "human_confirmed").size)
            assertEquals(1, filterRecords(snapshot.records, "", null, address = "custom").size)
            repository.savePlate("e", "changed")
            val changed = repository.load("b").records.first { it.entry.id == "e" }
            assertEquals("needs_review", changed.entry.reviewStatus)
            assertEquals(LocalReviewCounts(2, 2, 0, 0), db.plateEntryDao().localReviewCounts())
            assertNull(changed.entry.reviewedAtSeconds)
            repository.decide("e", false)
            assertEquals("rejected", repository.load("b").records.first { it.entry.id == "e" }.entry.reviewStatus)
            assertEquals(LocalReviewCounts(2, 1, 0, 1), db.plateEntryDao().localReviewCounts())
            repository.setOverrides("b", setOf("e2"), "v", null, null)
            assertEquals(35.0, db.plateEntryDao().findById("e2")?.gpsLat!!, 0.0)
            repository.setOverrides("b", setOf("e2"), "v", null, "new address")
            assertNull(db.plateEntryDao().findById("e2")?.gpsLat)
        } finally {
            db.close()
            cleanup.forEach { store.delete(it) }
            context.deleteDatabase(name)
        }
    }

    @Test
    fun invalidBulkSelectionRollsBackAndMissingResultCannotBeReviewed() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "review-test-${java.util.UUID.randomUUID()}.db"
        val db = PlateReaderDatabase.create(context, name)
        try {
            db.projectDao().insert(ProjectEntity("p", "project", 1, 0, "LIVE_CAMERA", null, 1, 1))
            db.vehicleTrackDao().upsert(VehicleTrackEntity("t", "p", 0, 1, 1, 1, 0))
            db.batchDao().upsert(BatchEntity("b", "batch", "p", 1, 0))
            db.plateEntryDao().upsert(PlateEntryEntity("e", "b", "t", null))
            val repository = RoomBatchRepository(db, EvidenceStore(context))
            try {
                repository.setOverrides("b", linkedSetOf("e", "missing"), null, null, "address")
                throw AssertionError("Expected failure")
            } catch (_: IllegalArgumentException) {
                assertNull(db.plateEntryDao().findById("e")?.addressOverride)
            }
            try {
                repository.decide("e", true)
                throw AssertionError("Expected failure")
            } catch (_: IllegalArgumentException) {
                assertTrue(repository.load("b").records.single().result == null)
            }
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
