package com.example.iranplatereader.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import com.example.iranplatereader.core.model.BoundingBox
import com.example.iranplatereader.core.model.ProjectSource
import com.example.iranplatereader.core.model.SourceKind
import com.example.iranplatereader.core.model.SourceTimebase
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Keep a single owner of frame association and evidence selection. The joint
 * detector already returns glyphs for each plate. Re-encoding each crop and
 * running the detector again can lose unreadable regions or attach an earlier
 * track winner to the current bitmap.
 */
internal class PipelineFrameProcessor(
    context: Context,
    private val kind: SourceKind,
    locator: String?,
    session: PlateSession,
) : java.io.Closeable {
    init { ProjectSource(kind = kind, locator = locator, timebase = SourceTimebase(1, 1_000_000)) }

    private val app = context.applicationContext
    private val engine = lazy { PlateProcessor(app, session) }
    private fun releaseIfOpen() {
        if (engine.isInitialized()) engine.value.close()
    }
    private var processing = false
    private var closed = false

    suspend fun process(packet: FramePacket): Int {
        currentCoroutineContext().ensureActive()
        val ticks = packetTicks(kind, packet.timestampDomain, packet.timestampMs, packet.videoCheckpoint)
        synchronized(this) {
            check(!closed && !processing)
            processing = true
        }
        try {
            return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val processor = engine.value
                if (!processor.due(ticks)) return@withContext 0
                withOrientedFrame(packet) { bitmap ->
                    processor.process(bitmap, ticks)
                    processor.observationsInFrame
                }
            }
        } finally {
            val release = synchronized(this) {
                processing = false
                closed
            }
            if (release) releaseIfOpen()
        }
    }

    override fun close() {
        val release = synchronized(this) {
            if (closed) return
            closed = true
            !processing
        }
        if (release) releaseIfOpen()
    }
}

internal fun packetTicks(
    kind: SourceKind,
    domain: FrameTimestampDomain,
    timestampMs: Long,
    checkpoint: DecodeCheckpoint?,
): Long {
    require((kind == SourceKind.VIDEO_FILE) == (domain == FrameTimestampDomain.VIDEO_PRESENTATION))
    if (checkpoint != null) {
        require(kind == SourceKind.VIDEO_FILE && checkpoint.presentationTimeUs / 1_000 == timestampMs)
        return checkpoint.presentationTimeUs
    }
    return Math.multiplyExact(timestampMs, 1_000L)
}

internal suspend fun <T> withOrientedFrame(packet: FramePacket, process: suspend (Bitmap) -> T): T {
    val source = packet.bitmap
    if (packet.rotationDegrees == 0) return process(source)
    val matrix = Matrix().apply { postRotate(packet.rotationDegrees.toFloat()) }
    val oriented = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    try {
        return process(oriented)
    } finally {
        if (oriented !== source) oriented.recycle()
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
