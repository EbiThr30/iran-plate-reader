package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.iranplatereader.core.fusion.QualitySignals
import com.example.iranplatereader.core.pipeline.QualityAssessor
import com.example.iranplatereader.core.model.BoundingBox
import com.example.iranplatereader.core.model.Detection
import com.example.iranplatereader.core.model.OcrResult
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.SourceKind
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceTimestamp
import com.example.iranplatereader.core.model.VehicleClass
import com.example.iranplatereader.core.ocr.ConfigurablePlateParser
import com.example.iranplatereader.core.pipeline.ImageData
import com.example.iranplatereader.core.pipeline.InputFrame
import com.example.iranplatereader.core.pipeline.ModelBackedPipelineFactory
import com.example.iranplatereader.core.pipeline.OverlapPlateTracker
import com.example.iranplatereader.core.pipeline.PlateCrop
import com.example.iranplatereader.core.pipeline.PlateDetectorCropper
import com.example.iranplatereader.core.pipeline.PlateRecognizer
import com.example.iranplatereader.core.pipeline.RecognitionPipeline
import com.example.iranplatereader.core.pipeline.TrackSnapshot
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Bridges [FrameSource] packets to [RecognitionPipeline] using the real
 * on-device plate model, then persists fused per-track results through the
 * existing [PlateSession] Room path.
 *
 * One instance owns one source's pipeline session; create a new instance per
 * source and [close] it to release the model and database. All stage work runs
 * on the caller's dispatcher. The processor is single-use per source.
 *
 * Timestamp domains are preserved: video packets use VIDEO_PRESENTATION ticks,
 * camera packets use CAMERA_SENSOR ticks; the two are never mixed because each
 * processor is bound to exactly one [ProjectSource].
 *
 * The shipped model is single-stage (plates + glyphs, no vehicle detector), so
 * each plate becomes one vehicle detection tracked by [OverlapPlateTracker];
 * the pipeline still supplies quality assessment, crop extraction, OCR,
 * validation, temporal fusion and best-evidence selection.
 */
