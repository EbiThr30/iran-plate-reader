package com.example.iranplatereader.app.media

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.app.ui.batch.RoomBatchRepository
import com.example.iranplatereader.app.ui.export.writeBatch
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.export.EvidenceImageId
import com.example.iranplatereader.core.model.SourceKind
import java.io.File
import java.util.UUID
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/**
 * One test-only fake outcome flows from actual Android media decode to
 * paired evidence, manual review and export file readback. The fake is not
 * an inference model, and no fake code is included in the installed app.
 */
@RunWith(AndroidJUnit4::class)
class SyntheticV1FlowTest {
    private fun fakeReading(index: Long): Reading? {
        // Only two opaque synthetic outcomes; intentionally not a real plate.
        if (index !in 0L..1L) return null
        return Reading(Hit(0, .8f, 160f, 90f, 50f, 24f), "SYNTHETIC", .4f, valid = false)
    }

    @Test fun decodedSyntheticFixtureFlowsThroughManualReviewAndLocalExport() =
        withSyntheticVideo("synthetic-abstract-moving-markers.mp4") { context, uri ->
            runBlocking {
                val store = EvidenceStore(context)
                val db = Room.inMemoryDatabaseBuilder(context, PlateReaderDatabase::class.java).build()
                val files = mutableListOf<File>()
                try {
                    val metadata = VideoMetadataReader(context).read(uri)
                    val session = PlateSession(SourceKind.VIDEO_FILE, "content://synthetic/test")
                    val summary = VideoFrameDecoder(context).decode(uri) { image, checkpoint ->
                        fakeReading(checkpoint.frameIndex)?.let { reading ->
                            val frame = videoFramePreview(image, metadata.rotationDegrees)
                            try { session.record(db, store, frame, checkpoint.presentationTimeUs, reading) }
                            finally { frame.recycle() }
                        }
                    }
                    assertEquals(80L, summary.frameCount)
                    assertEquals(1, session.count)
                    val batch = db.batchDao().getAll().single()
                    val repository = RoomBatchRepository(db)
                    val pending = repository.load(batch.id).records.single()
                    assertEquals("needs_review", pending.entry.reviewStatus)
                    assertNull(pending.plate)
                    val ids = setOf(pending.entry.id)
                    var opened = false
                    assertTrue(runCatching {
                        writeBatch(db, batch.id, "zip", store, ids) {
                            opened = true; error("pending output must not open")
                        }
                    }.isFailure)
                    assertFalse(opened)

                    // Explicit manual correction and independently selected metadata.
                    repository.savePlateReviewed(pending, "TEST-CORRECTED")
                    repository.addViolation("synthetic test title")
                    val type = db.violationTypeDao().getAll().single()
                    val edited = repository.load(batch.id).records.single()
                    repository.setReviewedOverrides(batch.id, ids, listOf(edited),
                        type.id, null, "synthetic manual address")
                    val ready = repository.load(batch.id).records.single()
                    repository.decideReviewed(ready, true)
                    val approved = repository.load(batch.id).records.single()
                    assertEquals("human_confirmed", approved.entry.reviewStatus)
                    assertEquals("TEST-CORRECTED", approved.plate)

                    for (format in listOf("csv", "xlsx", "zip")) {
                        val file = File.createTempFile("lpi-synthetic-check-", ".$format", context.cacheDir)
                        files += file
                        assertEquals(1, writeBatch(db, batch.id, format, store, ids, listOf(approved)) {
                            file.outputStream()
                        })
                        assertTrue(file.length() > 0)
                        when (format) {
                            "csv" -> assertTrue(file.readText().contains("TEST-CORRECTED"))
                            "xlsx" -> ZipFile(file).use { zip ->
                                val names = zip.entries().asSequence().map { it.name }.toList()
                                assertTrue("xl/worksheets/sheet1.xml" in names)
                                assertEquals(2, names.count { it.startsWith("xl/media/") })
                            }
                            "zip" -> ZipFile(file).use { zip ->
                                val names = zip.entries().asSequence().map { it.name }.toList()
                                assertEquals(2, names.count { it.endsWith(".jpg") })
                                val workbook = checkNotNull(zip.getEntry("PlateReport/report.xlsx"))
                                ZipInputStream(zip.getInputStream(workbook)).use { xlsx ->
                                    val inner = generateSequence { xlsx.nextEntry?.name }.toList()
                                    assertTrue("xl/worksheets/sheet1.xml" in inner)
                                    assertEquals(2, inner.count { it.startsWith("xl/media/") })
                                }
                            }
                        }
                    }
                } finally {
                    files.forEach { it.delete() }
                    for (batch in db.batchDao().getAll()) {
                        for (record in RoomBatchRepository(db).load(batch.id).records) {
                            for (id in listOfNotNull(record.result?.frameImageId, record.result?.cropImageId)) {
                                store.delete(EvidenceImageId(UUID.fromString(id)))
                            }
                        }
                    }
                    db.close()
                }
            }
        }

    /** Decoder stress only: blank 10-minute H.264, no inference or physical-phone budget claim. */
    @Test fun streamsTenMinuteBlankFixtureWithoutRetainingFrames() =
        withSyntheticVideo("synthetic-10min-blank.mp4") { context, uri ->
            runBlocking {
                var count = 0L
                var previous = Long.MIN_VALUE
                val result = VideoFrameDecoder(context).decode(uri) { _, checkpoint ->
                    assertTrue(checkpoint.presentationTimeUs > previous)
                    previous = checkpoint.presentationTimeUs
                    count++
                }
                assertEquals(6000L, count)
                assertEquals(6000L, result.frameCount)
                assertEquals(5999L, result.lastCheckpoint?.frameIndex)
            }
        }
}
