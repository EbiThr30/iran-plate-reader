package com.example.iranplatereader.app.media

import android.graphics.Bitmap

/**
 * Score only an already selected rectangular observation on its existing input
 * raster. Do not fetch a higher-resolution derivative or change identity matching.
 */
internal fun Reading.qualityOnInput(bitmap: Bitmap): Double {
    val bounds = scaledEvidenceBounds(box, bitmap.width, bitmap.height, bitmap.width, bitmap.height)
    return FrameEvidenceQuality.calculate(
        bitmap.width,
        bitmap.height,
        bounds.left,
        bounds.top,
        bounds.right,
        bounds.bottom,
        box.score.toDouble(),
    ) { x, y ->
        val pixel = bitmap.getPixel(x, y)
        val r = (pixel ushr 16) and 255
        val g = (pixel ushr 8) and 255
        val b = pixel and 255
        // Integer approximation of BT.601 luma, exact for grayscale fixtures.
        (77 * r + 150 * g + 29 * b + 128) ushr 8
    }.total
}

/**
 * Compare evidence ONLY after the caller establishes one unambiguous active
 * observation group. Quality may choose among identical textual outcomes; a
 * differing reading still uses the original informative-rank/confidence rule.
 * Retain the old OCR confidence tie-break. The selected image and associated
 * reading remain a paired observation; quality never reconciles identifiers.
 */
internal fun Reading.isPreferredEvidence(
    incumbent: Reading,
    quality: Double,
    incumbentQuality: Double,
): Boolean {
    if (text != incumbent.text || valid != incumbent.valid) {
        return hasBetterEvidenceThan(incumbent)
    }
    return when {
        quality != incumbentQuality -> quality > incumbentQuality
        else -> confidence > incumbent.confidence
    }
}
