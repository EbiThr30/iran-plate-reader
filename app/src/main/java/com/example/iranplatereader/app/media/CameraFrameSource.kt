package com.example.iranplatereader.app.media

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking

/**
 * Bind [analysis] with the caller's lifecycle and unbind it on teardown. Start collection before
 * binding. CameraX keeps only its latest pending image; there is no unbounded application queue.
 */
class CameraFrameSource(sourceId: String) : SingleUseFrameSource(sourceId) {
    val analysis: ImageAnalysis = ImageAnalysis.Builder()
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
        .build()
    private val executor = Executors.newSingleThreadExecutor()
    private val nextIndex = AtomicLong()
    private val lock = Any()
    private var closed = false
    private var activeFrames: Channel<FramePacket>? = null

    override suspend fun stream(onFrame: suspend (FramePacket) -> Unit) {
        val frames = Channel<FramePacket>(Channel.RENDEZVOUS, onUndeliveredElement = { it.bitmap.recycle() })
        try {
            synchronized(lock) {
                if (closed) throw CancellationException("Frame source closed")
                activeFrames = frames
                analysis.setAnalyzer(executor) { image ->
                    try {
                        runBlocking {
                            frames.send(createFramePacket(image))
                        }
                    } catch (_: CancellationException) {
                        // Closing the stream also releases any undelivered bitmap.
                    } catch (error: Exception) {
                        frames.close(error)
                    } finally {
                        image.close()
                    }
                }
            }
            for (frame in frames) {
                try {
                    onFrame(frame)
                } finally {
                    frame.bitmap.recycle()
                }
            }
        } finally {
            frames.cancel()
            synchronized(lock) {
                activeFrames = null
                analysis.clearAnalyzer()
            }
        }
    }

    internal suspend fun createFramePacket(image: ImageProxy): FramePacket {
        val bitmap = frameBitmap(
            image.format, image.cropRect,
            image.planes.map { FramePlane(it.buffer, it.rowStride, it.pixelStride) },
        )
        return try {
            FramePacket(
                nextIndex.getAndIncrement(), image.imageInfo.timestamp / 1_000_000,
                bitmap, image.imageInfo.rotationDegrees, sourceId, FrameTimestampDomain.CAMERA_SENSOR,
            )
        } catch (error: Exception) {
            bitmap.recycle()
            throw error
        }
    }

    override fun release() {
        synchronized(lock) {
            closed = true
            activeFrames?.cancel()
            analysis.clearAnalyzer()
            executor.shutdown()
        }
    }
}
