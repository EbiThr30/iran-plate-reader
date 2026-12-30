package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.app.ui.batch.RoomBatchRepository
import com.example.iranplatereader.core.model.SourceKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Existing session behavior with only blank pixels, opaque test labels and explicit
 * timestamps. These are not measurements of real recognition, tracking or accuracy.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OpaquePassageRegressionTest {
    @Test fun overlappingSyntheticRegionRemainsOneReviewRecordAcrossTwoMissingSamples() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EvidenceStore(context)
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            withContext(Dispatchers.IO) {
                val bitmap = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
                try {
                    val session = PlateSession(SourceKind.VIDEO_FILE)
                    val region = Hit(0, .8f, 160f, 100f, 80f, 30f)
                    // At the nominal 200ms interval, 200ms and 400ms were absent.
                    for (ticks in listOf(0L, 600_000L, 800_000L)) {
                        session.record(db, store, bitmap, ticks, Reading(region, "OPAQUE-A", .8f, valid = false))
                    }
                    assertEquals(1, session.count)
                    val batch = db.batchDao().getAll().single()
                    val track = db.vehicleTrackDao().getByProject(batch.projectId).single()
                    val entry = db.plateEntryDao().getByBatch(batch.id).single()
                    assertEquals(3, track.observationCount)
                    assertEquals(3, db.plateObservationDao().countByTrack(track.id))
                    assertEquals("needs_review", entry.reviewStatus)
                    val result = requireNotNull(db.vehicleResultDao().findById(entry.vehicleResultId!!))
                    assertNull(result.plateText)
                } finally {
                    bitmap.recycle()
                }
            }
        } finally {
            db.close()
        }
    }

    @Test fun opaqueLabelAloneCannotMergeDistantOrLaterRegion() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EvidenceStore(context)
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            withContext(Dispatchers.IO) {
                val bitmap = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
                try {
                    val session = PlateSession(SourceKind.VIDEO_FILE)
                    val region = Hit(0, .8f, 80f, 100f, 60f, 30f)
                    session.record(db, store, bitmap, 0L, Reading(region, "OPAQUE-B", .8f, valid = false))
                    session.record(db, store, bitmap, 200_000L,
                        Reading(region.copy(x = 240f), "OPAQUE-B", .8f, valid = false))
                    // A region in the same position after the time limit is also independent.
                    session.record(db, store, bitmap, 2_000_000L,
                        Reading(region, "OPAQUE-B", .8f, valid = false))
                    val batch = db.batchDao().getAll().single()
                    assertEquals(3, session.count)
                    assertEquals(3, db.vehicleTrackDao().getByProject(batch.projectId).size)
                    val entries = db.plateEntryDao().getByBatch(batch.id)
                    assertEquals(3, entries.size)
                    assertTrue(entries.all { it.reviewStatus == "needs_review" })
                } finally {
                    bitmap.recycle()
                }
            }
        } finally {
            db.close()
        }
    }
    @Test fun sharperAlreadyAssociatedEvidenceReplacesWholePairOnlyBeforeManualDecision() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EvidenceStore(context)
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            withContext(Dispatchers.IO) {
                val width = 64
                val height = 32
                val flat = Bitmap.createBitmap(IntArray(width * height) { Color.GRAY },
                    width, height, Bitmap.Config.ARGB_8888)
                val crisp = Bitmap.createBitmap(
                    IntArray(width * height) { i -> if (((i % width) + (i / width)) % 2 == 0) Color.BLACK else Color.WHITE },
                    width, height, Bitmap.Config.ARGB_8888,
                )
                try {
                    val session = PlateSession(SourceKind.VIDEO_FILE)
                    val region = Hit(0, .8f, 32f, 16f, 32f, 16f)
                    session.record(db, store, flat, 0L, Reading(region, "OPAQUE-Q", .99f, valid = false))
                    val batch = db.batchDao().getAll().single()
                    val entry = db.plateEntryDao().getByBatch(batch.id).single()
                    val resultId = requireNotNull(entry.vehicleResultId)
                    val old = requireNotNull(db.vehicleResultDao().findById(resultId))
                    session.record(db, store, crisp, 200_000L, Reading(region, "OPAQUE-Q", .55f, valid = false))
                    val selected = requireNotNull(db.vehicleResultDao().findById(resultId))
                    assertEquals(1, session.count)
                    assertNotEquals(old.selectedObservationId, selected.selectedObservationId)
                    assertNotEquals(old.frameImageId, selected.frameImageId)
                    assertNotEquals(old.cropImageId, selected.cropImageId)
                    assertNull(selected.plateText)
                    assertEquals("needs_review", db.plateEntryDao().findById(entry.id)?.reviewStatus)
                    val repo = RoomBatchRepository(db, store)
                    repo.savePlate(entry.id, "OPAQUE-MANUAL")
                    repo.addViolation("synthetic quality test")
                    repo.setOverrides(batch.id, setOf(entry.id), db.violationTypeDao().getAll().single().id,
                        null, "synthetic field")
                    repo.decide(entry.id, true)
                    // Exact input quality tie with higher OCR confidence would otherwise replace evidence.
                    session.record(db, store, crisp, 400_000L, Reading(region, "OPAQUE-Q", .99f, valid = false))
                    val frozen = requireNotNull(db.vehicleResultDao().findById(resultId))
                    assertEquals(selected.selectedObservationId, frozen.selectedObservationId)
                    assertEquals(selected.frameImageId, frozen.frameImageId)
                    assertEquals(selected.cropImageId, frozen.cropImageId)
                    assertEquals("human_confirmed", db.plateEntryDao().findById(entry.id)?.reviewStatus)
                    assertEquals("OPAQUE-MANUAL", repo.load(batch.id).records.single().plate)
                } finally {
                    flat.recycle()
                    crisp.recycle()
                }
            }
        } finally {
            db.close()
        }
    }

}
