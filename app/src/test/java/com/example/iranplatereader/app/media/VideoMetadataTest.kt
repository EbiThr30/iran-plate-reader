package com.example.iranplatereader.app.media

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoMetadataTest {
    @Test
    fun acceptsRotationAndUnknownDuration() {
        val metadata = VideoMetadata("video/avc", 1920, 1080, null, 90)
        assertEquals(90, metadata.rotationDegrees)
        assertEquals(null, metadata.durationUs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidDimensions() {
        VideoMetadata("video/avc", 0, 1080, 1_000_000, 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonVideoTrack() {
        VideoMetadata("audio/aac", 1920, 1080, 1_000_000, 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidRotation() {
        VideoMetadata("video/avc", 1920, 1080, 1_000_000, 45)
    }
}
