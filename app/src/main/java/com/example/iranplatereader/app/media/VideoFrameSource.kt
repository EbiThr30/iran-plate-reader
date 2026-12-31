package com.example.iranplatereader.app.media

import android.content.Context
import android.net.Uri

/**
 * Replays from the start when a checkpoint is provided. The caller must persist the opaque
 * source ID and verify that the file is unchanged before resuming; neither is derived here.
 */
class VideoFrameSource(
    context: Context,
    private val uri: Uri,
    sourceId: String,
    private val resumeAfter: DecodeCheckpoint? = null,
) : SingleUseFrameSource(sourceId) {
    private val appContext = context.applicationContext

    override suspend fun stream(onFrame: suspend (FramePacket) -> Unit) {
        val metadata = VideoMetadataReader(appContext).read(uri)
        VideoFrameDecoder(appContext).decode(uri, resumeAfter) { image, checkpoint ->
            val bitmap = frameBitmap(
                image.format, image.cropRect,
                image.planes.map { FramePlane(it.buffer, it.rowStride, it.pixelStride) },
            )
            try {
                onFrame(FramePacket(
                    checkpoint.frameIndex, checkpoint.presentationTimeUs / 1_000,
                    bitmap, metadata.rotationDegrees, sourceId, FrameTimestampDomain.VIDEO_PRESENTATION,
                    checkpoint,
                ))
            } finally {
                bitmap.recycle()
            }
        }
    }
}
