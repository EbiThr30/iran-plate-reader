package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.room.withTransaction
import com.example.iranplatereader.core.database.*
import com.example.iranplatereader.core.model.SourceKind
import com.example.iranplatereader.core.model.NormalizedEvidenceBox
import java.io.Closeable
import java.time.Instant
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.*
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/** One serial session per input. Match by recent geometry, never just text. */
internal class PlateSession(private val kind: SourceKind, private val locator: String? = null,
    private val project: String = UUID.randomUUID().toString(),
    // Keep retries reproducible across a durable checkpoint, including partially committed frames.
    internal val detailRetryEnabled: Boolean = true,
    internal val visualMotionEnabled: Boolean = true,
) {
    internal val groupId: String get() = project
    private val now = Instant.now()
    private class Active(
        val id: String, val result: String, var last: Long, var best: Reading, var box: Hit,
        var bestQuality: Double,
    ) {
        val votes = FrameVote().apply { add(best, bestQuality) }
        var previousBox: Hit? = null
        var previousTicks = 0L

        fun advance(ticks: Long, region: Hit) {
            previousBox = box
            previousTicks = last
            box = region
            last = ticks
        }

        // Bound extrapolation to two observed steps. Keep the existing IoU
        // gate and require agreement of complete readings for a motion-only link.
        fun matches(reading: Reading, ticks: Long): Boolean {
            if (ticks <= last) return false
            if (box.overlaps(reading.box)) return true
            val earlier = previousBox ?: return false
            if (!best.valid || !reading.valid || reading.text != best.text) return false
            val steps = (ticks - last).toDouble() / (last - previousTicks)
            if (steps !in 0.0..2.0) return false
            val predicted = box.copy(
                x = box.x + (box.x - earlier.x) * steps.toFloat(),
                y = box.y + (box.y - earlier.y) * steps.toFloat(),
            )
            return predicted.overlaps(reading.box)
        }
    }
    private val active = mutableListOf<Active>()
    // Never estimate motion on live camera or on restored legacy checkpoints.
    private val visualMotion = if (kind == SourceKind.VIDEO_FILE && visualMotionEnabled) VideoMotionAid() else null
    private var visualPixels: IntArray? = null
    var count = 0
        private set

    var lastSampleUs: Long? = null
        private set

    // Persist only active associations. The selected text stays in Room.
    fun snapshot(options: VideoProcessingOptions): String {
        require(kind == SourceKind.VIDEO_FILE)
        fun Hit.coordinates() = JSONArray(listOf(x, y, w, h))
        val rows = JSONArray()
        for (a in active) rows.put(JSONObject().put("track", a.id).put("result", a.result)
            .put("last", a.last).put("box", a.box.coordinates()).put("quality", a.bestQuality)
            .put("prior", a.previousBox?.coordinates()).put("priorTime", a.previousTicks))
        return JSONObject().put("version", 1).put("digest", LocalModel.DIGEST)
            .put("sampling", options.sampling.name).put("resolution", options.evidenceResolution.name)
            .put("detailRetry", detailRetryEnabled).put("visualMotion", visualMotionEnabled).put("project", project).put("lastSample", lastSampleUs).put("active", rows).toString()
    }

    companion object {
        suspend fun restoreVideo(db: PlateReaderDatabase, locator: String, snapshot: String):
            Pair<PlateSession, VideoProcessingOptions> {
            val data = JSONObject(snapshot)
            require(data.getInt("version") == 1 && data.getString("digest") == LocalModel.DIGEST)
            val options = VideoProcessingOptions(VideoSampling.valueOf(data.getString("sampling")),
                EvidenceResolution.valueOf(data.getString("resolution")))
            val id = UUID.fromString(data.getString("project")).toString()
            // Older snapshots were recorded using only the 640 raster. Preserve that
            // policy for their entire resumed scan rather than changing replayed OCR.
            val session = PlateSession(SourceKind.VIDEO_FILE, locator, id,
                detailRetryEnabled = data.optBoolean("detailRetry", false),
                visualMotionEnabled = data.optBoolean("visualMotion", false))
            fun JSONArray.hit() = Hit(0, 1f, getDouble(0).toFloat(), getDouble(1).toFloat(),
                getDouble(2).toFloat(), getDouble(3).toFloat())
            db.withTransaction {
                session.count = db.vehicleTrackDao().countByProject(id)
                if (session.count > 0) {
                    val owner = requireNotNull(db.projectDao().findById(id))
                    require(owner.sourceKind == SourceKind.VIDEO_FILE.name && owner.sourceLocator == locator)
                }
                if (data.has("lastSample")) session.lastSampleUs = data.getLong("lastSample")
                val rows = data.getJSONArray("active")
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    val track = requireNotNull(db.vehicleTrackDao().findById(row.getString("track")))
                    require(track.projectId == id)
                    val result = requireNotNull(db.vehicleResultDao().findById(row.getString("result")))
                    require(result.trackId == track.id)
                    val box = row.getJSONArray("box").hit()
                    val best = Reading(box, result.originalOcrText.orEmpty(), result.confidence?.toFloat() ?: 0f,
                        result.normalizedOcrText != null)
                    session.active += Active(track.id, result.id, row.getLong("last"), best, box,
                        row.getDouble("quality")).apply {
                        previousBox = row.optJSONArray("prior")?.hit()
                        previousTicks = row.getLong("priorTime")
                    }
                }
            }
            return session to options
        }
    }

    suspend fun record(
        db: PlateReaderDatabase,
        store: EvidenceStore,
        bitmap: Bitmap,
        ticks: Long,
        reading: Reading,
        evidenceSource: (() -> Bitmap)? = null,
    ) {
        recordFrame(db, store, bitmap, ticks, listOf(reading), evidenceSource)
    }

    /**
     * Match the whole frame against a snapshot of the prior groups. A detector
     * iteration order must never choose one of several plausible associations.
     * These are plate-region groups, not independently detected vehicles.
     */
    suspend fun recordFrame(
        db: PlateReaderDatabase,
        store: EvidenceStore,
        bitmap: Bitmap,
        ticks: Long,
        readings: List<Reading>,
        evidenceSource: (() -> Bitmap)? = null,
        frameIndex: Long? = null,
    ) {
        active.removeAll { ticks < it.last || ticks - it.last > 1_500_000L }
        // Sample only the first-pass bitmap; no model calls or storage writes for motion.
        val motionFrame = if (visualMotion != null && active.size <= 4 && readings.size <= 4 &&
            (active.isNotEmpty() || readings.isNotEmpty()) && bitmap.width <= MODEL_PREVIEW_SIDE &&
            bitmap.height <= MODEL_PREVIEW_SIDE) {
            val size = bitmap.width * bitmap.height
            val pixels = visualPixels?.takeIf { it.size == size } ?: IntArray(size).also { visualPixels = it }
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            MotionFrame.fromArgb(bitmap.width, bitmap.height, pixels)
        } else null
        val motionPredictions = if (motionFrame != null) {
            checkNotNull(visualMotion).advance(motionFrame, ticks, active.map { it.id }.toSet())
        } else {
            visualMotion?.reset()
            emptyMap()
        }
        val candidates = readings.map { reading ->
            active.filter { candidate -> candidate.matches(reading, ticks) ||
                (ticks > candidate.last && motionPredictions[candidate.id]?.overlaps(reading.box) == true) }
        }
        // Require a geometrically unique match in both directions, even when
        // text would filter out a competing group. OCR is not vehicle identity.
        val usage = mutableMapOf<Active, Int>()
        candidates.forEach { groups ->
            groups.forEach { group -> usage[group] = (usage[group] ?: 0) + 1 }
        }
        val matches = candidates.mapIndexed { index, groups ->
            val group = groups.singleOrNull()
            val reading = readings[index]
            group?.takeIf { candidate ->
                usage[candidate] == 1 &&
                    (!reading.valid || !candidate.best.valid || candidate.best.text == reading.text)
            }
        }
        // A competing or text-conflicting old track has lost its association.
        // Leaving it active lets the stale region compete with the newly split
        // group on every following frame, producing a fresh review record each
        // time. Retire only tracks that were actually considered and rejected;
        // genuinely unseen tracks keep the short missing-detection gap.
        val retained = matches.filterNotNull().toSet()
        active.removeAll { it in usage && it !in retained }
        readings.forEachIndexed { index, reading ->
            currentCoroutineContext().ensureActive()
            // Recover a commit made after the last durable checkpoint, including a partial frame.
            val key = frameIndex?.let {
                UUID.nameUUIDFromBytes("$project/$it/$index".toByteArray()).toString()
            }
            val saved = key?.let { db.plateObservationDao().findById(it) }
            if (saved != null) {
                val track = requireNotNull(db.vehicleTrackDao().findById(saved.trackId))
                require(track.projectId == project && saved.timestampTicks == ticks && saved.rawOcrText == reading.text)
                val result = db.vehicleResultDao().getByTrack(track.id).single()
                val prior = active.singleOrNull { it.id == track.id }
                if (prior == null) {
                    active += Active(track.id, result.id, ticks, reading, reading.box, reading.qualityOnInput(bitmap))
                } else if (prior.last < ticks) {
                    prior.advance(ticks, reading.box)
                    if (result.selectedObservationId == saved.id) {
                        prior.best = reading
                        prior.bestQuality = reading.qualityOnInput(bitmap)
                    }
                }
            } else {
                recordOne(db, store, bitmap, ticks, reading, matches[index], evidenceSource, key)
            }
        }
        if (motionFrame != null) {
            checkNotNull(visualMotion).observed(motionFrame, ticks, active.map { it.id }.toSet(),
                active.filter { it.last == ticks }.associate { it.id to it.box })
        }
        lastSampleUs = ticks
    }

    private suspend fun recordOne(
        db: PlateReaderDatabase,
        store: EvidenceStore,
        bitmap: Bitmap,
        ticks: Long,
        reading: Reading,
        previous: Active?,
        evidenceSource: (() -> Bitmap)?,
        replayKey: String?,
    ) {
        val b = reading.box
        val track = previous?.id ?: UUID.randomUUID().toString()
        val result = previous?.result ?: UUID.randomUUID().toString()
        val observation = replayKey ?: UUID.randomUUID().toString()
        val status = "needs_review"
        val score = reading.confidence.toDouble()
        val text = reading.text
        suspend fun append() {
            val old = db.vehicleTrackDao().findById(track)
            db.vehicleTrackDao().upsert(VehicleTrackEntity(track,project,old?.firstSeenTicks ?: ticks,
                ticks,1,1_000_000,(old?.observationCount ?: 0) + 1))
            db.plateObservationDao().upsert(PlateObservationEntity(observation,track,ticks,
                1,1_000_000,text,text.takeIf { reading.valid },score,status))
        }
        // A selected result may be from an older app version or have a damaged archive.
        // Do not lose its only trustworthy pair reference by overwriting it. The new
        // observation will still receive its own archive; never guess the old association.
        suspend fun incumbentHasIntactArchive(): Boolean {
            val incumbent = db.vehicleResultDao().findById(result) ?: return false
            if (incumbent.trackId != track) return false
            val selected = incumbent.selectedObservationId?.let { db.plateObservationDao().findById(it) } ?: return false
            if (selected.trackId != track) return false
            val pair = store.archivedPair(selected.id, track, selected.timestampTicks) ?: return false
            return pair.first.toString() == incumbent.frameImageId && pair.second.toString() == incumbent.cropImageId
        }
        val quality = reading.qualityOnInput(bitmap)
        // A non-winning frame still owns a pair at inference resolution. Only render the
        // expensive high-resolution source if the observation may replace the selected result.
        val contender = previous == null || (reading.isPreferredEvidence(previous.best, quality, previous.bestQuality) &&
            db.plateEntryDao().getByVehicleResult(result).all { it.reviewStatus == "needs_review" && it.manualPlateText == null })
        val votes = previous?.votes
        votes?.add(reading, quality)
        val combined = votes?.confidence(if (contender) text else requireNotNull(previous).best.text)
        val source = if (contender && kind == SourceKind.VIDEO_FILE) evidenceSource?.invoke() ?: bitmap else bitmap
        val bounds = scaledEvidenceBounds(b, bitmap.width, bitmap.height, source.width, source.height)
        val normalized = bounds.normalized(source.width, source.height)
        val crop = Bitmap.createBitmap(source, bounds.left, bounds.top, bounds.width, bounds.height)
        try {
            val evidenceFrame = markedEvidenceFrame(source, bounds)
            try {
                val name = (if (kind == SourceKind.VIDEO_FILE) "ویدئو " else "دوربین ") + now
                // Complete the paired files and DB transaction together even if the UI leaves.
                withContext(NonCancellable + Dispatchers.IO) {
                    store.withPendingPair(db, observation, track, ticks) { reservation ->
                        val frameId = store.save(evidenceFrame, reservation.frame)
                        try {
                            val cropId = store.save(crop, reservation.crop)
                            var archived = false
                            try {
                                store.archivePair(observation, track, ticks, frameId, cropId)
                                archived = true
                                var frozen = false
                                db.withTransaction {
                                    if (!contender || previous != null && (db.plateEntryDao().getByVehicleResult(result)
                                            .any { it.reviewStatus != "needs_review" || it.manualPlateText != null } ||
                                            !incumbentHasIntactArchive())) {
                                        append()
                                        if (!contender && combined != null &&
                                            db.plateEntryDao().getByVehicleResult(result).all {
                                                it.reviewStatus == "needs_review" && it.manualPlateText == null
                                            }) {
                                            val old = db.vehicleResultDao().getByTrack(track).single()
                                            if (old.status == "needs_review" && old.plateText == previous?.best?.text)
                                                db.vehicleResultDao().upsert(old.copy(confidence = combined))
                                        }
                                        frozen = true
                                        return@withTransaction
                                    }
                                    if (count == 0) {
                                        db.projectDao().insert(ProjectEntity(project,name,now.epochSecond,now.nano,
                                            kind.name,locator,1,1_000_000))
                                        db.batchDao().upsert(BatchEntity(project,name,project,now.epochSecond,now.nano))
                                    }
                                    append()
                                    db.vehicleResultDao().upsert(VehicleResultEntity(result,track,observation,
                                        text,text.takeIf { reading.valid },text.takeIf { reading.valid },combined ?: score,status,null,null,
                                        frameImageId=frameId.toString(),cropImageId=cropId.toString(),
                                        bboxX1=normalized.x1,bboxY1=normalized.y1,
                                        bboxX2=normalized.x2,bboxY2=normalized.y2))
                                    if (previous == null) db.plateEntryDao().upsert(PlateEntryEntity(UUID.randomUUID().toString(),project,track,result))
                                }
                                if (frozen) {
                                    // Keep both the selected pair and this independent observation.
                                    previous!!.advance(ticks, b)
                                    return@withPendingPair
                                }
                            } catch (e: Exception) {
                                if (archived) store.forgetPair(observation)
                                store.delete(cropId)
                                throw e
                            }
                        } catch (e: Exception) {
                            store.delete(frameId)
                            throw e
                        }
                        if (previous == null) {
                            active += Active(track,result,ticks,reading,b,quality)
                            count++
                        } else {
                            previous.best = reading
                            previous.bestQuality = quality
                            previous.advance(ticks, b)
                        }
                    }
                }
            } finally {
                if (evidenceFrame !== source) evidenceFrame.recycle()
            }
        } finally {
            if (crop !== source) crop.recycle()
        }
    }
}

