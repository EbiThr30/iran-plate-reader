package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.iranplatereader.app.ui.batch.RoomBatchRepository
import com.example.iranplatereader.app.ui.batch.ReviewEvidenceException
import com.example.iranplatereader.app.ui.batch.ReviewEvidenceStatus
import com.example.iranplatereader.app.ui.batch.loadReviewPreview
import com.example.iranplatereader.app.ui.export.writeBatch
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.export.EvidenceImageId
import com.example.iranplatereader.core.model.NormalizedEvidenceBox
import com.example.iranplatereader.core.model.SourceKind
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.zip.ZipInputStream
import androidx.room.withTransaction
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Persistent local DB and private files, synthetic geometry only, no model or identifiers. */
@RunWith(AndroidJUnit4::class)
class EvidenceBoundsPersistenceTest {
    @Test
    fun interruptedReservationsAreRecoveredWithoutDeletingCommittedOrUnjournaledImages() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "synthetic-journal-${UUID.randomUUID()}.db"
        val store = EvidenceStore(context)
        val bitmap = Bitmap.createBitmap(32, 24, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLUE)
        val ids = mutableListOf<EvidenceImageId>()
        val observations = mutableListOf<String>()
        class InterruptedPublication : Error()
        suspend fun interrupt(stage: Int): EvidenceStore.PendingPair {
            lateinit var pair: EvidenceStore.PendingPair
            val observation = UUID.randomUUID().toString().also { observations += it }
            val track = UUID.randomUUID().toString()
            try {
                withDb(context, name) { db ->
                    store.withPendingPair(db, observation, track, 123L) { reservation ->
                        pair = reservation
                        ids += listOf(pair.frame, pair.crop)
                        store.save(bitmap, pair.frame)
                        if (stage >= 2) {
                            store.save(bitmap, pair.crop)
                            store.archivePair(observation, track, 123L, pair.frame, pair.crop)
                        }
                        if (stage >= 3) {
                            // Same production Room rows as a selected observation, just before
                            // the journal would normally be cleared after commit.
                            db.withTransaction {
                                db.projectDao().insert(com.example.iranplatereader.core.database.ProjectEntity(track, "Test", 1, 0, "LIVE_CAMERA", null, 1, 1))
                                db.vehicleTrackDao().upsert(com.example.iranplatereader.core.database.VehicleTrackEntity(track, track, 123, 123, 1, 1, 1))
                                if (stage == 3) db.plateObservationDao().upsert(com.example.iranplatereader.core.database.PlateObservationEntity(observation, track, 123, 1, 1, "OPAQUE", null, .4, "needs_review"))
                                db.vehicleResultDao().upsert(com.example.iranplatereader.core.database.VehicleResultEntity(observation, track, observation.takeIf { stage == 3 }, "OPAQUE", null, null, .4, "needs_review", null, null,
                                    frameImageId = pair.frame.toString(), cropImageId = pair.crop.toString()))
                            }
                        }
                        // Deliberately skip normal journal clearing, simulating abrupt termination
                        // at this boundary. This is not a real process-kill/power-loss test.
                        throw InterruptedPublication()
                    }
                }
                fail("Expected interruption")
            } catch (_: InterruptedPublication) { }
            return pair
        }
        fun exists(id: EvidenceImageId) = store.openImage(id)?.inputStream?.use { true } ?: false
        suspend fun recover(): Int = withDb(context, name) { db -> EvidenceStore(context).recoverPendingObservations(db) }
        try {
            val unjournaled = store.save(bitmap).also { ids += it }
            val first = interrupt(1)
            assertTrue(exists(first.frame))
            assertEquals(1, recover())
            assertFalse(exists(first.frame))
            assertTrue(exists(unjournaled))
            val second = interrupt(2)
            assertNotNull(store.archivedPair(second.observation.toString(), second.track.toString(), 123L))
            assertEquals(2, recover())
            assertFalse(exists(second.frame))
            assertFalse(exists(second.crop))
            assertNull(store.archivedPair(second.observation.toString(), second.track.toString(), 123L))
            // A second store cannot sweep evidence while the first is between JPEG and Room.
            val written = CompletableDeferred<EvidenceStore.PendingPair>()
            val release = CompletableDeferred<Unit>()
            val publication = async(Dispatchers.IO) {
                try {
                    withDb(context, name) { db ->
                        val observation = UUID.randomUUID().toString().also { observations += it }
                        store.withPendingPair(db, observation, UUID.randomUUID().toString(), 123L) { pair ->
                            ids += listOf(pair.frame, pair.crop)
                            store.save(bitmap, pair.frame)
                            written.complete(pair)
                            release.await()
                            throw InterruptedPublication()
                        }
                    }
                } catch (_: InterruptedPublication) { }
            }
            val active = withTimeout(5_000) { written.await() }
            val sweeping = async(Dispatchers.IO) { recover() }
            try {
                assertNull(withTimeoutOrNull(250) { sweeping.await() })
                assertTrue(exists(active.frame))
            } finally { release.complete(Unit) }
            publication.await()
            assertEquals(1, sweeping.await())
            assertFalse(exists(active.frame))
            val committed = interrupt(3)
            assertEquals(0, recover())
            assertTrue(exists(committed.frame))
            assertTrue(exists(committed.crop))
            assertNotNull(store.archivedPair(committed.observation.toString(), committed.track.toString(), 123L))
            val referenced = interrupt(4)
            assertEquals(0, recover())
            assertTrue(exists(referenced.frame))
            assertTrue(exists(referenced.crop))
            assertTrue(exists(unjournaled))
            assertEquals(0, recover())
        } finally {
            ids.forEach { store.delete(it) }
            observations.forEach { store.forgetPair(it) }
            context.deleteDatabase(name)
            bitmap.recycle()
        }
    }

    @Test
    fun supersededSelectedPairRemainsByteIdenticalAcrossDiskReopenAndConcurrentRead() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "synthetic-superseded-pair-${UUID.randomUUID()}.db"
        val store = EvidenceStore(context)
        val weak = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val strong = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }
        val ids = mutableListOf<EvidenceImageId>()
        val observationIds = mutableListOf<String>()
        var trackId = ""
        var selectedResultId = ""
        var initialPair: Pair<EvidenceImageId, EvidenceImageId>? = null
        var replacementPair: Pair<EvidenceImageId, EvidenceImageId>? = null
        lateinit var oldBytes: List<ByteArray>
        lateinit var newBytes: List<ByteArray>
        fun readPair(reader: EvidenceStore, pair: Pair<EvidenceImageId, EvidenceImageId>) =
            listOf(pair.first, pair.second).map { id -> requireNotNull(reader.openImage(id)).inputStream.use { it.readBytes() } }
        fun sameBytes(a: List<ByteArray>, b: List<ByteArray>) = a.zip(b).forEach { (expected, actual) -> assertArrayEquals(expected, actual) }
        try {
            withDb(context, databaseName) { db ->
                val session = PlateSession(SourceKind.VIDEO_FILE, "content://synthetic/superseded-pair")
                val box = Hit(0, .9f, 160f, 100f, 120f, 36f)
                session.record(db, store, weak, 0L, Reading(box, "", .5f, valid = false))
                val first = db.vehicleResultDao().listByProject(session.groupId).single()
                trackId = first.trackId
                selectedResultId = first.id
                val firstObservation = requireNotNull(first.selectedObservationId)
                observationIds += firstObservation
                val prior = requireNotNull(store.archivedPair(firstObservation, trackId, 0L))
                initialPair = prior
                ids += listOf(prior.first, prior.second)
                assertEquals(first.frameImageId, prior.first.toString())
                assertEquals(first.cropImageId, prior.second.toString())
                oldBytes = readPair(store, prior)
                assertNull(first.normalizedOcrText)

                // A failed attempt to supersede the selected result must not remove or rewrite it.
                store.failOnSave(2)
                val better = Reading(box, "12ب34567", .95f, valid = true)
                val failed = runCatching { session.record(db, store, strong, 100_000L, better) }.exceptionOrNull()
                assertTrue(failed is IOException)
                assertEquals(first, db.vehicleResultDao().findById(first.id))
                assertEquals(1, db.plateObservationDao().countByTrack(trackId))
                sameBytes(oldBytes, readPair(store, prior))
                // Reconcile the failed attempt's now-empty reservation before taking the read lease.
                assertEquals(0, store.recoverPendingObservations(db))

                // An active export reader holds the existing evidence lease while capture selects
                // a better observation. Capture must not wait on deleting the previous pair.
                val held = CompletableDeferred<Unit>()
                val release = CompletableDeferred<Unit>()
                val exporter = async(Dispatchers.IO) {
                    EvidenceStore(context).keepImagesDuringExport {
                        sameBytes(oldBytes, readPair(store, prior))
                        held.complete(Unit)
                        release.await()
                        sameBytes(oldBytes, readPair(store, prior))
                    }
                }
                try {
                    withTimeout(5_000) { held.await() }
                    val writer = async(Dispatchers.IO) {
                        session.record(db, store, strong, 200_000L, better)
                    }
                    withTimeout(10_000) { writer.await() }
                } finally { release.complete(Unit) }
                exporter.await()
                val second = requireNotNull(db.vehicleResultDao().findById(first.id))
                assertEquals(trackId, second.trackId)
                assertEquals(1, session.count)
                assertEquals(2, db.plateObservationDao().countByTrack(trackId))
                assertEquals(better.text, second.normalizedOcrText)
                val selected = requireNotNull(second.selectedObservationId)
                assertNotEquals(firstObservation, selected)
                observationIds += selected
                val pair = requireNotNull(store.archivedPair(selected, trackId, 200_000L))
                replacementPair = pair
                ids += listOf(pair.first, pair.second)
                assertEquals(second.frameImageId, pair.first.toString())
                assertEquals(second.cropImageId, pair.second.toString())
                assertEquals(4, ids.distinct().size)
                newBytes = readPair(store, pair)
                assertFalse(oldBytes[0].contentEquals(newBytes[0]))
                assertFalse(oldBytes[1].contentEquals(newBytes[1]))
                sameBytes(oldBytes, readPair(store, prior))
            }
            // Reopen the real named Room database and retrieve each observation by its own ID,
            // track, and source timestamp exactly as the production review panel does.
            withDb(context, databaseName) { db ->
                val reader = EvidenceStore(context)
                val rows = db.plateObservationDao().getByTrackInTimestampOrder(trackId)
                assertEquals(observationIds, rows.map { it.id })
                val initial = rows[0]
                val replacement = rows[1]
                assertEquals(replacement.id, db.vehicleResultDao().findById(selectedResultId)?.selectedObservationId)
                val prior = requireNotNull(reader.archivedPair(initial.id, initial.trackId, initial.timestampTicks))
                val later = requireNotNull(reader.archivedPair(replacement.id, replacement.trackId, replacement.timestampTicks))
                assertEquals(initialPair, prior)
                assertEquals(replacementPair, later)
                sameBytes(oldBytes, readPair(reader, prior))
                sameBytes(newBytes, readPair(reader, later))
                assertNull(reader.archivedPair(initial.id, UUID.randomUUID().toString(), initial.timestampTicks))
                assertNull(reader.archivedPair(initial.id, initial.trackId, replacement.timestampTicks))

                // Corrupt checksum, then substitute another authentic manifest. Neither may
                // resolve the first observation to a possibly wrong pair; the JPEGs stay intact.
                val firstManifest = File(context.filesDir, "observation-pairs/${initial.id}.pair")
                val secondManifest = File(context.filesDir, "observation-pairs/${replacement.id}.pair")
                val saved = firstManifest.readBytes()
                try {
                    val damaged = saved.copyOf().apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() }
                    firstManifest.writeBytes(damaged)
                    assertNull(reader.archivedPair(initial.id, initial.trackId, initial.timestampTicks))
                    firstManifest.writeBytes(secondManifest.readBytes())
                    assertNull(reader.archivedPair(initial.id, initial.trackId, initial.timestampTicks))
                } finally { firstManifest.writeBytes(saved) }
                sameBytes(oldBytes, readPair(reader, requireNotNull(reader.archivedPair(initial.id, initial.trackId, initial.timestampTicks))))
                sameBytes(newBytes, readPair(reader, requireNotNull(reader.archivedPair(replacement.id, replacement.trackId, replacement.timestampTicks))))
            }
        } finally {
            observationIds.forEach { store.forgetPair(it) }
            ids.forEach { store.delete(it) }
            context.deleteDatabase(databaseName)
            weak.recycle()
            strong.recycle()
        }
    }

    @Test
    fun missingIncumbentArchiveDoesNotLoseItsOnlySelectedPairReference() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "synthetic-legacy-selection-${UUID.randomUUID()}.db"
        val store = EvidenceStore(context)
        val bitmap = Bitmap.createBitmap(320, 200, Bitmap.Config.ARGB_8888)
        val cleanup = mutableListOf<EvidenceImageId>()
        val observationIds = mutableListOf<String>()
        try {
            withDb(context, name) { db ->
                val session = PlateSession(SourceKind.VIDEO_FILE, "content://synthetic/legacy-selection")
                val box = Hit(0, .9f, 160f, 100f, 120f, 36f)
                session.record(db, store, bitmap, 0L, Reading(box, "", .5f, valid = false))
                val incumbent = db.vehicleResultDao().listByProject(session.groupId).single()
                val selected = requireNotNull(incumbent.selectedObservationId)
                observationIds += selected
                val initial = requireNotNull(store.archivedPair(selected, incumbent.trackId, 0L))
                cleanup += listOf(initial.first, initial.second)
                val original = cleanup.map { requireNotNull(store.openImage(it)).inputStream.use { input -> input.readBytes() } }
                // A synthetic legacy selected row whose archive never existed; only the
                // selected result holds its evidence references. Do not invent a manifest.
                store.forgetPair(selected)
                session.record(db, store, bitmap, 100_000L, Reading(box, "12ب34567", .95f))
                assertEquals(incumbent, db.vehicleResultDao().findById(incumbent.id))
                val rows = db.plateObservationDao().getByTrackInTimestampOrder(incumbent.trackId)
                assertEquals(2, rows.size)
                val latest = rows.last()
                observationIds += latest.id
                val archived = requireNotNull(store.archivedPair(latest.id, latest.trackId, latest.timestampTicks))
                cleanup += listOf(archived.first, archived.second)
                assertNull(store.archivedPair(selected, incumbent.trackId, 0L))
                listOf(initial.first, initial.second).forEachIndexed { index, id ->
                    assertArrayEquals(original[index], requireNotNull(store.openImage(id)).inputStream.use { input -> input.readBytes() })
                }
            }
        } finally {
            observationIds.forEach { store.forgetPair(it) }
            cleanup.forEach { store.delete(it) }
            bitmap.recycle()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun productionFactoryMigratesActualV6SchemaWithoutGuessingLegacyCoordinates() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "synthetic-bounds-migration-${UUID.randomUUID()}.db"
        // Use the real committed Room v6 export, packaged only in the instrumentation APK.
        val schema = instrumentation.context.assets.open(
            "com.example.iranplatereader.core.database.PlateReaderDatabase/6.json",
        ).bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        val entities = schema.getJSONArray("entities")
        fun String.forTable(name: String) = replace("\${TABLE_NAME}", name)
        try {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { legacy ->
                for (i in 0 until entities.length()) {
                    val table = entities.getJSONObject(i)
                    val tableName = table.getString("tableName")
                    legacy.execSQL(table.getString("createSql").forTable(tableName))
                    val indices = table.optJSONArray("indices")
                    for (j in 0 until (indices?.length() ?: 0)) {
                        legacy.execSQL(requireNotNull(indices).getJSONObject(j).getString("createSql").forTable(tableName))
                    }
                }
                val setup = schema.getJSONArray("setupQueries")
                for (i in 0 until setup.length()) legacy.execSQL(setup.getString(i))
                legacy.execSQL("INSERT INTO projects VALUES ('p', 'Synthetic', 1, 0, 'VIDEO_FILE', NULL, 1, 1000000, '', NULL, NULL)")
                legacy.execSQL("INSERT INTO vehicle_tracks VALUES ('t', 'p', 0, 0, 1, 1000000, 1)")
                legacy.execSQL("INSERT INTO plate_observations VALUES ('o', 't', 0, 1, 1000000, 'OPAQUE', NULL, 0.4, 'needs_review')")
                legacy.execSQL("INSERT INTO vehicle_results (id, track_id, selected_observation_id, original_ocr_text, confidence, status, frameImageId, cropImageId) VALUES ('r', 't', 'o', 'OPAQUE', 0.4, 'needs_review', 'synthetic-frame', 'synthetic-crop')")
                legacy.version = 6
            }
            withDb(context, name) { migrated ->
                val row = requireNotNull(migrated.vehicleResultDao().findById("r"))
                assertEquals(8, migrated.openHelper.writableDatabase.version)
                assertEquals("o", row.selectedObservationId)
                assertEquals("OPAQUE", row.originalOcrText)
                assertEquals("synthetic-frame", row.frameImageId)
                assertEquals("synthetic-crop", row.cropImageId)
                assertNull(row.evidenceBox())
                // Deliberately damage one trigger on this disposable named fixture.
                // The normal reopen must still restore the missing consistency rule.
                migrated.openHelper.writableDatabase.execSQL("DROP TRIGGER plate_entries_consistency_insert")
            }
            withDb(context, name) { reopened ->
                assertNull(requireNotNull(reopened.vehicleResultDao().findById("r")).evidenceBox())
                reopened.openHelper.writableDatabase.query(
                    "SELECT name FROM sqlite_master WHERE type = 'trigger' AND name = 'plate_entries_consistency_insert'"
                ).use { cursor -> assertTrue(cursor.moveToFirst()) }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun fullFrameAndCropBoundsRemainPairedAfterDiskReopenAndZipExport() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "synthetic-bounds-evidence-${UUID.randomUUID()}.db"
        val store = EvidenceStore(context)
        val frame = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)
        val preview = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888)
        frame.eraseColor(Color.rgb(100, 100, 100))
        preview.eraseColor(Color.rgb(100, 100, 100))
        val cleanup = mutableListOf<EvidenceImageId>()
        try {
            var batchId = ""
            val expected = NormalizedEvidenceBox(0.375, 70.0 / 180, 0.625, 110.0 / 180)
            withDb(context, name) { db ->
                val session = PlateSession(SourceKind.VIDEO_FILE, "content://synthetic/box")
                session.record(db, store, preview, 0L,
                    Reading(Hit(0, .8f, 80f, 45f, 40f, 20f), "OPAQUE", .4f, valid = false)) { frame }
                assertEquals(1, session.count)
                val batch = db.batchDao().getAll().single()
                batchId = batch.id
                val result = requireNotNull(RoomBatchRepository(db).load(batchId).records.single().result)
                cleanup += listOf(result.frameImageId, result.cropImageId).map {
                    EvidenceImageId(UUID.fromString(requireNotNull(it)))
                }
                assertEquals(expected, result.evidenceBox())
            }

            // The on-disk database and new EvidenceStore are reopened without the capture session.
            // This proves persistence across a close/new open, not actual process-death behavior.
            val (approvedSnapshot, retainedFrameBytes, retainedCropBytes) = withDb(context, name) { db ->
                val reopenedStore = EvidenceStore(context)
                val repository = RoomBatchRepository(db, reopenedStore)
                val pending = repository.load(batchId).records.single()
                val result = requireNotNull(pending.result)
                assertEquals(expected, result.evidenceBox())
                val ids = listOf(result.frameImageId, result.cropImageId).map {
                    EvidenceImageId(UUID.fromString(requireNotNull(it)))
                }
                assertEquals(cleanup, ids)
                val fullBytes = requireNotNull(reopenedStore.openImage(ids[0])).inputStream.use { it.readBytes() }
                val cropBytes = requireNotNull(reopenedStore.openImage(ids[1])).inputStream.use { it.readBytes() }
                assertMarkedFrame(fullBytes)
                val crop = requireNotNull(BitmapFactory.decodeByteArray(cropBytes, 0, cropBytes.size))
                try {
                    assertEquals(80, crop.width)
                    assertEquals(40, crop.height)
                    val middle = crop.getPixel(40, 20)
                    assertTrue(kotlin.math.abs(Color.green(middle) - Color.red(middle)) < 12)
                } finally { crop.recycle() }

                // Preserve approval contract and read back the exact marked preview bytes in the ZIP.
                repository.savePlateReviewed(pending, "TEST-CORRECTED")
                repository.addViolation("synthetic label")
                val edited = repository.load(batchId).records.single()
                repository.setReviewedOverrides(batchId, setOf(edited.entry.id), listOf(edited),
                    db.violationTypeDao().getAll().single().id, null, "synthetic address")
                val ready = repository.load(batchId).records.single()
                repository.decideReviewed(ready, true)
                val approved = repository.load(batchId).records.single()
                val zip = ByteArrayOutputStream()
                assertEquals(1, writeBatch(db, batchId, "zip", reopenedStore,
                    setOf(approved.entry.id), listOf(approved)) { zip })
                var foundFrame = false
                var foundCrop = false
                ZipInputStream(zip.toByteArray().inputStream()).use { input ->
                    while (true) {
                        val entry = input.nextEntry ?: break
                        when {
                            entry.name.endsWith("/best_frame.jpg") -> {
                                assertArrayEquals(fullBytes, input.readBytes())
                                foundFrame = true
                            }
                            entry.name.endsWith("/plate_crop.jpg") -> {
                                assertArrayEquals(cropBytes, input.readBytes())
                                foundCrop = true
                            }
                        }
                    }
                }
                assertTrue(foundFrame && foundCrop)
                // The exact archived pair belongs to the original observation timestamp.
                // A DB row with the same ID/track but changed ticks must not relabel its images.
                val selected = requireNotNull(db.plateObservationDao().findById(requireNotNull(result.selectedObservationId)))
                db.plateObservationDao().upsert(selected.copy(timestampTicks = selected.timestampTicks + 1))
                try {
                    for (format in listOf("csv", "xlsx", "zip")) {
                        var opened = false
                        val failure = runCatching {
                            writeBatch(db, batchId, format, reopenedStore,
                                setOf(approved.entry.id), listOf(approved), context.cacheDir) {
                                opened = true
                                ByteArrayOutputStream()
                            }
                        }.exceptionOrNull()
                        assertTrue("Stale manifest timestamp accepted by $format", failure is ReviewEvidenceException)
                        assertFalse(opened)
                    }
                } finally { db.plateObservationDao().upsert(selected) }
                val cropFile = File(context.filesDir, "plate-evidence/${ids[1].value}.jpg")
                try {
                    cropFile.writeBytes(byteArrayOf(0xff.toByte(), 0xd8.toByte(), 7, 0xff.toByte(), 0xd9.toByte()))
                    for (format in listOf("csv", "xlsx", "zip")) {
                        var opened = false
                        val failure = runCatching {
                            writeBatch(db, batchId, format, reopenedStore,
                                setOf(approved.entry.id), listOf(approved), context.cacheDir) {
                                opened = true
                                ByteArrayOutputStream()
                            }
                        }.exceptionOrNull()
                        assertTrue(failure is ReviewEvidenceException)
                        assertFalse("Malformed saved evidence opened $format destination", opened)
                    }
                } finally { cropFile.writeBytes(cropBytes) }
                assertEquals(approved, repository.load(batchId).records.single())

                // A failed private write must not damage the already approved local pair.
                val evidenceDirectory = File(context.filesDir, "plate-evidence")
                val beforeFailure = evidenceDirectory.list()?.toSet().orEmpty()
                reopenedStore.failOnSave(1)
                val failedSave = runCatching { reopenedStore.save(preview) }
                failedSave.getOrNull()?.let { cleanup += it }
                assertTrue(failedSave.exceptionOrNull() is IOException)
                assertEquals(beforeFailure, evidenceDirectory.list()?.toSet().orEmpty())
                Triple(approved, fullBytes, cropBytes)
            }
            withDb(context, name) { db ->
                val afterFailureStore = EvidenceStore(context)
                val afterFailure = RoomBatchRepository(db, afterFailureStore).load(batchId).records.single()
                assertEquals(approvedSnapshot, afterFailure)
                assertEquals(1, db.batchDao().getAll().size)
                assertEquals(1, db.plateEntryDao().getByBatch(batchId).size)
                assertArrayEquals(retainedFrameBytes,
                    requireNotNull(afterFailureStore.openImage(cleanup[0])).inputStream.use { it.readBytes() })
                assertArrayEquals(retainedCropBytes,
                    requireNotNull(afterFailureStore.openImage(cleanup[1])).inputStream.use { it.readBytes() })
            }
        } finally {
            cleanup.forEach { store.delete(it) }
            frame.recycle()
            preview.recycle()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun manualApprovalRequiresDecodableDistinctEvidenceAndRechecksAfterPreview() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "synthetic-review-integrity-${UUID.randomUUID()}.db"
        val store = EvidenceStore(context)
        val frame = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
        frame.eraseColor(Color.GRAY)
        val cleanup = mutableListOf<EvidenceImageId>()
        try {
            withDb(context, name) { db ->
                val repository = RoomBatchRepository(db, store)
                val session = PlateSession(SourceKind.VIDEO_FILE, "content://synthetic/integrity")
                session.record(db, store, frame, 0L,
                    Reading(Hit(0, .8f, 32f, 24f, 24f, 12f), "OPAQUE", .4f, valid = false))
                val batchId = db.batchDao().getAll().single().id
                val initial = repository.load(batchId).records.single()
                val original = requireNotNull(initial.result)
                val frameId = EvidenceImageId(UUID.fromString(requireNotNull(original.frameImageId)))
                val cropId = EvidenceImageId(UUID.fromString(requireNotNull(original.cropImageId)))
                cleanup += listOf(frameId, cropId)
                repository.savePlateReviewed(initial, "OPAQUE-MANUAL")
                repository.addViolation("synthetic label")
                val edited = repository.load(batchId).records.single()
                repository.setReviewedOverrides(batchId, setOf(edited.entry.id), listOf(edited),
                    db.violationTypeDao().getAll().single().id, null, "synthetic address")

                suspend fun assertDenied() {
                    val candidate = repository.load(batchId).records.single()
                    assertEquals(ReviewEvidenceStatus.INVALID, repository.reviewEvidenceStatus(candidate))
                    assertTrue(runCatching { repository.decideReviewed(candidate, true) }.exceptionOrNull() is IllegalArgumentException)
                    val unchanged = repository.load(batchId).records.single()
                    assertEquals(candidate, unchanged)
                    assertEquals("needs_review", unchanged.entry.reviewStatus)
                    assertNull(unchanged.entry.reviewedAtSeconds)
                }

                assertEquals(ReviewEvidenceStatus.VALID_KNOWN_BOUNDS,
                    repository.reviewEvidenceStatus(repository.load(batchId).records.single()))
                // A migrated pair may be readable even though its historical bounds are unknown.
                db.vehicleResultDao().upsert(original.copy(bboxX1 = null, bboxY1 = null, bboxX2 = null, bboxY2 = null))
                assertEquals(ReviewEvidenceStatus.VALID_LEGACY_BOUNDS_UNKNOWN,
                    repository.reviewEvidenceStatus(repository.load(batchId).records.single()))

                db.vehicleResultDao().upsert(original.copy(frameImageId = "bad-id"))
                assertDenied()
                db.vehicleResultDao().upsert(original.copy(cropImageId = original.frameImageId))
                assertDenied()
                db.vehicleResultDao().upsert(original.copy(frameImageId = original.cropImageId, cropImageId = original.frameImageId))
                assertDenied()
                db.vehicleResultDao().upsert(original.copy(bboxX2 = 0.8))
                assertDenied()
                db.vehicleResultDao().upsert(original)

                // A different, decodable crop of the same dimensions must fail the exact
                // archive role binding, even though dimensions alone would accept it.
                val foreignCrop = Bitmap.createBitmap(24, 12, Bitmap.Config.ARGB_8888)
                foreignCrop.eraseColor(Color.BLUE)
                val foreignId = try { store.save(foreignCrop) } finally { foreignCrop.recycle() }
                cleanup += foreignId
                db.vehicleResultDao().upsert(original.copy(cropImageId = foreignId.toString()))
                assertDenied()
                db.vehicleResultDao().upsert(original)

                // Distinguish corrupted existing manifests from legacy rows with no manifest.
                val observationId = requireNotNull(original.selectedObservationId)
                val manifest = File(context.filesDir, "observation-pairs/$observationId.pair")
                val manifestBytes = manifest.readBytes()
                try {
                    manifest.writeBytes(manifestBytes.copyOf().apply { this[lastIndex] = (last().toInt() xor 1).toByte() })
                    assertDenied()
                } finally { manifest.writeBytes(manifestBytes) }
                val hidden = File(manifest.parentFile, "$observationId.synthetic-legacy-test")
                assertTrue(manifest.renameTo(hidden))
                try {
                    assertEquals(ReviewEvidenceStatus.VALID_KNOWN_BOUNDS,
                        repository.reviewEvidenceStatus(repository.load(batchId).records.single()))
                } finally { assertTrue(hidden.renameTo(manifest)) }

                // A marker-only check would accept this malformed JPEG; the decoder must reject it.
                val cropFile = File(context.filesDir, "plate-evidence/${cropId.value}.jpg")
                val realCrop = cropFile.readBytes()
                cropFile.writeBytes(byteArrayOf(0xff.toByte(), 0xd8.toByte(), 7, 0xff.toByte(), 0xd9.toByte()))
                assertDenied()
                cropFile.writeBytes(realCrop)
                val ready = repository.load(batchId).records.single()
                assertEquals(ReviewEvidenceStatus.VALID_KNOWN_BOUNDS, repository.reviewEvidenceStatus(ready))
                // No DB mutation: a previous successful UI file check must not allow later approval.
                assertTrue(store.delete(cropId))
                assertTrue(runCatching { repository.decideReviewed(ready, true) }.exceptionOrNull() is ReviewEvidenceException)
                assertEquals(ready, repository.load(batchId).records.single())

                repository.decideReviewed(ready, false)
                val rejected = repository.load(batchId).records.single()
                assertEquals("rejected", rejected.entry.reviewStatus)
                repository.reopenReviewed(rejected)
                val reopened = repository.load(batchId).records.single()
                assertEquals("needs_review", reopened.entry.reviewStatus)
                assertNull(reopened.entry.reviewedAtSeconds)
            }
        } finally {
            cleanup.forEach { store.delete(it) }
            frame.recycle()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun blankImagePreviewIsBoundedAndMissingFileDoesNotInventContent() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = EvidenceStore(context)
        val blank = Bitmap.createBitmap(1600, 800, Bitmap.Config.ARGB_8888)
        blank.eraseColor(Color.GRAY)
        val id = try { store.save(blank) } finally { blank.recycle() }
        try {
            val original = requireNotNull(store.openImage(id)).inputStream.use { it.readBytes() }
            val thumbnail = requireNotNull(loadReviewPreview(store, id.toString(), thumbnail = true))
            try {
                assertEquals(320, thumbnail.width)
                assertEquals(160, thumbnail.height)
            } finally { thumbnail.recycle() }
            val detail = requireNotNull(loadReviewPreview(store, id.toString(), thumbnail = false))
            try {
                assertEquals(1280, detail.width)
                assertEquals(640, detail.height)
            } finally { detail.recycle() }
            assertArrayEquals(original, requireNotNull(store.openImage(id)).inputStream.use { it.readBytes() })
            assertTrue(store.delete(id))
            assertNull(loadReviewPreview(store, id.toString(), thumbnail = false))
            assertNull(loadReviewPreview(store, "not-a-uuid", thumbnail = true))
        } finally { store.delete(id) }
    }

    private suspend fun <T> withDb(
        context: Context, name: String, block: suspend (PlateReaderDatabase) -> T,
    ): T {
        val db = PlateReaderDatabase.create(context, name)
        try { return block(db) } finally { db.close() }
    }

    private fun assertMarkedFrame(bytes: ByteArray) {
        val image = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
        try {
            assertEquals(320, image.width)
            assertEquals(180, image.height)
            // JPEG may slightly shift color; look for actual green pixels along the stored top edge.
            val marked = (68..72).sumOf { y ->
                (125..195).count { x ->
                    val pixel = image.getPixel(x, y)
                    Color.green(pixel) - Color.red(pixel) > 25 && Color.green(pixel) - Color.blue(pixel) > 25
                }
            }
            assertTrue("No outline near the persisted bounds", marked >= 30)
            val outside = image.getPixel(10, 10)
            assertTrue(kotlin.math.abs(Color.green(outside) - Color.red(outside)) < 12)
        } finally { image.recycle() }
    }
}
