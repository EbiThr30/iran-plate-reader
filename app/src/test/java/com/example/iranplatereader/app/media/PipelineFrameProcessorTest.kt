package com.example.iranplatereader.app.media

import com.example.iranplatereader.core.model.BoundingBox
import org.junit.Assert.assertEquals
import org.junit.Test
import com.example.iranplatereader.core.model.SourceKind

class PipelineFrameProcessorTest {
    @Test
    fun `hitToBoundingBox converts center format and clamps to frame`() {
        // Center (50,50), 20x10 in a 100x100 frame → left=40, top=45.
        val box = Hit(label = 0, score = 0.9f, x = 50f, y = 50f, w = 20f, h = 10f)
        assertEquals(BoundingBox(40, 45, 20, 10), hitToBoundingBox(box, 100, 100))

        // Partially outside left/top edges clamps to 0 with positive size.
        val clipped = Hit(label = 0, score = 0.5f, x = 2f, y = 3f, w = 10f, h = 10f)
        val bounds = hitToBoundingBox(clipped, 100, 100)
        assertEquals(0, bounds.left)
        assertEquals(0, bounds.top)
        assertEquals(true, bounds.width > 0 && bounds.height > 0)

        // Fully outside right/bottom still yields a valid in-frame box.
        val outside = Hit(label = 0, score = 0.5f, x = 500f, y = 500f, w = 10f, h = 10f)
        val clamped = hitToBoundingBox(outside, 100, 100)
        assertEquals(99, clamped.left)
        assertEquals(99, clamped.top)
        assertEquals(1, clamped.width)
        assertEquals(1, clamped.height)
    }

    @Test fun packetPreservesVideoSubmillisecondTimeAndCameraClock() {
        assertEquals(123456L, packetTicks(SourceKind.VIDEO_FILE, FrameTimestampDomain.VIDEO_PRESENTATION,
            123L, DecodeCheckpoint(4L, 123456L)))
        assertEquals(123000L, packetTicks(SourceKind.LIVE_CAMERA, FrameTimestampDomain.CAMERA_SENSOR, 123L, null))
    }

    @Test(expected = IllegalArgumentException::class)
    fun cameraCannotUseVideoCheckpoint() {
        packetTicks(SourceKind.LIVE_CAMERA, FrameTimestampDomain.CAMERA_SENSOR, 123L, DecodeCheckpoint(4L, 123456L))
    }
}
