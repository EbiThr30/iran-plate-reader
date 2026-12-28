package com.example.iranplatereader.core.fusion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharpnessScorerTest {

    @Test
    fun crispIsSharperThanBlurredAtSameSize() {
        val width = 8
        val height = 8
        val crisp = DoubleArray(width * height) { if (it % width < 4) 0.05 else 0.95 }
        val blurred = DoubleArray(width * height) { 0.5 }
        val sharp = plateSharpness(crisp, width, height)
        val blurScore = plateSharpness(blurred, width, height)
        assertTrue("crisp=$sharp blurred=$blurScore", sharp > blurScore)
        assertTrue(sharp in 0.0..1.0)
        assertTrue(blurScore in 0.0..1.0)
        assertTrue(sharp.isFinite() && blurScore.isFinite())
    }

    @Test
    fun uniformCropIsZeroAndSafe() {
        val uniform = DoubleArray(64 * 64) { 0.7 }
        val s = plateSharpness(uniform, 64, 64)
        assertEquals(0.0, s, 0.0)
        assertTrue(s.isFinite())
    }

    @Test
    fun overexposedCropIsSafe() {
        val over = DoubleArray(48 * 48) { 1.0 }
        val s = plateSharpness(over, 48, 48)
        assertEquals(0.0, s, 0.0)
        assertTrue(s.isFinite() && s in 0.0..1.0)
    }

    @Test
    fun tinyCropIsSafe() {
        assertEquals(0.0, plateSharpness(DoubleArray(1) { 0.5 }, 1, 1), 0.0)
        assertTrue(plateSharpness(DoubleArray(1) { 0.5 }, 1, 1).isFinite())
    }

    @Test
    fun resultAlwaysInUnitInterval() {
        val rng = java.util.Random(42)
        for (w in listOf(3, 10, 50, 200)) {
            for (h in listOf(3, 10, 50, 200)) {
                val pix = DoubleArray(w * h) { rng.nextDouble() }
                val s = plateSharpness(pix, w, h)
                assertTrue("w=$w h=$h -> $s", s.isFinite() && s in 0.0..1.0)
            }
        }
    }
}
