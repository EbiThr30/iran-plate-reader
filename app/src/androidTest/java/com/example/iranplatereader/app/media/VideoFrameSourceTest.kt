package com.example.iranplatereader.app.media

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VideoFrameSourceTest {
    @Test
    fun streamsUnrotatedBorrowedFramesWithPresentationMetadata() =
        withSyntheticVideo("synthetic-rotated.mp4") { context, uri ->
            val rotation = VideoMetadataReader(context).read(uri).rotationDegrees
            val frames = mutableListOf<FramePacket>()
            val sourceId = "opaque-persisted-id"
            VideoFrameSource(context, uri, sourceId).use { source ->
                runBlocking {
                    source.collect { frame ->
                        assertFalse(frame.bitmap.isRecycled)
                        assertEquals(rotation, frame.rotationDegrees)
                        assertEquals(FrameTimestampDomain.VIDEO_PRESENTATION, frame.timestampDomain)
                        assertEquals(sourceId, frame.sourceId)
                        assertEquals(64, frame.bitmap.width)
                        assertEquals(48, frame.bitmap.height)
                        frames.add(frame)
                    }
                }
            }
            assertTrue(frames.isNotEmpty())
            assertTrue(frames.all { it.bitmap.isRecycled && it.sourceId == frames[0].sourceId })
            assertEquals(frames.indices.map { it.toLong() }, frames.map { it.index })
            val checkpoint = requireNotNull(frames[0].videoCheckpoint)
            val resumedIds = mutableListOf<String>()
            VideoFrameSource(context, uri, sourceId, checkpoint).use { source ->
                runBlocking { source.collect { resumedIds.add(it.sourceId) } }
            }
            assertEquals(frames.size - 1, resumedIds.size)
            assertTrue(resumedIds.all { it == sourceId })
        }
}
