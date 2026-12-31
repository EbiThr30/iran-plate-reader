package com.example.iranplatereader.app.media

import android.graphics.Bitmap
import java.io.Closeable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext

enum class FrameTimestampDomain {
    VIDEO_PRESENTATION,
    CAMERA_SENSOR,
}

/**
 * Pixels are unrotated. Apply [rotationDegrees] exactly once when displaying or processing them.
 * The bitmap is borrowed and valid only until the frame callback returns.
 * Persist [videoCheckpoint] together with the source ID for an exact video resume position.
 */
data class FramePacket(
    val index: Long,
    val timestampMs: Long,
    val bitmap: Bitmap,
    val rotationDegrees: Int,
    val sourceId: String,
    val timestampDomain: FrameTimestampDomain,
    val videoCheckpoint: DecodeCheckpoint? = null,
)

/**
 * Single-use, sequential frame stream. Callbacks run off the UI thread and must not retain
 * the borrowed bitmap. Video timestamps are presentation times; camera timestamps use the
 * camera sensor's unspecified clock and must not be compared to video or wall-clock time.
 * Closing cancels collection; the caller must still unbind any CameraX use case it bound.
 * The caller supplies an opaque, nonblank ID, persists it for resumed video, and ensures it
 * is never reused for a different source. Do not use a URI or other identifying information.
 */
interface FrameSource : Closeable {
    val sourceId: String
    suspend fun collect(onFrame: suspend (FramePacket) -> Unit)
}

abstract class SingleUseFrameSource(final override val sourceId: String) : FrameSource {
    init {
        require(sourceId.isNotBlank()) { "A nonblank opaque source ID is required" }
    }

    private val lock = Any()
    private var started = false
    private var closed = false
    private var activeJob: Job? = null

    final override suspend fun collect(onFrame: suspend (FramePacket) -> Unit) {
        withContext(Dispatchers.IO) {
            val job = currentCoroutineContext()[Job]!!
            synchronized(lock) {
                check(!closed && !started) { "Frame source is closed or already used" }
                started = true
                activeJob = job
            }
            try {
                stream(onFrame)
            } finally {
                synchronized(lock) { activeJob = null }
            }
        }
    }

    protected abstract suspend fun stream(onFrame: suspend (FramePacket) -> Unit)

    final override fun close() {
        val job = synchronized(lock) {
            if (closed) return
            closed = true
            activeJob
        }
        job?.cancel(CancellationException("Frame source closed"))
        release()
    }

    protected open fun release() = Unit
}
