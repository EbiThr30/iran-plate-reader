package com.example.iranplatereader.app.ui.batch

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import android.graphics.Bitmap
import android.graphics.Color
import com.example.iranplatereader.app.media.EvidenceStore
import com.example.iranplatereader.app.ui.export.isEligibleForExport
import com.example.iranplatereader.core.export.EvidenceImageId
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.core.database.AddressPresetEntity
import com.example.iranplatereader.core.database.BatchEntity
import com.example.iranplatereader.core.database.PlateEntryEntity
import com.example.iranplatereader.core.database.PlateObservationEntity
import com.example.iranplatereader.core.database.LocalReviewCounts
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.database.ProjectEntity
import com.example.iranplatereader.core.database.VehicleResultEntity
import com.example.iranplatereader.core.database.VehicleTrackEntity
import com.example.iranplatereader.core.database.ViolationTypeEntity
import java.util.Collections
import java.util.UUID
import java.util.concurrent.Executor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun thousandRecordReviewUsesOneResultQueryAndPreservesOwnershipAndSelection() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val queries = Collections.synchronizedList(mutableListOf<String>())
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java)
            .setQueryCallback(RoomDatabase.QueryCallback { sql, _ -> queries.add(sql) }, Executor { it.run() })
            // Deliberately omit the production repair callback: defend the read path even
            // against older rows whose individually valid foreign keys do not agree.
            .build()
        try {
            val count = 1_000 // Exceeds the legacy SQLite 999 bind parameter limit.
            val ids = (0 until count).map { "${it.toString().padStart(4, '0')}" }
            suspend fun track(id: String, project: String = "p") =
                db.vehicleTrackDao().upsert(VehicleTrackEntity(id, project, 0, 1, 1, 1, 0))
            suspend fun result(id: String, trackId: String, observation: String? = null) = db.vehicleResultDao().upsert(
                VehicleResultEntity(id, trackId, observation, "raw-$id", null, "plate-$id", 0.8,
                    "needs_review", null, null, frameImageId = UUID.randomUUID().toString(), cropImageId = UUID.randomUUID().toString()),
            )
            db.withTransaction {
                db.projectDao().insert(ProjectEntity("p", "synthetic", 1, 0, "LIVE_CAMERA", null, 1, 1))
                db.projectDao().insert(ProjectEntity("q", "other project", 1, 0, "VIDEO_FILE", null, 1, 1))
                db.batchDao().upsert(BatchEntity("b", "selected batch", "p", 1, 0))
                db.batchDao().upsert(BatchEntity("other", "other batch", "p", 1, 0))
                db.batchDao().upsert(BatchEntity("video", "video batch", "q", 1, 0))
                db.violationTypeDao().upsert(ViolationTypeEntity("v", "v", "existing violation", isActive = false))
                db.addressPresetDao().upsert(AddressPresetEntity("a", "existing address", "existing preset", isActive = false))
                // Reverse insertion order; the load must continue to sort by entry ID.
                for (id in ids.asReversed()) {
                    track("t-$id")
                    val observation = if (id == ids.first()) "o-$id" else null
                    if (observation != null) db.plateObservationDao().upsert(PlateObservationEntity(
                        observation, "t-$id", 0, 1, 1, "synthetic", null, 0.8, "needs_review"))
                    result("r-$id", "t-$id", observation)
                    db.plateEntryDao().upsert(PlateEntryEntity("e-$id", "b", "t-$id", "r-$id",
                        manualPlateText = if (observation != null) "MANUAL" else null,
                        violationTypeId = "v", addressPresetId = "a", addressOverride = if (observation != null) "override" else null,
                        reviewStatus = if (observation != null) "human_confirmed" else "needs_review"))
                }
                track("unrelated")
                result("unrelated-result", "unrelated")
                db.plateEntryDao().upsert(PlateEntryEntity("unrelated-entry", "other", "unrelated", "unrelated-result"))
                track("missing")
                db.plateEntryDao().upsert(PlateEntryEntity("z-missing", "b", "missing", null))
                track("mismatch")
                db.plateEntryDao().upsert(PlateEntryEntity("z-mismatch", "b", "mismatch", "r-0000", reviewStatus = "human_confirmed"))
                track("foreign", "q")
                result("foreign-result", "foreign")
                db.plateEntryDao().upsert(PlateEntryEntity("z-foreign", "b", "foreign", "foreign-result", reviewStatus = "human_confirmed"))
                db.plateEntryDao().upsert(PlateEntryEntity("video-entry", "video", "foreign", "foreign-result", addressPresetId = "a"))
            }
            // Ignore fixture writes and Room initialization; capture only one real repository load.
            queries.clear()
            val repository = RoomBatchRepository(db)
            val snapshot = repository.load("b")
            val selects = synchronized(queries) { queries.toList() }.filter { it.trimStart().startsWith("SELECT", ignoreCase = true) }
            val resultSelects = selects.filter { it.contains("vehicle_results", ignoreCase = true) }
            assertEquals("One result SELECT, regardless of record count", 1, resultSelects.size)
            assertTrue(resultSelects.single().contains("JOIN vehicle_results", ignoreCase = true))
            assertEquals(count + 3, snapshot.records.size)
            assertEquals(snapshot.records.map { it.entry.id }.sorted(), snapshot.records.map { it.entry.id })
            assertEquals(ids.map { "r-$it" }, snapshot.records.take(count).map { it.result?.id })
            assertEquals(ids.map { "t-$it" }, snapshot.records.take(count).map { it.track?.id })
            assertEquals("MANUAL", snapshot.records.first().plate)
            assertEquals("override", snapshot.records.first().address)
            assertEquals("existing preset", snapshot.records[1].address)
            assertEquals("existing violation", snapshot.records[1].violation)
            val invalid = snapshot.records.takeLast(3).associateBy { it.entry.id }
            assertNull(invalid.getValue("z-missing").result)
            assertNull(invalid.getValue("z-mismatch").result)
            assertNull(invalid.getValue("z-foreign").result)
            assertNotNull(invalid.getValue("z-missing").track)
            assertNotNull(invalid.getValue("z-mismatch").track)
            assertNull(invalid.getValue("z-foreign").track)
            assertTrue(invalid.values.none { it.isEligibleForExport() })
            assertEquals(listOf("e-0000"), snapshot.records.filter { it.isEligibleForExport() }.map { it.entry.id })
            assertEquals(listOf("e-0000"), filterRecords(snapshot.records, "MANUAL", "human_confirmed").map { it.entry.id })
            // Filtering the displayed snapshot must not load other batches' results.
            assertFalse(snapshot.records.any { it.result?.id == "unrelated-result" })
            assertEquals("unrelated-result", repository.load("other").records.single().result?.id)
            assertNull(repository.load("video").records.single().address) // Video never falls back to a preset.
            assertEquals(count + 3, db.plateEntryDao().getByBatch("b").size) // No read-time data changes.
        } finally {
            db.close()
        }
    }
}