internal class PipelineFrameProcessor(
    context: Context,
    private val kind: SourceKind,
    private val locator: String?,
    private val session: PlateSession,
) : java.io.Closeable {
    private val appContext = context.applicationContext
    private val engine = LocalModel.open(appContext)
    private val db = com.example.iranplatereader.core.database.PlateReaderDatabase.create(appContext)
    private val store = EvidenceStore(appContext)

    private val projectId = ProjectId.newId()
    private val timebase = SourceTimebase(1, 1_000_000) // microseconds, matching PlateSession ticks
    private val source = ProjectSource(kind = kind, locator = locator, timebase = timebase)

    // Per-frame state: the model runs once per frame in the detector stage; the
    // cropper and the bitmap reference reuse it so inference is not duplicated.
    private var frameReadings: List<Reading> = emptyList()
    private var frameBitmap: Bitmap? = null

    private val detectPlates: (InputFrame) -> List<Detection> = { _ ->
        val bitmap = checkNotNull(frameBitmap) { "No active frame bitmap" }
        val readings = engine.predict(bitmap)
        frameReadings = readings
        readings.map { reading ->
            Detection(
                boundingBox = boxToBounds(reading.box, bitmap.width, bitmap.height),
                confidence = reading.confidence,
                vehicleClass = VehicleClass.OTHER,
            )
        }
    }

    private val detectAndCrop: PlateDetectorCropper = PlateDetectorCropper { _, vehicle ->
        val bitmap = checkNotNull(frameBitmap)
        val reading = frameReadings.firstOrNull {
            boxToBounds(it.box, bitmap.width, bitmap.height) == vehicle.detection.boundingBox
        } ?: return@PlateDetectorCropper emptyList()
        val crop = cropBitmap(bitmap, reading.box) ?: return@PlateDetectorCropper emptyList()
        listOf(
            PlateCrop(
                id = UUID.randomUUID(),
                bounds = boxToBounds(reading.box, bitmap.width, bitmap.height),
                image = ImageData(encodeJpeg(crop), crop.width, crop.height, "JPEG"),
            )
        )
    }

    private val recognize: PlateRecognizer = PlateRecognizer { crop ->
        val bitmap = BitmapFactory.decodeByteArray(crop.image.bytes, 0, crop.image.bytes.size)
            ?: return@PlateRecognizer null
        try {
            // The crop contains exactly one plate; Engine.predict returns plate
            // readings whose box is the plate location inside the crop.
            engine.predict(bitmap)
                .filter { it.box.label == 0 }
                .maxByOrNull { it.confidence }
                ?.let { reading ->
                    OcrResult(
                        rawText = reading.text,
                        normalizedText = null,
                        alternatives = emptyList(),
                        confidence = reading.confidence,
                    )
                }
        } finally {
            bitmap.recycle()
        }
    }

    private val pipeline: RecognitionPipeline = ModelBackedPipelineFactory(
        detectPlates = detectPlates,
        detectAndCrop = detectAndCrop,
        recognize = recognize,
        validator = ConfigurablePlateParser(),
    ).create(
        projectId = projectId,
        source = source,
        quality = QualityAssessor { QualitySignals() },
        tracker = OverlapPlateTracker(),
    )

    /**
     * Process one frame packet. Returns the number of plate observations newly
     * persisted this call. The borrowed [FramePacket.bitmap] must stay valid for
     * the duration; it is not retained after return.
     */
    suspend fun process(packet: FramePacket): Int {
        currentCoroutineContext().ensureActive()
        frameBitmap = packet.bitmap
        frameReadings = emptyList()
        try {
            val input = InputFrame(
                id = UUID.randomUUID(),
                projectId = projectId,
                source = source,
                timestamp = SourceTimestamp(
                    ticks = packetTimestampTicks(packet),
                    timebase = timebase,
                ),
                image = ImageData(
                    encodeJpeg(packet.bitmap),
                    packet.bitmap.width,
                    packet.bitmap.height,
                    "JPEG",
                ),
            )
            val snapshots = pipeline.process(input)
            var written = 0
            for (snapshot in snapshots) {
                currentCoroutineContext().ensureActive()
                written += persist(snapshot, packet)
            }
            return written
        } finally {
            frameBitmap = null
            frameReadings = emptyList()
        }
    }

    /**
     * Persist the pipeline's fused result for one track through [PlateSession].
     * The best plate evidence is fed back as a [Reading] so all existing Room
     * writes (track upsert, observation insert, evidence images, review status)
     * keep working unchanged.
     */
    private suspend fun persist(snapshot: TrackSnapshot, packet: FramePacket): Int {
        val chosen = snapshot.plates.firstOrNull {
            it.crop.id == snapshot.bestEvidence.plateCropId
        } ?: snapshot.plates.lastOrNull() ?: return 0
        val observation = chosen.observation ?: return 0
        val bounds = chosen.crop.bounds
        val hit = Hit(
            label = 0,
            score = observation.confidence.toFloat(),
            x = bounds.left + bounds.width / 2f,
            y = bounds.top + bounds.height / 2f,
            w = bounds.width.toFloat(),
            h = bounds.height.toFloat(),
        )
        val reading = Reading(
            box = hit,
            text = observation.rawOcrText,
            confidence = observation.confidence.toFloat(),
            valid = observation.normalizedOcrText != null,
        )
        session.record(db, store, packet.bitmap, packetTimestampTicks(packet), reading)
        return 1
    }

    /** Ticks in the session timebase (microseconds). */
    private fun packetTimestampTicks(packet: FramePacket): Long = packet.timestampMs * 1_000L

    override fun close() {
        engine.close()
        db.close()
    }

    private fun boxToBounds(box: Hit, width: Int, height: Int): BoundingBox =
        hitToBoundingBox(box, width, height)

    private fun cropBitmap(bitmap: Bitmap, box: Hit): Bitmap? {
        val bounds = boxToBounds(box, bitmap.width, bitmap.height)
        return try {
            Bitmap.createBitmap(bitmap, bounds.left, bounds.top, bounds.width, bounds.height)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun encodeJpeg(bitmap: Bitmap): ByteArray {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
        return stream.toByteArray()
    }
}

/** Convert a model [Hit] (center-x/y + w/h, float pixels) to integer [BoundingBox]. */
internal fun hitToBoundingBox(box: Hit, width: Int, height: Int): BoundingBox {
    val left = (box.x - box.w / 2).toInt().coerceIn(0, width - 1)
    val top = (box.y - box.h / 2).toInt().coerceIn(0, height - 1)
    val right = (box.x + box.w / 2).toInt().coerceIn(left + 1, width)
    val bottom = (box.y + box.h / 2).toInt().coerceIn(top + 1, height)
    return BoundingBox(left, top, right - left, bottom - top)
}
