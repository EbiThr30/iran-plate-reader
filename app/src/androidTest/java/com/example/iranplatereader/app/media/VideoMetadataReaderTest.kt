package com.example.iranplatereader.app.media

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VideoMetadataReaderTest {
    @Test
    fun readsSyntheticVideoTrack() {
        withSyntheticVideo { context, uri ->
            val metadata = VideoMetadataReader(context).read(uri)
            assertEquals("video/avc", metadata.mimeType)
            assertEquals(64, metadata.width)
            assertEquals(48, metadata.height)
            assertEquals(0, metadata.rotationDegrees)
            assertTrue(requireNotNull(metadata.durationUs) > 0)
        }

        @Test
        fun readsClockwiseRotationMetadata() = withSyntheticVideo("synthetic-rotated.mp4") { context, uri ->
            val metadata = VideoMetadataReader(context).read(uri)
            assertEquals(90, metadata.rotationDegrees)
        }
    }
}
