package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.iranplatereader.app.ui.batch.RoomBatchRepository
import com.example.iranplatereader.app.ui.export.writeBatch
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.export.EvidenceImageId
import com.example.iranplatereader.core.model.NormalizedEvidenceBox
import com.example.iranplatereader.core.model.SourceKind
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Persistent local DB and private files, synthetic geometry only, no model or identifiers. */
@RunWith(AndroidJUnit4::class)
class EvidenceBoundsPersistenceTest {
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
            }
            withDb(context, name) { reopened ->
                assertNull(requireNotNull(reopened.vehicleResultDao().findById("r")).evidenceBox())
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
            withDb(context, name) { db ->
                val reopenedStore = EvidenceStore(context)
                val repository = RoomBatchRepository(db)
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
            }
        } finally {
            cleanup.forEach { store.delete(it) }
            frame.recycle()
            preview.recycle()
            context.deleteDatabase(name)
        }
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
