package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.iranplatereader.app.ui.batch.RoomBatchRepository
import com.example.iranplatereader.app.ui.export.writeBatch
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.export.EvidenceImageSource
import com.example.iranplatereader.core.model.SourceKind
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlateSessionTest {
    @Test fun savesOnceAndExportsCorrectionsWithEvidence() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EvidenceStore(context)
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            withContext(Dispatchers.IO) {
                val bitmap = Bitmap.createBitmap(320,200,Bitmap.Config.ARGB_8888)
                val session = PlateSession(SourceKind.LIVE_CAMERA)
                val reading = Reading(Hit(0,.9f,160f,100f,160f,36f),"12ب34567",.83f)
                repeat(2) { session.record(db,store,bitmap,it.toLong(),reading) }
                assertEquals(1,session.count)
                val batch = db.batchDao().getAll().single()
                val track = db.vehicleTrackDao().getByProject(batch.projectId).single()
                assertEquals(2,track.observationCount)
                assertEquals(2,db.plateObservationDao().countByTrack(track.id))
                val entry = db.plateEntryDao().getByBatch(batch.id).single()
                assertEquals("needs_review",entry.reviewStatus)
                val repository = RoomBatchRepository(db)
                repository.savePlate(entry.id,"12ب34568")
                repository.decide(entry.id,true)
                for (format in listOf("csv","xlsx","zip")) {
                    val bytes = ByteArrayOutputStream()
                    assertEquals(1,writeBatch(db,batch.id,format,store) { bytes })
                    assertTrue(bytes.size() > 0)
                    if (format == "csv") {
                        assertTrue(bytes.toString("UTF-8").contains("12ب34568"))
                    } else {
                        ZipInputStream(bytes.toByteArray().inputStream()).use { input ->
                            val names = mutableListOf<String>()
                            while (true) {
                                val name = input.nextEntry?.name ?: break
                                names.add(name)
                                if (name == "PlateReport/report.xlsx") {
                                    ZipInputStream(input.readBytes().inputStream()).use { sheet ->
                                        val media = generateSequence { sheet.nextEntry?.name }
                                            .filter { it.startsWith("xl/media/") }.toList()
                                        assertEquals(2,media.size)
                                    }
                                }
                            }
                            if (format == "zip") assertTrue("PlateReport/report.xlsx" in names)
                            if (format == "zip") assertEquals(2,names.count { it.endsWith(".jpg") })
                            else assertTrue("xl/worksheets/sheet1.xml" in names)
                        }
                    }
                }
                val distant = Reading(reading.box.copy(y=25f),reading.text,.85f)
                session.record(db,store,bitmap,500_000L,distant)
                assertEquals(2,session.count)
                val selected = ByteArrayOutputStream()
                assertEquals(1,writeBatch(db,batch.id,"csv",store,setOf(entry.id)) { selected })
                assertTrue(selected.toString("UTF-8").contains("12ب34568"))
                var opened = false
                val failure = runCatching {
                    writeBatch(db,batch.id,"zip",EvidenceImageSource { null }) {
                        opened = true
                        ByteArrayOutputStream()
                    }
                }
                assertTrue(failure.isFailure)
                assertFalse(opened)
            }
        } finally { db.close() }
    }

    @Test fun splitsTrackAfterOnePointFiveSecondGap() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EvidenceStore(context)
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            withContext(Dispatchers.IO) {
                val bitmap = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
                val session = PlateSession(SourceKind.LIVE_CAMERA)
                val reading = Reading(Hit(0, .9f, 160f, 100f, 160f, 36f), "12ب34567", .83f)
                session.record(db, store, bitmap, 0, reading)
                assertEquals(1, session.count)
                session.record(db, store, bitmap, 1_500_001, reading)
                assertEquals(2, session.count)
                val projectId = db.batchDao().getAll().single().projectId
                val tracks = db.vehicleTrackDao().getByProject(projectId)
                assertEquals(2, tracks.size)
                assertEquals(2, tracks.sumOf { it.observationCount })
                assertEquals(2, tracks.sumOf { db.plateObservationDao().countByTrack(it.id) })
            }
        } finally { db.close() }
    }

    @Test fun matchesOnceAtExactlyOnePointFiveSeconds() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EvidenceStore(context)
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            withContext(Dispatchers.IO) {
                val bitmap = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
                val session = PlateSession(SourceKind.LIVE_CAMERA)
                val reading = Reading(Hit(0, .9f, 160f, 100f, 160f, 36f), "12ب34567", .83f)
                session.record(db, store, bitmap, 0, reading)
                assertEquals(1, session.count)
                session.record(db, store, bitmap, 1_500_000, reading)
                assertEquals(1, session.count)
                val projectId = db.batchDao().getAll().single().projectId
                val tracks = db.vehicleTrackDao().getByProject(projectId)
                assertEquals(1, tracks.size)
                assertEquals(2, tracks.single().observationCount)
                assertEquals(2, db.plateObservationDao().countByTrack(tracks.single().id))
            }
        } finally { db.close() }
    }

    private fun <T> withSession(block: suspend (PlateSession, PlateReaderDatabase, EvidenceStore, Bitmap) -> T): T =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val store = EvidenceStore(context)
            val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
            try {
                withContext(Dispatchers.IO) {
                    val bitmap = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
                    val session = PlateSession(SourceKind.LIVE_CAMERA)
                    block(session, db, store, bitmap)
                }
            } finally { db.close() }
        }

    @Test fun sameTextAtDistantBoxesCreatesSeparateTracks() = withSession { session, db, store, bitmap ->
        val close = Hit(0, .9f, 160f, 100f, 160f, 36f)   // y 82..118
        val far = close.copy(y = 170f)                   // y 152..188, no overlap
        session.record(db, store, bitmap, 0, Reading(close, "12ب34567", .83f))
        session.record(db, store, bitmap, 100_000L, Reading(far, "12ب34567", .83f))
        assertEquals(2, session.count)
        val projectId = db.batchDao().getAll().single().projectId
        assertEquals(2, db.vehicleTrackDao().getByProject(projectId).size)
        assertEquals(2, db.vehicleTrackDao().getByProject(projectId).sumOf { it.observationCount })
    }

    @Test fun twoCandidatesNearCrossingAreNotSilentlyMerged() = withSession { session, db, store, bitmap ->
        val left = Hit(0, .9f, 80f, 100f, 60f, 36f)     // x 50..110
        val right = Hit(0, .9f, 240f, 100f, 60f, 36f)    // x 210..270
        val middle = Hit(0, .9f, 160f, 100f, 120f, 36f)  // x 100..220, overlaps both
        session.record(db, store, bitmap, 0, Reading(left, "12ب34567", .83f))
        session.record(db, store, bitmap, 100_000L, Reading(right, "12ب34567", .83f))
        assertEquals(2, session.count)
        session.record(db, store, bitmap, 200_000L, Reading(middle, "12ب34567", .83f))
        assertEquals(3, session.count)
        val projectId = db.batchDao().getAll().single().projectId
        assertEquals(3, db.vehicleTrackDao().getByProject(projectId).size)
    }

    @Test fun equalTimestampsCreateSeparateTrack() = withSession { session, db, store, bitmap ->
        val box = Hit(0, .9f, 160f, 100f, 160f, 36f)
        session.record(db, store, bitmap, 100_000L, Reading(box, "12ب34567", .83f))
        session.record(db, store, bitmap, 100_000L, Reading(box, "12ب34567", .83f))
        assertEquals(2, session.count)
        val projectId = db.batchDao().getAll().single().projectId
        assertEquals(2, db.vehicleTrackDao().getByProject(projectId).size)
    }

    @Test fun backwardTimestampDoesNotMergeOldTrack() = withSession { session, db, store, bitmap ->
        val box = Hit(0, .9f, 160f, 100f, 160f, 36f)
        session.record(db, store, bitmap, 500_000L, Reading(box, "12ب34567", .83f))
        session.record(db, store, bitmap, 100_000L, Reading(box, "12ب34567", .83f))
        assertEquals(2, session.count)
        val projectId = db.batchDao().getAll().single().projectId
        assertEquals(2, db.vehicleTrackDao().getByProject(projectId).size)
    }

    @Test fun manualCorrectionSurvivesStrongerObservation() = withSession { session, db, store, bitmap ->
        val repo = RoomBatchRepository(db)
        repo.addViolation("تجاوز سرعت")
        repo.addAddress("تهران، آزادي")
        val violation = db.violationTypeDao().getAll().single()
        val address = db.addressPresetDao().getAll().single()

        val box = Hit(0, .9f, 160f, 100f, 160f, 36f)
        session.record(db, store, bitmap, 0, Reading(box, "12ب34567", .83f))
        val batch = db.batchDao().getAll().single()
        val entry = db.plateEntryDao().getByBatch(batch.id).single()
        val entryId = entry.id
        val batchId = batch.id

        repo.savePlate(entryId, "12ب34568")
        repo.decide(entryId, true)
        repo.setOverrides(batchId, setOf(entryId), violation.id, address.id, null)

        session.record(db, store, bitmap, 100_000L, Reading(box, "12ب34567", .95f))

        val snapshot = repo.load(batchId)
        val record = snapshot.records.single()
        assertEquals("12ب34568", record.plate)
        assertEquals("human_confirmed", record.entry.reviewStatus)
        assertEquals("تجاوز سرعت", record.violation)
        assertEquals("تهران، آزادي", record.address)
    }

    @Test fun textDifferenceMoreThanOneCharCreatesSeparateTrack() = withSession { session, db, store, bitmap ->
        val box = Hit(0, .9f, 160f, 100f, 160f, 36f)
        session.record(db, store, bitmap, 0, Reading(box, "12ب34567", .83f))
        val trackCountBefore = db.vehicleTrackDao().getByProject(db.batchDao().getAll().single().projectId).size
        // Text differs by more than 1 character → not a candidate match → new track.
        session.record(db, store, bitmap, 100_000L, Reading(box, "99ب99999", .83f))
        val trackCountAfter = db.vehicleTrackDao().getByProject(db.batchDao().getAll().single().projectId).size
        assertEquals(trackCountBefore + 1, trackCountAfter)
    }

    @Test fun textDifferenceWithinOneCharPreservesSameTrack() = withSession { session, db, store, bitmap ->
        val box = Hit(0, .9f, 160f, 100f, 160f, 36f)
        session.record(db, store, bitmap, 0, Reading(box, "12ب34567", .83f))
        val trackIdBefore = db.vehicleTrackDao().getByProject(db.batchDao().getAll().single().projectId).single().id
        // Text differs by exactly 1 character → candidate match → same track reused.
        session.record(db, store, bitmap, 100_000L, Reading(box, "12ب34568", .83f))
        val trackIdAfter = db.vehicleTrackDao().getByProject(db.batchDao().getAll().single().projectId).single().id
        assertEquals(trackIdBefore, trackIdAfter)
    }

    @Test fun invalidOcrCreatesTrackWithNullNormalizedAndPlateText() = withSession { session, db, store, bitmap ->
        val box = Hit(0, .9f, 160f, 100f, 160f, 36f)
        session.record(db, store, bitmap, 0, Reading(box, "raw-bad-text", .83f, valid = false))
        val projectId = db.batchDao().getAll().single().projectId
        val track = db.vehicleTrackDao().getByProject(projectId).single()
        val obs = db.plateObservationDao().countByTrack(track.id)
        assertEquals(1, obs)
        val result = db.vehicleResultDao().getByTrack(track.id).singleOrNull()
        assertEquals("raw-bad-text", result?.originalOcrText)
        assertNull(result?.normalizedOcrText)
        assertNull(result?.plateText)
    }

    @Test fun plateEntryGroupingByBatchPreservesTrackAndResultLinks() = withSession { session, db, store, bitmap ->
        val box = Hit(0, .9f, 160f, 100f, 160f, 36f)
        val farBox = box.copy(y = 170f)
        session.record(db, store, bitmap, 0, Reading(box, "12ب34567", .83f))
        session.record(db, store, bitmap, 100_000L, Reading(farBox, "99ب99999", .83f))

        val batch = db.batchDao().getAll().single()
        val entries = db.plateEntryDao().getByBatch(batch.id)
        assertEquals(2, entries.size)

        // Each entry preserves its own track and result link; none lost in grouping.
        entries.forEach { entry ->
            val track = db.vehicleTrackDao().findById(entry.trackId)
            assertNotNull(track)
            val result = entry.vehicleResultId?.let { db.vehicleResultDao().findById(it) }
            assertNotNull(result)
            assertEquals(entry.trackId, result?.trackId)
        }
    }

    @Test fun plateEntryWithNullVehicleResultIdRetainsTrackLink() = withSession { session, db, store, bitmap ->
        val box = Hit(0, .9f, 160f, 100f, 160f, 36f)
        session.record(db, store, bitmap, 0, Reading(box, "12ب34567", .83f))
        val batch = db.batchDao().getAll().single()
        val entry = db.plateEntryDao().getByBatch(batch.id).single()
        assertNotNull(entry.vehicleResultId)
        assertEquals(entry.trackId, db.vehicleTrackDao().findById(entry.trackId)!!.id)
    }
}
