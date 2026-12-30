package com.example.iranplatereader.core.media

import com.example.iranplatereader.core.common.DomainResult
import com.example.iranplatereader.core.model.SourceTimebase
import com.example.iranplatereader.core.model.SourceTimestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer

class VideoMediaTest {
    @Test
    fun `stream preserves ticks and timebase while enforcing ordered frames incrementally`() {
        val timebase = SourceTimebase(1001, 90_000)
        val frames = listOf(
            TestFrame(SourceTimestamp(90_000, timebase)),
            TestFrame(SourceTimestamp(180_000, timebase)),
            TestFrame(SourceTimestamp(270_000, timebase)),
        )
        val input = TestStream(frames)
        val stream = MonotonicFrameStream(input)

        frames.forEach { expected ->
            val result = stream.nextFrame() as DomainResult.Success<DecodedVideoFrame?>
            assertEquals(expected.timestamp, result.value?.timestamp)
            assertFalse(input.closed)
        }
        assertEquals(
            null,
            (stream.nextFrame() as DomainResult.Success<DecodedVideoFrame?>).value,
        )
        assertTrue(input.closed.not())
        stream.close()
        assertTrue(input.closed)
    }

    @Test
    fun `cross-timebase timestamps compare by exact elapsed source time`() {
        val early = TestFrame(SourceTimestamp(30_000, SourceTimebase(1, 30_000)))
        val later = TestFrame(SourceTimestamp(1_001, SourceTimebase(1, 1_000)))
        val stream = MonotonicFrameStream(TestStream(listOf(early, later)))

        assertEquals(
            early,
            (stream.nextFrame() as DomainResult.Success<DecodedVideoFrame?>).value,
        )
        assertEquals(
            later,
            (stream.nextFrame() as DomainResult.Success<DecodedVideoFrame?>).value,
        )
    }

    @Test
    fun `out of order PTS fails and closes the offending frame`() {
        val valid = TestFrame(SourceTimestamp(20, SourceTimebase(1, 1_000)))
        val invalid = TestFrame(SourceTimestamp(19, SourceTimebase(1, 1_000)))
        val stream = MonotonicFrameStream(TestStream(listOf(valid, invalid)))

        assertEquals(
            valid,
            (stream.nextFrame() as DomainResult.Success<DecodedVideoFrame?>).value,
        )
        val failure = stream.nextFrame() as DomainResult.Failure<MediaFailure>

        assertEquals(MediaFailureKind.INVALID_TIMESTAMP_ORDER, failure.error.kind)
        assertTrue(invalid.closed)
        assertEquals(failure, stream.nextFrame())
    }

    @Test
    fun `unavailable and corrupt media errors pass through without fabricating frames`() {
        val source = MediaSource("content://provider/video")
        listOf(
            MediaFailureKind.SOURCE_UNAVAILABLE,
            MediaFailureKind.CORRUPT_MEDIA,
        ).forEach { kind ->
            val failure = DomainResult.Failure<MediaFailure>(MediaFailure(kind))
            val result = MonotonicFrameStream(TestStream(failure = failure)).nextFrame()

            assertEquals(failure, result)
            assertEquals(
                failure,
                VideoMetadataExtractor { failure }.extract(source),
            )
            assertEquals(
                failure,
                VideoFrameDecoder { failure }.open(source),
            )
        }
    }

    private class TestStream(
        private val frames: List<DecodedVideoFrame> = emptyList(),
        private val failure: DomainResult.Failure<MediaFailure>? = null,
    ) : DecodedFrameStream {
        private var nextIndex = 0
        var closed = false
            private set

        override fun nextFrame(): DomainResult<DecodedVideoFrame?, MediaFailure> {
            failure?.let { return it }
            return DomainResult.Success(frames.getOrNull(nextIndex++))
        }

        override fun close() {
            closed = true
        }
    }

    private class TestFrame(
        override val timestamp: SourceTimestamp,
    ) : DecodedVideoFrame {
        override val width = 1
        override val height = 1
        override val pixels: ByteBuffer = ByteBuffer.allocate(4)
        var closed = false
            private set

        override fun close() {
            closed = true
        }
    }
}
