package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.iranplatereader.app.ui.batch.RoomBatchRepository
import com.example.iranplatereader.app.ui.batch.ReviewPlateParts
import com.example.iranplatereader.app.ui.batch.reviewPlateParts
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
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlateSessionTest {
    @Test fun platrixLogitsFillOnlyTheMatchingCardWithoutConfirmation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EvidenceStore(context)
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        val bitmap = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
        // Synthetic logits. Class 11 is ب. Blank 32 separates repeated digits.
        fun logits(vararg ids: Int) = Array(31) { i ->
            FloatArray(33).apply { this[ids.getOrElse(i) { 32 }] = 20f }
        }
        try {
            withContext(Dispatchers.IO) {
                val session = PlateSession(SourceKind.VIDEO_FILE, "content://synthetic/cards")
                val box = Hit(0, .9f, 160f, 50f, 160f, 36f)
                val complete = logits(0, 1, 11, 3, 32, 3, 4, 0, 5)
                val partial = logits(1, 2, 11, 3, 4)
                val weak = logits(1, 2, 11, 3, 4, 5, 6, 7).apply { this[2][11] = .01f }
                assertNull(platrixReading(box, weak, false))
                session.recordFrame(db, store, bitmap, 0, listOf(
                    requireNotNull(platrixReading(box, complete, false)),
                    requireNotNull(platrixReading(box.copy(y = 100f), partial, true)),
                    requireNotNull(platrixReading(box.copy(y = 150f), weak, true)),
                ))
                val repository = RoomBatchRepository(db, store)
                val id = db.batchDao().getAll().single().id
                val cards = repository.load(id).records
                assertEquals(3, cards.size)
                assertTrue(cards.all { it.entry.reviewStatus == "needs_review" && it.entry.manualPlateText == null })
                val proposal = cards.single { it.plate != null }
                assertEquals("01ب33405", proposal.result?.originalOcrText)
                assertEquals(ReviewPlateParts("01", 'ب', "334", "05"), reviewPlateParts(proposal.plate))
                assertEquals(setOf("12ب34", "12ب34567"),
                    cards.filter { it.plate == null }.map { it.result?.originalOcrText }.toSet())
                repository.savePlate(proposal.entry.id, "01ب33406")
                val corrected = repository.load(id).records.single { it.plate != null }
                assertEquals("01ب33406", corrected.plate)
                assertEquals("01ب33405", corrected.result?.originalOcrText)
                assertEquals("needs_review", corrected.entry.reviewStatus)
            }
        } finally {
            bitmap.recycle()
            db.close()
        }
    }

    @Test fun savesOnceAndExportsCorrectionsWithEvidence() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = EvidenceStore(context)
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            withContext(Dispatchers.IO) {
                val bitmap = Bitmap.createBitmap(320,200,Bitmap.Config.ARGB_8888)
                val session = PlateSession(SourceKind.VIDEO_FILE, "content://synthetic/video")
                val reading = Reading(Hit(0,.9f,160f,100f,160f,36f),"12ب34567",.83f)
                repeat(2) { session.record(db,store,bitmap,it.toLong(),reading) }
                assertEquals(1,session.count)
                val batch = db.batchDao().getAll().single()
                val track = db.vehicleTrackDao().getByProject(batch.projectId).single()
                assertEquals(2,track.observationCount)
                assertEquals(2,db.plateObservationDao().countByTrack(track.id))
                val entry = db.plateEntryDao().getByBatch(batch.id).single()
                assertEquals("needs_review",entry.reviewStatus)
                val repository = RoomBatchRepository(db, store)
                repository.savePlate(entry.id,"12ب34568")
                repository.addViolation("synthetic violation")
                repository.addAddress("synthetic inherited address")
                val v = db.violationTypeDao().getAll().single().id
                val a = db.addressPresetDao().getAll().single().id
                repository.setDefaults(batch.id, v, a)
                assertTrue(runCatching { repository.decide(entry.id,true) }.isFailure)
                assertTrue(runCatching { repository.setOverrides(batch.id, setOf(entry.id), v, a, null) }.isFailure)
                repository.setOverrides(batch.id, setOf(entry.id), v, null, "synthetic manual address")
                repository.decide(entry.id,true)
                for (format in listOf("csv","xlsx","zip")) {
                    val bytes = ByteArrayOutputStream()
                    assertEquals(1,writeBatch(db,batch.id,format,store,setOf(entry.id)) { bytes })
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
                            else {
                                assertTrue("xl/worksheets/sheet1.xml" in names)
                                assertEquals(2, names.count { it.startsWith("xl/media/") })
                            }
                        }
                    }
                }
                val distant = Reading(reading.box.copy(y=25f),reading.text,.85f)
                session.record(db,store,bitmap,500_000L,distant)
                assertEquals(2,session.count)
                val selected = ByteArrayOutputStream()
                assertEquals(1,writeBatch(db,batch.id,"csv",store,setOf(entry.id)) { selected })
                assertTrue(selected.toString("UTF-8").contains("12ب34568"))
                val pending = db.plateEntryDao().getByBatch(batch.id).single { it.id != entry.id }
                for (format in listOf("csv", "xlsx", "zip")) {
                    for (ids in listOf(emptySet(), setOf(pending.id), setOf(entry.id, pending.id), setOf("stale"))) {
                        var opened = false
                        assertTrue(runCatching {
                            writeBatch(db, batch.id, format, store, ids) {
                                opened = true
                                ByteArrayOutputStream()
                            }
                        }.isFailure)
                        assertFalse(opened)
                    }
                    var opened = false
                    assertTrue(runCatching {
                        writeBatch(db, batch.id, format, EvidenceImageSource { null }, setOf(entry.id)) {
                            opened = true
                            ByteArrayOutputStream()
                        }
                    }.isFailure)
                    assertFalse(opened)
                }
                val approvedResult = requireNotNull(db.vehicleResultDao().findById(requireNotNull(entry.vehicleResultId)))
                val otherResult = requireNotNull(db.vehicleResultDao().findById(requireNotNull(pending.vehicleResultId)))
                assertTrue(runCatching {
                    db.vehicleResultDao().upsert(approvedResult.copy(selectedObservationId = otherResult.selectedObservationId))
                }.isFailure)
                assertEquals(approvedResult.selectedObservationId, db.vehicleResultDao().findById(approvedResult.id)?.selectedObservationId)
                repository.setOverrides(batch.id, setOf(entry.id), null, null, "synthetic replacement", changeViolation = false)
                val updated = repository.load(batch.id).records.single { it.entry.id == entry.id }
                assertEquals("needs_review",updated.entry.reviewStatus)
                assertEquals("synthetic violation",updated.violation)
                assertEquals("synthetic replacement",updated.address)
                assertTrue(runCatching { writeBatch(db,batch.id,"zip",store,setOf(entry.id)) { error("must not open") } }.isFailure)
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

    @Test fun sameFrameCompetitionNeverSelectsFirstDetectionByIterationOrder() = withSession { session, db, store, bitmap ->
        val box = Hit(0, .9f, 160f, 100f, 100f, 36f)
        session.record(db, store, bitmap, 0, Reading(box, "12ب34567", .83f))
        val concurrent = listOf(
            Reading(box.copy(x = 135f), "12ب34567", .95f),
            Reading(box.copy(x = 185f), "12ب34567", .9f),
        )
        // Both overlap the old group (IoU .6) but they are distinct detections.
        session.recordFrame(db, store, bitmap, 100_000L, concurrent)
        assertEquals(3, session.count)
        val tracks = db.vehicleTrackDao().getByProject(session.groupId)
        assertEquals(3, tracks.size)
        assertTrue(tracks.all { it.observationCount == 1 })
    }

    @Test fun conflictingCompleteReadAtSameRegionIsASeparateReviewRecord() =
        withSession { session, db, store, bitmap ->
            val box = Hit(0, .9f, 160f, 100f, 100f, 36f)
            session.record(db, store, bitmap, 0, Reading(box, "12ب34567", .83f))
            session.record(db, store, bitmap, 100_000L, Reading(box, "12ب34568", .95f))
            assertEquals(2, session.count)
            val tracks = db.vehicleTrackDao().getByProject(session.groupId)
            assertTrue(tracks.all { it.observationCount == 1 })
            assertEquals(2, db.plateEntryDao().getByBatch(session.groupId).size)
        }

    @Test fun conflictingReadingSplitsOnceAndThenStabilizes() = withSession { session, db, store, bitmap ->
        val box = Hit(0, .9f, 160f, 100f, 100f, 36f)
        session.record(db, store, bitmap, 0, Reading(box, "12ب34567", .83f))
        val second = Reading(box, "12ب34568", .95f)
        for (ticks in listOf(100_000L, 200_000L, 300_000L)) {
            session.record(db, store, bitmap, ticks, second)
        }
        // The disagreement must create a separate review record, but it must
        // not create a new record for every subsequently consistent frame.
        val tracks = db.vehicleTrackDao().getByProject(session.groupId)
        assertEquals(2, session.count)
        assertEquals(listOf(1, 3), tracks.map { it.observationCount }.sorted())
        assertEquals(4, tracks.sumOf { db.plateObservationDao().countByTrack(it.id) })
    }

    @Test fun sameFrameCompetitionRetiresOnlyStaleCompetingGroup() = withSession { session, db, store, bitmap ->
        val box = Hit(0, .9f, 160f, 100f, 100f, 36f)
        val original = Reading(box, "12ب34567", .83f)
        val unseen = Reading(box.copy(y = 160f), "89ی12345", .9f)
        session.recordFrame(db, store, bitmap, 0L, listOf(original, unseen))
        val split = listOf(
            Reading(box.copy(x = 135f), "12ب34567", .95f),
            Reading(box.copy(x = 185f), "12ب34567", .90f),
        )
        session.recordFrame(db, store, bitmap, 100_000L, split)
        session.recordFrame(db, store, bitmap, 200_000L, split + unseen)
        val tracks = db.vehicleTrackDao().getByProject(session.groupId)
        assertEquals(4, session.count)
        assertEquals(listOf(1, 2, 2, 2), tracks.map { it.observationCount }.sorted())
        assertEquals(7, tracks.sumOf { db.plateObservationDao().countByTrack(it.id) })
    }

    @Test fun geometricallyAmbiguousObservationCannotBeDisambiguatedByOcrAlone() =
        withSession { session, db, store, bitmap ->
            val box = Hit(0, .9f, 150f, 100f, 100f, 36f)
            session.recordFrame(db, store, bitmap, 0, listOf(
                Reading(box.copy(x = 120f), "12ب34567", .83f),
                Reading(box.copy(x = 180f), "89ی12345", .83f),
            ))
            // Both old groups overlap the new region (IoU 70/130 > .45).
            session.record(db, store, bitmap, 100_000L, Reading(box, "12ب34567", .95f))
            assertEquals(3, session.count)
            assertTrue(db.vehicleTrackDao().getByProject(session.groupId).all { it.observationCount == 1 })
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

    @Test fun retainedPairsRemainBoundToTheirOwnTrackAndTimeAfterManualEdit() =
        withSession { session, db, store, bitmap ->
            val box = Hit(0, .9f, 160f, 100f, 160f, 36f)
            val reading = Reading(box, "12ب34567", .65f)
            session.record(db, store, bitmap, 0, reading)
            val repo = RoomBatchRepository(db, store)
            val batch = db.batchDao().getAll().single()
            val original = repo.load(batch.id).records.single()
            repo.savePlate(original.entry.id, "12ب34568")
            session.record(db, store, bitmap, 100_000, Reading(box, reading.text, .99f))
            session.record(db, store, bitmap, 200_000, Reading(box, reading.text, .5f))
            val updated = repo.load(batch.id).records.single()
            assertEquals(original.result, updated.result)
            assertEquals("12ب34568", updated.plate)
            val track = requireNotNull(updated.result).trackId
            val observations = db.plateObservationDao().getByTrackInTimestampOrder(track)
            assertEquals(3, observations.size)
            val reopened = EvidenceStore(ApplicationProvider.getApplicationContext<Context>())
            val pairs = observations.map { obs ->
                assertNull(reopened.archivedPair(obs.id, track, obs.timestampTicks + 1))
                assertNull(reopened.archivedPair(obs.id, "wrong", obs.timestampTicks))
                val pair = requireNotNull(reopened.archivedPair(obs.id, track, obs.timestampTicks))
                requireNotNull(reopened.openImage(pair.first)).inputStream.use { assertTrue(it.read() >= 0) }
                requireNotNull(reopened.openImage(pair.second)).inputStream.use { assertTrue(it.read() >= 0) }
                pair
            }
            assertEquals(6, pairs.flatMap { listOf(it.first, it.second) }.distinct().size)
            assertEquals(original.result?.frameImageId, pairs.first().first.toString())
        }

    @Test fun manualCorrectionSurvivesStrongerObservation() = withSession { session, db, store, bitmap ->
        val repo = RoomBatchRepository(db, store)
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
        repo.setOverrides(batchId, setOf(entryId), violation.id, address.id, null)
        repo.decide(entryId, true)
        val before = requireNotNull(repo.load(batchId).records.single().result)

        session.record(db, store, bitmap, 100_000L, Reading(box, "12ب34567", .95f))

        val snapshot = repo.load(batchId)
        val record = snapshot.records.single()
        assertEquals("12ب34568", record.plate)
        assertEquals("human_confirmed", record.entry.reviewStatus)
        assertEquals(before.selectedObservationId, record.result?.selectedObservationId)
        assertEquals(before.frameImageId, record.result?.frameImageId)
        assertEquals(before.cropImageId, record.result?.cropImageId)
        assertEquals("تجاوز سرعت", record.violation)
        assertEquals("تهران، آزادي", record.address)
    }

    @Test fun staleReviewedPairCannotBeApprovedAndFreshPairCan() = withSession { session, db, store, bitmap ->
        val repo = RoomBatchRepository(db, store)
        val box = Hit(0, .9f, 160f, 100f, 160f, 36f)
        session.record(db, store, bitmap, 0, Reading(box, "TEST", .6f, valid = false))
        val batch = db.batchDao().getAll().single()
        val entry = db.plateEntryDao().getByBatch(batch.id).single()
        repo.addViolation("synthetic title")
        val v = db.violationTypeDao().getAll().single()
        repo.setOverrides(batch.id, setOf(entry.id), v.id, null, "synthetic address")
        val before = repo.load(batch.id).records.single()
        session.record(db, store, bitmap, 100_000L, Reading(box, "TEST", .9f, valid = false))
        val fresh = repo.load(batch.id).records.single()
        assertNotEquals(before.result?.selectedObservationId, fresh.result?.selectedObservationId)
        assertTrue(runCatching { repo.decideReviewed(before, true) }.isFailure)
        assertEquals("needs_review", db.plateEntryDao().findById(entry.id)?.reviewStatus)
        assertNull(db.plateEntryDao().findById(entry.id)?.reviewedAtSeconds)
        repo.savePlateReviewed(fresh, "TEST-CORRECTED")
        val corrected = repo.load(batch.id).records.single()
        repo.decideReviewed(corrected, true)
        assertEquals("human_confirmed", db.plateEntryDao().findById(entry.id)?.reviewStatus)
    }

    @Test fun staleBulkSelectionRollsBackAllRows() = withSession { session, db, store, bitmap ->
        val repo = RoomBatchRepository(db, store)
        val a = Hit(0, .9f, 80f, 100f, 60f, 36f)
        val b = a.copy(x = 240f)
        session.record(db, store, bitmap, 0, Reading(a, "TEST-A", .8f, valid = false))
        session.record(db, store, bitmap, 100_000L, Reading(b, "TEST-B", .8f, valid = false))
        val batch = db.batchDao().getAll().single()
        val expected = repo.load(batch.id).records
        assertEquals(2, expected.size)
        val changed = expected.first()
        repo.setOverrides(batch.id, setOf(changed.entry.id), null, null, "changed", changeViolation = false)
        val ids = expected.map { it.entry.id }.toSet()
        assertTrue(runCatching {
            repo.setReviewedOverrides(batch.id, ids, expected, null, null, "must not apply", changeViolation = false)
        }.isFailure)
        val records = repo.load(batch.id).records
        assertEquals("changed", records.single { it.entry.id == changed.entry.id }.address)
        assertNull(records.single { it.entry.id != changed.entry.id }.address)
    }

    // Reconciled from Kilo's C06/DATA regression idea; no model or real plate needed.
    @Test fun unreadableObservationRetainsRawTextWithoutInventedNormalizedText() = withSession { session, db, store, bitmap ->
        val box = Hit(0, .9f, 160f, 100f, 160f, 36f)
        session.record(db, store, bitmap, 0, Reading(box, "SYNTHETIC-UNKNOWN", .5f, valid = false))
        val batch = db.batchDao().getAll().single()
        val entry = db.plateEntryDao().getByBatch(batch.id).single()
        val result = requireNotNull(db.vehicleResultDao().findById(entry.vehicleResultId!!))
        assertEquals("SYNTHETIC-UNKNOWN", result.originalOcrText)
        assertNull(result.normalizedOcrText)
        assertNull(result.plateText)
        assertEquals("needs_review", entry.reviewStatus)
    }

    @Test fun boundedMotionRecoversOneMissWithoutInventingAnObservation() = withSession { session, db, store, bitmap ->
        val box = Hit(0, .9f, 90f, 100f, 80f, 36f)
        fun read(x: Float) = Reading(box.copy(x = x), "12ب34567", .9f)
        session.record(db, store, bitmap, 0L, read(90f))
        session.record(db, store, bitmap, 100_000L, read(110f))
        session.recordFrame(db, store, bitmap, 200_000L, emptyList())
        session.record(db, store, bitmap, 300_000L, read(150f))
        val track = db.vehicleTrackDao().getByProject(session.groupId).single()
        assertEquals(3, track.observationCount)
        assertEquals(0L, track.firstSeenTicks)
        assertEquals(300_000L, track.lastSeenTicks)
        session.record(db, store, bitmap, 700_001L, read(190f))
        assertEquals(2, session.count)
    }

    @Test fun restoredModelSessionReplaysCommittedFramesOnlyOnce() = withSession { _, db, store, bitmap ->
        val uri = "content://synthetic/checkpoint"
        val initial = PlateSession(SourceKind.VIDEO_FILE, uri)
        val options = VideoProcessingOptions(VideoSampling.DETAIL, EvidenceResolution.STANDARD)
        val empty = initial.snapshot(options)
        assertTrue(initial.detailRetryEnabled)
        val legacy = org.json.JSONObject(empty).apply { remove("detailRetry") }.toString()
        val legacySession = PlateSession.restoreVideo(db, uri, legacy).first
        assertFalse(legacySession.detailRetryEnabled)
        assertFalse(PlateSession.restoreVideo(db, uri, legacySession.snapshot(options)).first.detailRetryEnabled)
        val readings = listOf(Reading(Hit(0, .92f, 85f, 70f, 90f, 25f), "12ب34567", .8f),
            Reading(Hit(0, .89f, 220f, 110f, 90f, 25f), "12ب34568", .8f))
        initial.recordFrame(db, store, bitmap, 0L, readings, frameIndex = 0)
        val (replayed, restoredOptions) = PlateSession.restoreVideo(db, uri, empty)
        assertEquals(options, restoredOptions)
        assertTrue(replayed.detailRetryEnabled)
        replayed.recordFrame(db, store, bitmap, 0L, readings, frameIndex = 0)
        val saved = replayed.snapshot(options)
        assertFalse(saved.contains(readings.first().text))
        assertTrue(runCatching { PlateSession.restoreVideo(db, "content://other", saved) }.isFailure)
        assertTrue(runCatching { PlateSession.restoreVideo(db, uri,
            saved.replace(LocalModel.DIGEST, "wrong")) }.isFailure)
        val session = PlateSession.restoreVideo(db, uri, saved).first
        assertEquals(0L, requireNotNull(session.lastSampleUs))
        session.recordFrame(db, store, bitmap, 100000L, readings, frameIndex = 3)
        assertEquals(2, session.count)
        val tracks = db.vehicleTrackDao().getByProject(initial.groupId)
        assertEquals(2, tracks.size)
        tracks.forEach { track ->
            assertEquals(2, track.observationCount)
            assertEquals(2, db.plateObservationDao().countByTrack(track.id))
        }
    }
}
