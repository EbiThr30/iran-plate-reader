package com.example.iranplatereader.app.media

import java.nio.ByteBuffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PreviewPixelsTest {
    private fun plane(bytes: ByteArray, rowStride: Int, pixelStride: Int = 1): PreviewPlane =
        PreviewPlane(ByteBuffer.wrap(bytes), rowStride, pixelStride)

    @Test
    fun handlesPlaneOffsetsCropAndInterleavedChroma() {
        val y = plane(byteArrayOf(99, 16, 235.toByte(), 16, 99, 16, 235.toByte(), 16), 4)
        y.buffer.position(1)
        val u = plane(byteArrayOf(128.toByte(), 0, 128.toByte(), 0), 4, 2)
        val v = plane(byteArrayOf(128.toByte(), 0, 128.toByte(), 0), 4, 2)
        val result = previewPixels(1, 0, 2, 2, y, u, v)
        assertEquals(2, result.width)
        assertEquals(2, result.height)
        assertArrayEquals(intArrayOf(-1, -0x1000000, -1, -0x1000000), result.argb)
    }

    @Test
    fun scalesWithoutUpscalingAndRejectsTruncatedPlanes() {
        val y = plane(ByteArray(8) { 16 }, 4)
        val uv = plane(ByteArray(2) { 128.toByte() }, 2)
        val result = previewPixels(0, 0, 4, 2, y, uv, uv, maxSide = 2)
        assertEquals(2, result.width)
        assertEquals(1, result.height)
        assertArrayEquals(intArrayOf(-0x1000000, -0x1000000), result.argb)
        assertThrows(IllegalArgumentException::class.java) {
            previewPixels(0, 0, 5, 2, y, uv, uv)
        }
    }

    @Test
    fun convertsColorFromSeparateChromaPlanes() {
        val y = plane(ByteArray(4) { 81 }, 2)
        val u = plane(byteArrayOf(90), 1)
        val v = plane(byteArrayOf(240.toByte()), 1)
        val result = previewPixels(0, 0, 2, 2, y, u, v)
        assertArrayEquals(IntArray(4) { 0xffff0000.toInt() }, result.argb)
    }
}