internal class PlateProcessor(
    context: Context,
    private val session: PlateSession,
    private val sampleIntervalUs: Long = VideoSampling.STANDARD.intervalUs,
) : Closeable {
    private val store = EvidenceStore(context)
    private val db = PlateReaderDatabase.create(context.applicationContext)
    private val model = try {
        LocalModel.open(context)
    } catch (failure: Throwable) {
        try {
            db.close()
        } catch (closeFailure: Throwable) {
            failure.addSuppressed(closeFailure)
        }
        throw failure
    }
    private var last: Long? = session.lastSampleUs
    var observationsInFrame = 0
        private set
    fun due(timeUs: Long) = videoSampleDue(last, timeUs, sampleIntervalUs)
    suspend fun process(
        bitmap: Bitmap, timeUs: Long, frameIndex: Long? = null,
        retryDetailScale: Float = 1f, detailEvidence: Boolean = false,
        renderDetail: (() -> Bitmap)? = null,
    ): Int {
        last = timeUs
        val sourceScale = if (session.detailRetryEnabled) retryDetailScale else 1f
        FrameDetail(bitmap, sourceScale, renderDetail, Bitmap::recycle).use { detail ->
            val readings = model.predict(bitmap, keepUnreadable = true, detail = detail)
            // STANDARD evidence must remain 640 even when OCR requires a detail render.
            val evidenceSource = { detail.forEvidence(detailEvidence) }
            session.recordFrame(db, store, bitmap, timeUs, readings, evidenceSource, frameIndex)
            observationsInFrame = readings.size
            return session.count
        }
    }
    override fun close() {
        try { model.close() } finally { db.close() }
    }
}


