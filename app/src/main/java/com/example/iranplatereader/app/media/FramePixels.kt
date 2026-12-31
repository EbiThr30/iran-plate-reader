package com.example.iranplatereader.app.media

import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Rect
import java.io.IOException
import java.nio.ByteBuffer
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal data class FramePlane(val buffer: ByteBuffer, val rowStride: Int, val pixelStride: Int)

// Reject very large frames rather than silently destroying the resolution needed for OCR.
internal const val MAX_FRAME_PIXELS = 3840 * 2160

internal suspend fun framePixels(crop: Rect, planes: List<FramePlane>): IntArray {
    require(crop.left >= 0 && crop.top >= 0 && crop.width() > 0 && crop.height() > 0)
    require(crop.width().toLong() * crop.height() <= MAX_FRAME_PIXELS)
    require(planes.size == 3 && planes.all { it.rowStride > 0 && it.pixelStride > 0 })
    fun sample(plane: FramePlane, x: Int, y: Int): Int {
        val index = plane.buffer.position().toLong() + y.toLong() * plane.rowStride + x.toLong() * plane.pixelStride
        require(index >= 0 && index < plane.buffer.limit()) { "Invalid image plane layout" }
        return plane.buffer.get(index.toInt()).toInt() and 255
    }
    val result = IntArray(crop.width() * crop.height())
    for (row in 0 until crop.height()) {
        currentCoroutineContext().ensureActive()
        val y = crop.top + row
        for (column in 0 until crop.width()) {
            val x = crop.left + column
            val luma = (sample(planes[0], x, y) - 16).coerceAtLeast(0)
            val u = sample(planes[1], x / 2, y / 2) - 128
            val v = sample(planes[2], x / 2, y / 2) - 128
            val r = ((298 * luma + 409 * v + 128) shr 8).coerceIn(0, 255)
            val g = ((298 * luma - 100 * u - 208 * v + 128) shr 8).coerceIn(0, 255)
            val b = ((298 * luma + 516 * u + 128) shr 8).coerceIn(0, 255)
            result[row * crop.width() + column] = (0xff shl 24) or (r shl 16) or (g shl 8) or b
        }
    }
    return result
}

internal suspend fun frameBitmap(format: Int, crop: Rect, planes: List<FramePlane>): Bitmap {
    if (format != ImageFormat.YUV_420_888) throw IOException("Unsupported frame format")
    val pixels = try {
        framePixels(crop, planes)
    } catch (error: IllegalArgumentException) {
        throw IOException("Unsupported frame dimensions or image layout", error)
    }
    return Bitmap.createBitmap(pixels, crop.width(), crop.height(), Bitmap.Config.ARGB_8888)
}
