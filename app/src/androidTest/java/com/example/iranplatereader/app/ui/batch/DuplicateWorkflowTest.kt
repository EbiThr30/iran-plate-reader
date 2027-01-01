package com.example.iranplatereader.app.ui.batch

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.app.media.EvidenceStore
import com.example.iranplatereader.core.database.BatchEntity
import com.example.iranplatereader.core.database.PlateEntryEntity
import com.example.iranplatereader.core.database.PlateObservationEntity
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.database.ProjectEntity
import com.example.iranplatereader.core.database.VehicleTrackEntity
import com.example.iranplatereader.core.database.VehicleResultEntity
import com.example.iranplatereader.core.export.EvidenceImageId
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DuplicateWorkflowTest {
    @Test fun explicitMergeKeepAndUndoPreserveOriginalRoomRows() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
        try {
            db.projectDao().insert(ProjectEntity("p", "synthetic", 1, 0, "LIVE_CAMERA", null, 1, 1))
            db.batchDao().upsert(BatchEntity("b", "synthetic", "p", 1, 0))
            listOf("a", "b", "c").forEach { id ->
                db.vehicleTrackDao().upsert(VehicleTrackEntity("t$id", "p", 0, 1, 1, 1, 1))
                db.plateEntryDao().upsert(PlateEntryEntity(id, "b", "t$id", null, manualPlateText = "12ب34567"))
            }
            val before = db.plateEntryDao().getByBatch("b").associateBy { it.id }
            val store = DuplicateAuditStore(context, true)
            DuplicateWorkflow(context, db, store).use { workflow ->
                var state = workflow.refresh()
                assertEquals(3L, state.pendingCount)
                assertEquals(3, state.logicalRecordCount)
                fun pair(a: String, b: String) = requireNotNull(state.pair(DuplicateKey.of(a,b)))
                val stale = pair("a","b")
                state = workflow.decide(stale, DuplicateDecision.MERGE)
                assertEquals(2, state.logicalRecordCount)
                assertEquals(2L, state.pendingCount)
                assertTrue(runCatching { workflow.decide(stale, DuplicateDecision.KEEP_SEPARATE) }.isFailure)
                state = workflow.decide(pair("a","c"), DuplicateDecision.KEEP_SEPARATE)
                assertTrue(runCatching { workflow.decide(pair("b","c"), DuplicateDecision.MERGE) }.isFailure)
                state = workflow.decide(pair("a","b"), DuplicateDecision.UNDO)
                assertEquals(3, state.logicalRecordCount)
                assertEquals(2L, state.pendingCount)
                assertEquals(listOf(DuplicateDecision.MERGE, DuplicateDecision.UNDO),
                    pair("a","b").audit.map { it.action })
                assertEquals(state.pendingCount, workflow.dashboard().pendingCount)
                assertEquals(state.logicalRecordCount, workflow.dashboard().logicalRecordCount)
                val exported = store.selectedHistory(setOf("b"))
                assertEquals(setOf("b"), exported.keys)
                val events = exported.getValue("b")
                assertTrue(events.startsWith("pair-1:MERGE@"))
                assertTrue(events.contains(" | pair-1:UNDO@"))
                assertFalse(events.contains("KEEP_SEPARATE"))
                assertEquals(before, db.plateEntryDao().getByBatch("b").associateBy { it.id })
            }
        } finally { db.close() }
    }

    /** Close/reopen both persistent databases and the file store as a restart boundary.
     * Actual app process-kill/power-loss testing is separate; all fixtures are synthetic. */
    @Test fun mergeAndUndoSurviveReopenWithoutChangingEvidenceOwnership() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "synthetic-duplicate-${UUID.randomUUID()}.db"
        val directory = File(context.cacheDir, "synthetic-duplicate-${UUID.randomUUID()}")
        assertTrue(directory.mkdirs())
        // Never open the real audit sidecar or write images into the app's normal evidence path.
        val isolated = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = directory
            override fun getFilesDir(): File = directory
        }
        val project = UUID.randomUUID().toString()
        val batch = UUID.randomUUID().toString()
        data class Fixture(
            val entry: PlateEntryEntity,
            val track: VehicleTrackEntity,
            val result: VehicleResultEntity,
            val observation: PlateObservationEntity,
            val frame: EvidenceImageId,
            val crop: EvidenceImageId,
            val frameBytes: ByteArray,
            val cropBytes: ByteArray,
        )
        val fixtures = mutableListOf<Fixture>()

        fun bytes(store: EvidenceStore, id: EvidenceImageId): ByteArray =
            requireNotNull(store.openImage(id)).inputStream.use { it.readBytes() }

        suspend fun assertOriginals(db: PlateReaderDatabase, store: EvidenceStore) {
            assertEquals(4, db.plateEntryDao().getByBatch(batch).size)
            assertEquals(4, db.vehicleTrackDao().getByProject(project).size)
            assertEquals(4, db.vehicleResultDao().listByProject(project).size)
            assertEquals(8, fixtures.flatMap { listOf(it.frame, it.crop) }.distinct().size)
            fixtures.forEach { fixture ->
                assertEquals(fixture.entry, db.plateEntryDao().findById(fixture.entry.id))
                assertEquals(fixture.track, db.vehicleTrackDao().findById(fixture.track.id))
                assertEquals(fixture.result, db.vehicleResultDao().findById(fixture.result.id))
                assertEquals(listOf(fixture.observation), db.plateObservationDao().getByTrack(fixture.track.id))
                assertEquals(fixture.frame to fixture.crop, store.archivedPair(fixture.observation.id,
                    fixture.track.id, fixture.observation.timestampTicks))
                assertNull(store.archivedPair(fixture.observation.id,
                    fixtures.first { it.track.id != fixture.track.id }.track.id, fixture.observation.timestampTicks))
                assertNull(store.archivedPair(fixture.observation.id,
                    fixture.track.id, fixture.observation.timestampTicks + 1))
                assertArrayEquals(fixture.frameBytes, bytes(store, fixture.frame))
                assertArrayEquals(fixture.cropBytes, bytes(store, fixture.crop))
            }
        }

        suspend fun <T> reopen(block: suspend (PlateReaderDatabase, DuplicateAuditStore, DuplicateWorkflow, EvidenceStore) -> T): T {
            val db = PlateReaderDatabase.create(context, name)
            try {
                val audit = DuplicateAuditStore(isolated)
                DuplicateWorkflow(isolated, db, audit).use { workflow ->
                    return block(db, audit, workflow, EvidenceStore(isolated))
                }
            } finally { db.close() }
        }

        try {
            val (key, stalePair) = reopen { db, audit, workflow, store ->
                db.projectDao().insert(ProjectEntity(project, "synthetic", 1, 0, "LIVE_CAMERA", null, 1, 1))
                db.batchDao().upsert(BatchEntity(batch, "synthetic", project, 1, 0))
                // All four raw OCR strings match. The last two are unvalidated raw
                // suggestions, so only the first two may appear as a candidate pair.
                val plate = "12ب34567"
                val colors = listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW)
                repeat(4) { i ->
                    val trackId = UUID.randomUUID().toString()
                    val observationId = UUID.randomUUID().toString()
                    val resultId = UUID.randomUUID().toString()
                    val ticks = i.toLong() + 1
                    val normalized = plate.takeIf { i < 2 }
                    val frameBitmap = Bitmap.createBitmap(32, 24, Bitmap.Config.ARGB_8888)
                    val cropBitmap = Bitmap.createBitmap(12, 8, Bitmap.Config.ARGB_8888)
                    try {
                        frameBitmap.eraseColor(colors[i]); cropBitmap.eraseColor(colors[(i + 1) % colors.size])
                        val frame = store.save(frameBitmap)
                        val crop = store.save(cropBitmap)
                        store.archivePair(observationId, trackId, ticks, frame, crop)
                        val track = VehicleTrackEntity(trackId, project, ticks, ticks, 1, 1, 1)
                        val observation = PlateObservationEntity(observationId, trackId, ticks, 1, 1,
                            plate, normalized, .8, "needs_review")
                        val result = VehicleResultEntity(resultId, trackId, observationId, plate, normalized,
                            normalized, .8, "needs_review", null, null,
                            frameImageId = frame.toString(), cropImageId = crop.toString())
                        val entry = PlateEntryEntity(UUID.randomUUID().toString(), batch, trackId, resultId,
                            addressOverride = "synthetic-address-$i")
                        db.vehicleTrackDao().upsert(track)
                        db.plateObservationDao().upsert(observation)
                        db.vehicleResultDao().upsert(result)
                        db.plateEntryDao().upsert(entry)
                        fixtures += Fixture(entry, track, result, observation, frame, crop,
                            bytes(store, frame), bytes(store, crop))
                    } finally { frameBitmap.recycle(); cropBitmap.recycle() }
                }
                val state = workflow.refresh()
                val candidate = state.page(0).records.single()
                val key = DuplicateKey.of(fixtures[0].entry.id, fixtures[1].entry.id)
                assertEquals(key, candidate.key)
                assertNull(state.pair(DuplicateKey.of(fixtures[2].entry.id, fixtures[3].entry.id)))
                assertEquals(1L, state.pendingCount)
                assertEquals(4, state.logicalRecordCount)
                assertTrue(audit.history().isEmpty()) // discovery cannot merge
                assertTrue(workflow.comparisonReady(candidate))
                // Substitute a different valid JPEG with identical dimensions.
                val original = fixtures[0].result
                db.vehicleResultDao().upsert(original.copy(cropImageId = fixtures[2].result.cropImageId))
                val wrong = requireNotNull(workflow.refresh().pair(key))
                assertFalse(workflow.comparisonReady(wrong))
                for (choice in listOf(DuplicateDecision.MERGE, DuplicateDecision.KEEP_SEPARATE)) {
                    val rejected = runCatching { workflow.decide(wrong, choice) }
                    assertEquals("Invalid comparison evidence", rejected.exceptionOrNull()?.message)
                }
                assertTrue(audit.history().isEmpty())
                db.vehicleResultDao().upsert(original)
                assertOriginals(db, store)
                val merged = workflow.decide(candidate, DuplicateDecision.MERGE)
                assertEquals(3, merged.logicalRecordCount)
                assertEquals(0L, merged.pendingCount)
                assertOriginals(db, store)
                key to candidate
            }
            val mergedSequence = reopen { db, audit, workflow, store ->
                val state = workflow.refresh()
                val pair = requireNotNull(state.pair(key))
                assertEquals(DuplicateDecision.MERGE, pair.decision)
                assertEquals(1, pair.audit.size)
                val sequence = requireNotNull(pair.latest).sequence
                assertEquals(3, workflow.dashboard().logicalRecordCount)
                assertEquals(0L, workflow.dashboard().pendingCount)
                // A comparison captured before the prior commit remains stale after reopening.
                val rejected = runCatching { workflow.decide(stalePair, DuplicateDecision.KEEP_SEPARATE) }
                assertEquals("Review data changed; reload comparison", rejected.exceptionOrNull()?.message)
                assertEquals(listOf(DuplicateDecision.MERGE), audit.history().getValue(key).map { it.action })
                assertOriginals(db, store)
                val undone = workflow.decide(pair, DuplicateDecision.UNDO)
                assertEquals(4, undone.logicalRecordCount)
                assertEquals(1L, undone.pendingCount)
                sequence
            }
            reopen { db, audit, workflow, store ->
                val state = workflow.refresh()
                val pair = requireNotNull(state.pair(key))
                assertNull(pair.decision)
                assertEquals(listOf(DuplicateDecision.MERGE, DuplicateDecision.UNDO), pair.audit.map { it.action })
                assertEquals(mergedSequence, pair.audit.first().sequence)
                assertTrue(requireNotNull(pair.latest).sequence > mergedSequence)
                assertEquals(4, workflow.dashboard().logicalRecordCount)
                assertEquals(1L, workflow.dashboard().pendingCount)
                assertEquals(setOf(key), audit.history().keys)
                assertOriginals(db, store)
            }
        } finally {
            context.deleteDatabase(name)
            directory.deleteRecursively()
        }
    }

    @Test fun damagedAuditIsNotDeletedAndRecreatedAsEmptyHistory() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directory = File(context.cacheDir, "synthetic-corrupt-audit-${UUID.randomUUID()}")
        assertTrue(directory.mkdirs())
        val isolated = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = directory
        }
        val key = DuplicateKey.of("synthetic-a", "synthetic-b")
        val ids = setOf(key.first, key.second)
        val file = File(directory, "duplicate-review-v1.db")
        try {
            DuplicateAuditStore(isolated).use { store ->
                store.decide(key, null, DuplicateDecision.MERGE, ids)
                assertEquals(DuplicateDecision.MERGE, store.latestDecisions().getValue(key))
            }
            // Damage a synthetic copy only, after SQLite closes. A NOTADB/
            // CORRUPT exception must not cause the default destructive recovery.
            assertTrue(file.length() > 16L)
            RandomAccessFile(file, "rw").use { corrupt ->
                corrupt.seek(0)
                corrupt.write(ByteArray(16) { 0x41 })
                corrupt.fd.sync()
            }
            val damaged = file.readBytes()
            repeat(2) {
                DuplicateAuditStore(isolated).use { store ->
                    assertTrue("Corrupted audit must not appear as an empty history", runCatching { store.history() }.isFailure)
                    assertTrue("Corrupted audit must not accept new decisions",
                        runCatching { store.decide(key, null, DuplicateDecision.KEEP_SEPARATE, ids) }.isFailure)
                }
                assertTrue("Damaged audit must remain available for recovery", file.isFile)
                assertArrayEquals(damaged, file.readBytes())
            }
        } finally { directory.deleteRecursively() }
    }
}
