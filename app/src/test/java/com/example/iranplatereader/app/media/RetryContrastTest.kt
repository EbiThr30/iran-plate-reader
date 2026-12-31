package com.example.iranplatereader.app.media

import org.junit.Assert.*
import org.junit.Test

class RetryContrastTest {
    private fun grey(v: Int) = 0xff000000.toInt() or (v * 0x010101)

    @Test fun noEnhancementForUniformOrBrightRegions() {
        for (image in listOf(IntArray(4096) { grey(22) }, IntArray(4096) { grey(130 + it % 65) })) {
            val original = image.copyOf()
            assertFalse(enhanceDarkRetry(image, 64, 48, 32))
            assertArrayEquals(original, image)
        }
    }

    @Test fun darkRetryRetainsMaskedPixelsAndBoundsGain() {
        val image = IntArray(4096) { grey(10 + it % 51) }
        image[2048 + 30] = grey(114)
        val original = image.copyOf()
        assertTrue(enhanceDarkRetry(image, 64, 48, 32))
        assertFalse(image.contentEquals(original))
        for (i in image.indices) {
            if (i % 64 !in 8..55 || i / 64 !in 16..47 || i == 2078) assertEquals(original[i], image[i])
            assertTrue((image[i] and 255) - (original[i] and 255) in -16..48)
        }
    }
}
