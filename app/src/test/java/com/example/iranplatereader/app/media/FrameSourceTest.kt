package com.example.iranplatereader.app.media

import android.graphics.Rect
import android.graphics.ImageFormat
import androidx.camera.core.ImageInfo
import androidx.camera.core.ImageProxy
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import android.net.Uri
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FrameSourceTest {
    private fun plane(bytes: ByteArray, row: Int, pixel: Int = 1) =
        FramePlane(ByteBuffer.wrap(bytes), row, pixel)

    @Test
    fun convertsCropWithOffsetsAndInterleavedChroma() = runBlocking {
        val y = plane(byteArrayOf(99, 16, 235.toByte(), 16, 99, 16, 235.toByte(), 16), 4)
        y.buffer.position(1)
        val uv = plane(byteArrayOf(128.toByte(), 0, 128.toByte(), 0), 4, 2)
        assertArrayEquals(
            intArrayOf(-1, -0x1000000, -1, -0x1000000),
            framePixels(Rect(1, 0, 3, 2), listOf(y, uv, uv)),
        )
    }

    @Test
    fun preservesResolutionAndRejectsOversizedOrTruncatedFrames() = runBlocking {
        val width = 640
        val y = plane(ByteArray(width * 2) { 16 }, width)
        val uv = plane(ByteArray(width / 2) { 128.toByte() }, width / 2)
        assertEquals(width * 2, framePixels(Rect(0, 0, width, 2), listOf(y, uv, uv)).size)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { framePixels(Rect(0, 0, width + 1, 2), listOf(y, uv, uv)) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { framePixels(Rect(0, 0, 3841, 2160), listOf(y, uv, uv)) }
        }
        Unit
    }

    @Test
    fun closeCancelsSingleUseStreamAndReleasesResources() = runBlocking {
        val entered = CompletableDeferred<Thread>()
        var released = false
        val source = object : SingleUseFrameSource("opaque-test-id") {
            override suspend fun stream(onFrame: suspend (FramePacket) -> Unit) {
                entered.complete(Thread.currentThread())
                awaitCancellation()
            }
            override fun release() { released = true }
        }
        val caller = Thread.currentThread()
        val running = async { source.collect {} }
        assertFalse(caller == entered.await())
        source.close()
        try {
            running.await()
            throw AssertionError("Expected cancellation")
        } catch (_: CancellationException) {
            // Expected.
        }
        assertTrue(released)
        source.close()
        assertThrows(IllegalStateException::class.java) {
            runBlocking { source.collect {} }
        }
        Unit
    }

    @Test
    fun adapterIdsAreExplicitAndReusable() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uri = Uri.parse("content://example/video")
        val id = "opaque-persisted-id"
        VideoFrameSource(context, uri, id).use { assertEquals(id, it.sourceId) }
        VideoFrameSource(context, uri, id, DecodeCheckpoint(1, 200_000)).use { assertEquals(id, it.sourceId) }
        CameraFrameSource(id).use { assertEquals(id, it.sourceId) }
        assertThrows(IllegalArgumentException::class.java) { VideoFrameSource(context, uri, "") }
        assertThrows(IllegalArgumentException::class.java) { CameraFrameSource("  ") }
    }

    @Test
    fun cameraPacketsPreserveCallerIdentity() = runBlocking {
        fun <T> fake(type: Class<T>, value: (String) -> Any?): T = type.cast(
            Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ -> value(method.name) },
        )!!
        fun plane(bytes: ByteArray, rowStride: Int): ImageProxy.PlaneProxy =
            fake(ImageProxy.PlaneProxy::class.java) {
                when (it) {
                    "getBuffer" -> ByteBuffer.wrap(bytes)
                    "getRowStride" -> rowStride
                    "getPixelStride" -> 1
                    else -> error("Unexpected plane method")
                }
            }
        val info = fake(ImageInfo::class.java) {
            when (it) {
                "getTimestamp" -> 42_000_000L
                "getRotationDegrees" -> 90
                else -> error("Unexpected image info method")
            }
        }
        val image = fake(ImageProxy::class.java) {
            when (it) {
                "getFormat" -> ImageFormat.YUV_420_888
                "getCropRect" -> Rect(0, 0, 2, 2)
                "getPlanes" -> arrayOf(plane(ByteArray(4) { 16 }, 2), plane(byteArrayOf(128.toByte()), 1), plane(byteArrayOf(128.toByte()), 1))
                "getImageInfo" -> info
                else -> error("Unexpected image method")
            }
        }
        CameraFrameSource("camera-opaque-id").use { source ->
            val packet = source.createFramePacket(image)
            try {
                assertEquals("camera-opaque-id", packet.sourceId)
                assertEquals(42L, packet.timestampMs)
                assertEquals(90, packet.rotationDegrees)
            } finally {
                packet.bitmap.recycle()
            }
        }
    }
}