/** Plate-box confidence alone must not replace a more informative OCR observation. */
internal fun Reading.hasBetterEvidenceThan(other: Reading): Boolean {
    fun rank(reading: Reading): Int = when {
        reading.text.isBlank() -> 0
        reading.valid -> 2
        else -> 1
    }
    val candidate = rank(this)
    val incumbent = rank(other)
    return candidate > incumbent || (candidate == incumbent && confidence > other.confidence)
}

internal data class EvidenceBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top

    fun normalized(frameWidth: Int, frameHeight: Int): NormalizedEvidenceBox {
        require(frameWidth > 0 && frameHeight > 0)
        return NormalizedEvidenceBox(left.toDouble() / frameWidth, top.toDouble() / frameHeight,
            right.toDouble() / frameWidth, bottom.toDouble() / frameHeight)
    }
}

internal fun scaledEvidenceBounds(
    box: Hit,
    inputWidth: Int,
    inputHeight: Int,
    outputWidth: Int,
    outputHeight: Int,
): EvidenceBounds {
    require(inputWidth > 0 && inputHeight > 0 && outputWidth > 0 && outputHeight > 0)
    val sx = outputWidth.toDouble() / inputWidth
    val sy = outputHeight.toDouble() / inputHeight
    val left = floor((box.x - box.w / 2.0) * sx).toInt().coerceIn(0, outputWidth - 1)
    val top = floor((box.y - box.h / 2.0) * sy).toInt().coerceIn(0, outputHeight - 1)
    val right = ceil((box.x + box.w / 2.0) * sx).toInt().coerceIn(left + 1, outputWidth)
    val bottom = ceil((box.y + box.h / 2.0) * sy).toInt().coerceIn(top + 1, outputHeight)
    return EvidenceBounds(left, top, right, bottom)
}

/** The outlined scene is a derivative; the source and plate crop are never drawn on. */
internal fun markedEvidenceFrame(source: Bitmap, bounds: EvidenceBounds): Bitmap {
    val marked = checkNotNull(source.copy(Bitmap.Config.ARGB_8888, true))
    try {
        val canvas = Canvas(marked)
        val line = max(2f, max(marked.width, marked.height) / 320f)
        val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        fun outline(color: Int, width: Float) {
            pen.color = color
            pen.strokeWidth = width
            canvas.drawRect(bounds.left.toFloat(), bounds.top.toFloat(),
                bounds.right.toFloat(), bounds.bottom.toFloat(), pen)
        }
        outline(Color.BLACK, line * 2f)
        outline(Color.rgb(0, 230, 118), line)
        return marked
    } catch (failure: Throwable) {
        marked.recycle()
        throw failure
    }
}
