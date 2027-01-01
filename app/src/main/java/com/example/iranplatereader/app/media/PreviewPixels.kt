package com.example.iranplatereader.app.media

import java.nio.ByteBuffer
import kotlin.math.max

// Only selected evidence and eligible OCR retries render detail; never allocate source-resolution 4K RGB buffers.
internal const val MAX_EVIDENCE_PREVIEW_SIDE = 1280
internal const val MODEL_PREVIEW_SIDE = 640

internal data class PreviewSize(val width: Int, val height: Int)

/** Match the actual YUV renderer dimensions, including integer rounding and no upscaling. */
internal fun previewSize(width: Int, height: Int, maxSide: Int): PreviewSize {
    require(width > 0 && height > 0 && maxSide in 1..MAX_EVIDENCE_PREVIEW_SIDE)
    val largest = max(width, height)
    return if (largest <= maxSide) PreviewSize(width, height) else PreviewSize(
        max(1, (width.toLong() * maxSide / largest).toInt()),
        max(1, (height.toLong() * maxSide / largest).toInt()),
    )
}

/** Conservative additional *source pixels* available to a retry, independent of rotation. */
internal fun videoRetryDetailScale(width: Int, height: Int): Float {
    val first = previewSize(width, height, MODEL_PREVIEW_SIDE)
    val detail = previewSize(width, height, MAX_EVIDENCE_PREVIEW_SIDE)
    return minOf(detail.width.toFloat() / first.width, detail.height.toFloat() / first.height)
        .coerceIn(1f, 2f)
}

internal data class PreviewPlane(
    val buffer: ByteBuffer,
    val rowStride: Int,
    val pixelStride: Int,
)

internal data class PreviewPixels(val width: Int, val height: Int, val argb: IntArray)

internal fun previewPixels(
    left: Int,
    top: Int,
    width: Int,
    height: Int,
    y: PreviewPlane,
    u: PreviewPlane,
    v: PreviewPlane,
    maxSide: Int = 320,
): PreviewPixels {
    require(left >= 0 && top >= 0 && width > 0 && height > 0 && maxSide in 1..MAX_EVIDENCE_PREVIEW_SIDE)
    require(left <= Int.MAX_VALUE - width && top <= Int.MAX_VALUE - height)
    require(listOf(y, u, v).all { it.rowStride > 0 && it.pixelStride > 0 })
    val (outWidth, outHeight) = previewSize(width, height, maxSide)
    val pixels = IntArray(outWidth * outHeight)
    fun sample(plane: PreviewPlane, x: Int, row: Int): Int {
        val index = plane.buffer.position().toLong() + row.toLong() * plane.rowStride + x.toLong() * plane.pixelStride
        require(index >= 0 && index < plane.buffer.limit()) { "Invalid image plane layout" }
        return plane.buffer.get(index.toInt()).toInt() and 0xff
    }
    for (outY in 0 until outHeight) {
        val sourceY = top + (outY.toLong() * height / outHeight).toInt()
        for (outX in 0 until outWidth) {
            val sourceX = left + (outX.toLong() * width / outWidth).toInt()
            val luminance = (sample(y, sourceX, sourceY) - 16).coerceAtLeast(0)
            val cb = sample(u, sourceX / 2, sourceY / 2) - 128
            val cr = sample(v, sourceX / 2, sourceY / 2) - 128
            val red = ((298 * luminance + 409 * cr + 128) shr 8).coerceIn(0, 255)
            val green = ((298 * luminance - 100 * cb - 208 * cr + 128) shr 8).coerceIn(0, 255)
            val blue = ((298 * luminance + 516 * cb + 128) shr 8).coerceIn(0, 255)
            pixels[outY * outWidth + outX] = (0xff shl 24) or (red shl 16) or (green shl 8) or blue
        }
    }
    return PreviewPixels(outWidth, outHeight, pixels)
}
