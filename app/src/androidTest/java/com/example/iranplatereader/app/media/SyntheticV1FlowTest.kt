package com.example.iranplatereader.app.media

import android.graphics.Bitmap
import android.os.Debug
import android.os.SystemClock
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.iranplatereader.app.ui.batch.RoomBatchRepository
import com.example.iranplatereader.app.ui.batch.DuplicateAuditStore
import com.example.iranplatereader.app.ui.batch.DuplicateDecision
import com.example.iranplatereader.app.ui.batch.DuplicateKey
import com.example.iranplatereader.app.ui.export.selectedExportHistory
import com.example.iranplatereader.app.ui.export.writeBatch
import com.example.iranplatereader.core.database.PlateReaderDatabase
import com.example.iranplatereader.core.export.EvidenceImageId
import com.example.iranplatereader.core.export.ExportHistoryBudget
import com.example.iranplatereader.core.export.ExportHistoryTooLargeException
import com.example.iranplatereader.core.model.SourceKind
import java.io.File
import java.util.UUID
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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
                    val repository = RoomBatchRepository(db, store)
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
                    // Extend the same reviewed track beyond the old 256-observation limit.
                    val track = requireNotNull(ready.track)
                    val template = db.plateObservationDao().getByTrackInTimestampOrder(track.id).last()
                    db.plateObservationDao().insertAll((1..300).map { n ->
                        template.copy(id = UUID.randomUUID().toString(),
                            timestampTicks = track.lastSeenTicks + n, rawOcrText = "synthetic-extra-$n")
                    })
                    db.vehicleTrackDao().upsert(track.copy(lastSeenTicks = track.lastSeenTicks + 300,
                        observationCount = track.observationCount + 300))
                    val approved = repository.load(batch.id).records.single()
                    val expectedRows = db.plateObservationDao().getByTrackInTimestampOrder(track.id)
                    val footprint = db.plateObservationDao().exportFootprint(track.id)
                    assertEquals(expectedRows.size.toLong(), footprint.rowCount)
                    assertEquals(expectedRows.sumOf { row ->
                        listOfNotNull(row.id, row.rawOcrText, row.normalizedOcrText, row.status)
                            .sumOf { it.toByteArray(Charsets.UTF_8).size.toLong() }
                    }, footprint.textBytes)
                    assertEquals("human_confirmed", approved.entry.reviewStatus)
                    assertEquals("TEST-CORRECTED", approved.plate)

                    // Another unselected track has private source text/evidence and is the other
                    // endpoint of a human duplicate decision. Its identifiers must not leak.
                    val otherFrame = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)
                    try {
                        session.record(db, store, otherFrame, track.lastSeenTicks + 2_000_000L,
                            Reading(Hit(0, .8f, 30f, 30f, 30f, 15f), "UNSELECTED-MARKER", .4f, valid = false))
                    } finally { otherFrame.recycle() }
                    val unselected = repository.load(batch.id).records.single { it.entry.id !in ids }
                    val duplicateHistory = DuplicateAuditStore(context, true).use { audit ->
                        val pair = DuplicateKey.of(approved.entry.id, unselected.entry.id)
                        val endpoints = setOf(approved.entry.id, unselected.entry.id)
                        audit.decide(pair, null, DuplicateDecision.MERGE, endpoints)
                        audit.decide(pair, audit.history().getValue(pair).last().sequence, DuplicateDecision.UNDO, endpoints)
                        val rejected = runCatching { audit.selectedExportHistory(ids, ExportHistoryBudget(1)) }
                        assertTrue(rejected.exceptionOrNull() is ExportHistoryTooLargeException)
                        audit.selectedExportHistory(ids)
                    }
                    assertEquals(ids, duplicateHistory.keys)
                    assertEquals(listOf("MERGE", "UNDO"), duplicateHistory.getValue(approved.entry.id).map { it.action })
                    var historyDestinationOpened = false
                    assertTrue(runCatching {
                        writeBatch(db, batch.id, "zip", store, ids,
                            decisionHistory = mapOf(unselected.entry.id to duplicateHistory.getValue(approved.entry.id))) {
                            historyDestinationOpened = true
                            error("unselected history must not open destination")
                        }
                    }.isFailure)
                    assertFalse(historyDestinationOpened)
                    // Audit fits exactly, but the selected observation aggregate does not.
                    // All formats must refuse before staging or opening the destination.
                    for (format in listOf("csv", "xlsx", "zip")) {
                        val tooLarge = runCatching {
                            writeBatch(db, batch.id, format, store, ids, listOf(approved),
                                stagingDirectory = context.cacheDir, decisionHistory = duplicateHistory,
                                historyBudget = ExportHistoryBudget(2 * ExportHistoryBudget.DECISION_ROW_COST)) {
                                historyDestinationOpened = true
                                error("oversized history must not open destination")
                            }
                        }
                        assertTrue(tooLarge.exceptionOrNull() is ExportHistoryTooLargeException)
                        assertFalse(historyDestinationOpened)
                    }
                    fun assertSelectedOnly(text: String) {
                        assertFalse(text.contains("UNSELECTED-MARKER"))
                        assertFalse(text.contains(unselected.entry.id))
                        assertFalse(text.contains(requireNotNull(unselected.result).id))
                        assertFalse(text.contains(unselected.entry.trackId))
                    }
                    for (format in listOf("csv", "xlsx", "zip")) {
                        val file = File.createTempFile("lpi-synthetic-check-", ".$format", context.cacheDir)
                        files += file
                        assertEquals(1, writeBatch(db, batch.id, format, store, ids, listOf(approved), stagingDirectory = context.cacheDir,
                            decisionHistory = duplicateHistory, readBack = { file.inputStream() }) {
                            file.outputStream()
                        })
                        assertTrue(file.length() > 0)
                        when (format) {
                            "csv" -> {
                                val csv = file.readText()
                                assertTrue(csv.startsWith("\uFEFFشماره پلاک"))
                                assertTrue(csv.contains("TEST-CORRECTED"))
                                assertTrue(csv.contains("synthetic-extra-300"))
                                assertTrue(csv.contains("pair-1:MERGE@"))
                                assertTrue(csv.contains("pair-1:UNDO@"))
                                assertSelectedOnly(csv)
                                assertTrue(csv.contains("human_confirmed"))
                            }
                            "xlsx" -> ZipFile(file).use { zip ->
                                val names = zip.entries().asSequence().map { it.name }.toList()
                                assertTrue("xl/worksheets/sheet1.xml" in names)
                                val xml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().use { it.readText() }
                                assertTrue(xml.contains("rightToLeft=\"1\""))
                                assertTrue(xml.contains("TEST-CORRECTED"))
                                assertTrue(xml.replace(Regex("<[^>]+>"), "").contains("synthetic-extra-300"))
                                assertTrue(xml.contains("pair-1:MERGE@"))
                                assertTrue(xml.contains("pair-1:UNDO@"))
                                assertSelectedOnly(xml)
                                assertEquals(2, names.count { it.startsWith("xl/media/") })
                            }
                            "zip" -> ZipFile(file).use { zip ->
                                val names = zip.entries().asSequence().map { it.name }.toList()
                                assertEquals(2, names.count { it.endsWith(".jpg") })
                                val report = zip.getInputStream(checkNotNull(zip.getEntry("PlateReport/report.json")))
                                    .bufferedReader().use { it.readText() }
                                assertSelectedOnly(report)
                                val observations = zip.getInputStream(checkNotNull(zip.getEntry("PlateReport/Observations.csv")))
                                    .bufferedReader().use { it.readText() }
                                val decisions = zip.getInputStream(checkNotNull(zip.getEntry("PlateReport/DuplicateDecisions.csv")))
                                    .bufferedReader().use { it.readText() }
                                assertTrue(observations.startsWith("\uFEFFrecordId,trackId,observationId"))
                                assertEquals(track.observationCount + 301, observations.lines().size)
                                assertTrue(observations.contains("synthetic-extra-300"))
                                assertTrue(decisions.startsWith("\uFEFFrecordId,trackId,pair,action"))
                                assertEquals(3, decisions.lines().size)
                                assertTrue(decisions.contains(",pair-1,MERGE,"))
                                assertTrue(decisions.contains(",pair-1,UNDO,"))
                                assertSelectedOnly(observations)
                                assertSelectedOnly(decisions)
                                val json = org.json.JSONArray(report).getJSONObject(0)
                                val history = org.json.JSONArray(json.getString("observationTimes"))
                                assertEquals(track.observationCount + 300, history.length())
                                assertEquals("synthetic-extra-300", history.getJSONObject(history.length() - 1).getString("raw"))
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

    /**
     * Decoder stress only: generated blank H.264, no inference or device budget claim.
     * Interrupt the decoder after 300 delivered frames, persist its checkpoint,
     * and recreate the decoder. This tests decoder resume, not Android process death
     * or recognition/session-state recovery.
     */
    @Test fun streamsTenMinuteBlankFixtureWithoutRetainingFrames() =
        withSyntheticVideo("synthetic-10min-blank.mp4") { context, uri ->
            runBlocking {
                val checkpointFile = File.createTempFile("lpi-decoder-checkpoint-", ".txt", context.cacheDir)
                val report = File(context.filesDir, "synthetic-benchmarks/decoder-ten-minute.json")
                try {
                    // A stale successful report must not survive a failed rerun.
                    if (report.exists()) assertTrue(report.delete())
                    var count = 0L
                    var previous = Long.MIN_VALUE
                    var sampledPeakPssKiB = 0
                    var pssSamples = 0
                    fun samplePss() {
                        val memory = Debug.MemoryInfo()
                        Debug.getMemoryInfo(memory)
                        sampledPeakPssKiB = maxOf(sampledPeakPssKiB, memory.totalPss)
                        pssSamples++
                    }
                    fun accept(checkpoint: DecodeCheckpoint) {
                        assertEquals(count, checkpoint.frameIndex)
                        assertEquals(count * 100_000L, checkpoint.presentationTimeUs)
                        assertTrue(checkpoint.presentationTimeUs > previous)
                        previous = checkpoint.presentationTimeUs
                        count++
                        if (count % 100L == 0L) samplePss()
                    }
                    samplePss()
                    val startedNs = SystemClock.elapsedRealtimeNanos()
                    val interrupted = runCatching {
                        VideoFrameDecoder(context).decode(uri) { _, checkpoint ->
                            accept(checkpoint)
                            if (count == 300L) {
                                checkpointFile.writeText("${checkpoint.frameIndex}\n${checkpoint.presentationTimeUs}\n")
                                throw CancellationException("Synthetic decoder interruption")
                            }
                        }
                    }
                    assertTrue(interrupted.exceptionOrNull() is CancellationException)
                    assertEquals(300L, count)
                    val persisted = checkpointFile.readLines().map(String::toLong)
                    assertEquals(2, persisted.size)
                    val checkpoint = DecodeCheckpoint(persisted[0], persisted[1])
                    assertEquals(299L, checkpoint.frameIndex)
                    val result = VideoFrameDecoder(context).decode(uri, checkpoint) { _, next ->
                        accept(next)
                    }
                    val elapsedNs = SystemClock.elapsedRealtimeNanos() - startedNs
                    samplePss()
                    assertEquals(6000L, count)
                    assertEquals(5700L, result.frameCount)
                    assertEquals(5999L, result.lastCheckpoint?.frameIndex)
                    assertTrue(elapsedNs > 0 && sampledPeakPssKiB > 0)
                    assertTrue(report.parentFile!!.isDirectory || report.parentFile!!.mkdirs())
                    report.writeText(JSONObject()
                        .put("scope", "synthetic blank video, Android instrumentation; decoder only")
                        .put("elapsed_ms", elapsedNs / 1_000_000.0)
                        .put("delivered_media_frames", count)
                        .put("elapsed_ms_per_delivered_media_frame", elapsedNs / 1_000_000.0 / count)
                        .put("replayed_checkpoint_frames", 300)
                        .put("resumed_delivered_frames", result.frameCount)
                        .put("app_process_sampled_peak_pss_kib", sampledPeakPssKiB)
                        .put("pss_samples", pssSamples)
                        .put("pss_sample_every_delivered_frames", 100)
                        .put("process_death_recovery", "NOT MEASURED")
                        .put("inference_ms_per_frame", "NOT MEASURED")
                        .put("physical_phone_peak_ram", "NOT MEASURED")
                        .toString(2))
                } finally {
                    assertTrue(checkpointFile.delete())
                }
            }
        }
}
