package com.example.iranplatereader.app.media

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VideoFrameDecoderTest {
    @Test
    fun streamsFramesAndResumesWithoutRepeatingCheckpoint() = withSyntheticVideo { context, uri ->
        runBlocking {
            val decoder = VideoFrameDecoder(context)
            val frames = mutableListOf<DecodeCheckpoint>()
            val summary = decoder.decode(uri) { image, checkpoint ->
                assertEquals(64, image.width)
                assertEquals(48, image.height)
                frames.add(checkpoint)
            }
            assertEquals(5, frames.size)
            assertEquals(5L, summary.frameCount)
            assertTrue(frames.zipWithNext().all { (left, right) ->
                left.presentationTimeUs <= right.presentationTimeUs
            })
            val resumed = mutableListOf<DecodeCheckpoint>()
            decoder.decode(uri, frames[1]) { _, checkpoint -> resumed.add(checkpoint) }
            assertEquals(frames.drop(2), resumed)
        }
    }

    @Test
    fun rejectsMismatchedCheckpointAndReleasesCodecAfterCancellation() = withSyntheticVideo { context, uri ->
        val decoder = VideoFrameDecoder(context)
        assertThrows(IOException::class.java) {
            runBlocking { decoder.decode(uri, DecodeCheckpoint(0, Long.MAX_VALUE)) { _, _ -> } }
        }
        assertThrows(CancellationException::class.java) {
            runBlocking { decoder.decode(uri) { _, _ -> throw CancellationException("test cancellation") } }
        }
        val count = runBlocking { decoder.decode(uri) { _, _ -> } }.frameCount
        assertEquals(5L, count)
    }

    @Test
    fun preservesVariableFrameRatePresentationTimes() = withSyntheticVideo("synthetic-vfr.mp4") { context, uri ->
        val timestamps = mutableListOf<Long>()
        runBlocking {
            VideoFrameDecoder(context).decode(uri) { _, checkpoint ->
                timestamps.add(checkpoint.presentationTimeUs)
            }
        }
        assertEquals(listOf(0L, 200_000L, 600_000L, 800_000L, 1_400_000L), timestamps)
    }

    @Test
    fun previewRespectsVideoRotationMetadata() = withSyntheticVideo("synthetic-rotated.mp4") { context, uri ->
        val metadata = VideoMetadataReader(context).read(uri)
        var checked = false
        runBlocking {
            VideoFrameDecoder(context).decode(uri) { image, _ ->
                if (!checked) {
                    val preview = videoFramePreview(image, metadata.rotationDegrees)
                    assertEquals(image.height, preview.width)
                    assertEquals(image.width, preview.height)
                    checked = true
                }
            }
        }
        assertTrue(checked)
    }

    @Test
    fun streamsOneMinuteSyntheticVideoWithoutLoadingWholeFile() =
        withSyntheticVideo("synthetic-long-video.mp4") { context, uri ->
            val timestamps = mutableListOf<Long>()
            val summary = runBlocking {
                VideoFrameDecoder(context).decode(uri) { _, checkpoint ->
                    timestamps.add(checkpoint.presentationTimeUs)
                }
            }
            assertEquals(600L, summary.frameCount)
            assertEquals(600, timestamps.size)
            assertTrue(timestamps.zipWithNext().all { (left, right) -> left < right })
        }
}
