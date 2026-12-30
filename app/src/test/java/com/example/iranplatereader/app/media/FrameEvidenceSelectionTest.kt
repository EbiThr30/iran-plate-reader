package com.example.iranplatereader.app.media

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FrameEvidenceSelectionTest {
    @Test fun opaqueInputQualityCanPreferSharpRegionWithoutChangingIdentity() {
        val width = 64
        val height = 32
        val shape = Hit(0, .8f, 32f, 16f, 32f, 16f)
        val flat = Bitmap.createBitmap(IntArray(width * height) { Color.GRAY },
            width, height, Bitmap.Config.ARGB_8888)
        val crisp = Bitmap.createBitmap(
            IntArray(width * height) { i -> if (((i % width) + (i / width)) % 2 == 0) Color.BLACK else Color.WHITE },
            width, height, Bitmap.Config.ARGB_8888,
        )
        try {
            val lowerConfidence = Reading(shape, "OPAQUE", .55f, valid = false)
            val higherConfidence = Reading(shape, "OPAQUE", .99f, valid = false)
            val lowQuality = higherConfidence.qualityOnInput(flat)
            val highQuality = lowerConfidence.qualityOnInput(crisp)
            assertTrue(highQuality > lowQuality)
            assertTrue(lowerConfidence.isPreferredEvidence(higherConfidence, highQuality, lowQuality))
            assertFalse(higherConfidence.isPreferredEvidence(lowerConfidence, lowQuality, highQuality))
        } finally {
            flat.recycle()
            crisp.recycle()
        }
    }

    @Test fun partialReadingOutranksBlankAndExactQualityTieUsesExistingConfidence() {
        val region = Hit(0, .9f, 32f, 16f, 32f, 16f)
        val blank = Reading(region, "", .99f, valid = false)
        val partial = Reading(region, "OPAQUE", .55f, valid = false)
        val partialHigherConfidence = Reading(region, "OPAQUE", .75f, valid = false)
        assertFalse(blank.isPreferredEvidence(partial, .9, .1))
        assertTrue(partial.isPreferredEvidence(blank, .1, .9))
        assertTrue(partialHigherConfidence.isPreferredEvidence(partial, .4, .4))
        assertFalse(partial.isPreferredEvidence(partial, .4, .4))
        val differentOpaqueReading = Reading(region, "OPAQUE-OTHER", .3f, valid = false)
        assertFalse(differentOpaqueReading.isPreferredEvidence(partial, .99, .01))
    }
}
