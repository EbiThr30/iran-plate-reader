package com.example.iranplatereader.core.media

import com.example.iranplatereader.core.common.DomainResult
import com.example.iranplatereader.core.model.SourceMetadata
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceTimestamp
import java.nio.ByteBuffer
import java.math.BigInteger

data class MediaSource(val locator: String) {
    init {
        require(locator.isNotBlank()) { "Media source locator must not be blank" }
    }

    override fun toString(): String = "MediaSource(locator=<redacted>)"
}

data class VideoMetadata(
    val duration: SourceTimestamp?,
    val timebase: SourceTimebase,
    val width: Int,
    val height: Int,
    val sourceMetadata: SourceMetadata = SourceMetadata(),
) {
    init {
        require(duration == null || duration.timebase == timebase) {
            "Duration must use the video's source timebase"
        }
        require(width > 0 && height > 0) { "Video dimensions must be positive" }
    }
}

enum class MediaFailureKind {
    SOURCE_UNAVAILABLE,
    CORRUPT_MEDIA,
    UNSUPPORTED_VIDEO,
    INVALID_TIMESTAMP_ORDER,
}

data class MediaFailure(
    val kind: MediaFailureKind,
)

fun interface VideoMetadataExtractor {
    fun extract(source: MediaSource): DomainResult<VideoMetadata, MediaFailure>
}

fun interface VideoFrameDecoder {
    fun open(source: MediaSource): DomainResult<DecodedFrameStream, MediaFailure>
}

/**
 * A single decoded frame. Its buffer is owned by the frame and is valid until [close].
 */
interface DecodedVideoFrame : AutoCloseable {
    val timestamp: SourceTimestamp
    val width: Int
    val height: Int
    val pixels: ByteBuffer
}

/**
 * Incremental frame source. Each successful call yields only the next frame; null means EOS.
 * Implementations must not retain or buffer the complete video.
 */
interface DecodedFrameStream : AutoCloseable {
    fun nextFrame(): DomainResult<DecodedVideoFrame?, MediaFailure>
}

/**
 * Enforces nondecreasing presentation timestamps without buffering frame data.
 */
class MonotonicFrameStream(
    private val source: DecodedFrameStream,
) : DecodedFrameStream {
    private var previousTimestamp: SourceTimestamp? = null
    private var failure: MediaFailure? = null
    private var closed = false

    override fun nextFrame(): DomainResult<DecodedVideoFrame?, MediaFailure> {
        if (closed) return DomainResult.Success(null)
        failure?.let { return DomainResult.Failure(it) }

        return when (val next = source.nextFrame()) {
            is DomainResult.Failure -> next
            is DomainResult.Success -> {
                val frame = next.value ?: return next
                val previous = previousTimestamp
                if (previous != null && compareSourceTime(frame.timestamp, previous) < 0) {
                    frame.close()
                    val invalidOrder = MediaFailure(MediaFailureKind.INVALID_TIMESTAMP_ORDER)
                    failure = invalidOrder
                    DomainResult.Failure(invalidOrder)
                } else {
                    previousTimestamp = frame.timestamp
                    next
                }
            }
        }
    }

    override fun close() {
        if (!closed) {
            closed = true
            source.close()
        }
    }
}

private fun compareSourceTime(left: SourceTimestamp, right: SourceTimestamp): Int {
    val leftNumerator = BigInteger.valueOf(left.ticks)
        .multiply(BigInteger.valueOf(left.timebase.secondsPerTickNumerator))
        .multiply(BigInteger.valueOf(right.timebase.secondsPerTickDenominator))
    val rightNumerator = BigInteger.valueOf(right.ticks)
        .multiply(BigInteger.valueOf(right.timebase.secondsPerTickNumerator))
        .multiply(BigInteger.valueOf(left.timebase.secondsPerTickDenominator))
    return leftNumerator.compareTo(rightNumerator)
}
