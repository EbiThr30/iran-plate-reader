package com.example.iranplatereader.app.media

import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.media.Image
import java.io.IOException

internal fun videoFramePreview(image: Image, rotationDegrees: Int, maxSide: Int = 320): Bitmap {
    if (image.format != ImageFormat.YUV_420_888 || image.planes.size != 3) {
        throw IOException("Unsupported preview image format")
    }
    val crop = image.cropRect
    val planes = image.planes.map { PreviewPlane(it.buffer, it.rowStride, it.pixelStride) }
    val pixels = try {
        previewPixels(crop.left, crop.top, crop.width(), crop.height(), planes[0], planes[1], planes[2], maxSide)
    } catch (error: IllegalArgumentException) {
        throw IOException("Invalid preview image layout", error)
    }
    val bitmap = Bitmap.createBitmap(pixels.argb, pixels.width, pixels.height, Bitmap.Config.ARGB_8888)
    if (rotationDegrees == 0) return bitmap
    val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
    val rotated = try {
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    } catch (failure: Throwable) {
        bitmap.recycle()
        throw failure
    }
    if (rotated !== bitmap) bitmap.recycle()
    return rotated
}
