package com.example.iranplatereader.app.media

import android.content.Context
import android.media.Image
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.SystemClock
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException

data class DecodeSummary(val frameCount: Long, val lastCheckpoint: DecodeCheckpoint?)

class VideoFrameDecoder(private val context: Context) {
    /**
     * Decodes on the caller's dispatcher. The image is valid only during [onFrame].
     * Resume replays from the beginning and skips through the checkpoint frame.
     * The caller must bind the checkpoint to the identity of the source file.
     */
    suspend fun decode(
        uri: Uri,
        resumeAfter: DecodeCheckpoint? = null,
        onFrame: suspend (Image, DecodeCheckpoint) -> Unit,
    ): DecodeSummary = decodeFrames(uri, resumeAfter, false, onFrame)

    /** Metadata alone can describe a broken or unsupported stream. Release codec and image before returning. */
    internal suspend fun verifyFirstFrame(uri: Uri) {
        if (decodeFrames(uri, null, true) { _, _ -> }.frameCount == 0L) throw IOException("Empty video")
    }

    private suspend fun decodeFrames(
        uri: Uri,
        resumeAfter: DecodeCheckpoint?,
        firstOnly: Boolean,
        onFrame: suspend (Image, DecodeCheckpoint) -> Unit,
    ): DecodeSummary {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var started = false
        try {
            extractor.setDataSource(context.applicationContext, uri, null)
            val videoTrack = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: throw IOException("No video track found")
            val format = extractor.getTrackFormat(videoTrack)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: throw IOException("Video format has no MIME type")
            extractor.selectTrack(videoTrack)
            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()
            started = true
            val info = MediaCodec.BufferInfo()
            var inputEnded = false
            var outputEnded = false
            var frameCount = 0L
            val resumeTracker = FrameResumeTracker(resumeAfter)
            val progressGuard = DecodeProgressGuard(STALL_TIMEOUT_MS, SystemClock.elapsedRealtime())
            var lastCheckpoint: DecodeCheckpoint? = null
            while (!outputEnded) {
                currentCoroutineContext().ensureActive()
                var progressed = false
                if (!inputEnded) {
                    val inputIndex = decoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inputIndex >= 0) {
                        progressed = true
                        val buffer = decoder.getInputBuffer(inputIndex)
                            ?: throw IOException("Decoder did not provide an input buffer")
                        buffer.clear()
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputEnded = true
                        } else {
                            if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_ENCRYPTED != 0) {
                                throw IOException("Encrypted video is not supported")
                            }
                            val timestamp = extractor.sampleTime
                            if (timestamp == -1L) throw IOException("Video sample has no presentation timestamp")
                            decoder.queueInputBuffer(inputIndex, 0, size, timestamp, 0)
                            extractor.advance()
                        }
                    }
                }
                val outputIndex = decoder.dequeueOutputBuffer(info, TIMEOUT_US)
                when (decoderOutput(outputIndex)) {
                    DecoderOutput.FORMAT_CHANGED -> progressed = true
                    DecoderOutput.RETRY -> Unit
                    DecoderOutput.BUFFER -> {
                        progressed = true
                        try {
                            val isFrame = info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0
                            if (isFrame) {
                                val checkpoint = resumeTracker.next(info.presentationTimeUs)
                                if (checkpoint != null) {
                                    val image = decoder.getOutputImage(outputIndex)
                                        ?: throw IOException("Decoder cannot expose image frames")
                                    image.use { onFrame(it, checkpoint) }
                                    frameCount += 1
                                    lastCheckpoint = checkpoint
                                }
                            }
                            outputEnded = (firstOnly && frameCount > 0) || info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        } finally {
                            decoder.releaseOutputBuffer(outputIndex, false)
                        }
                    }
                }
                progressGuard.check(SystemClock.elapsedRealtime(), progressed)
            }
            resumeTracker.finish()
            return DecodeSummary(frameCount, lastCheckpoint)
        } finally {
            try {
                if (started) codec?.stop()
            } finally {
                try {
                    codec?.release()
                } finally {
                    extractor.release()
                }
            }
        }
    }

    private companion object {
        const val TIMEOUT_US = 10_000L
        const val STALL_TIMEOUT_MS = 30_000L
    }
}


internal enum class DecoderOutput { FORMAT_CHANGED, BUFFER, RETRY }

internal fun decoderOutput(index: Int): DecoderOutput = when {
    index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> DecoderOutput.FORMAT_CHANGED
    index >= 0 -> DecoderOutput.BUFFER
    else -> DecoderOutput.RETRY
}
