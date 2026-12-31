package com.example.iranplatereader.app.media

import org.junit.Assert.assertTrue
import org.junit.Test

class ScoreContractTest {
    private fun tensor(): Array<FloatArray> {
        val out = Array(45) { FloatArray(8400) }
        for (i in 0..1) {
            out[0][i] = 100f
            out[1][i] = 100f
            out[2][i] = if (i == 0) 100f else 10f
            out[3][i] = 20f
            out[4 + i][i] = .9f
        }
        return out
    }

    @Test fun finiteCandidateStillReachesReview() {
        assertTrue(IranianYolo.decode(tensor()).single().valid.not())
    }

    @Test fun nonWinningNaNInvalidatesCandidateRegardlessOfRowOrder() {
        for (row in listOf(4, 44)) {
            val out = tensor()
            out[row][1] = Float.NaN
            assertTrue("row $row", IranianYolo.decode(out).isEmpty())
        }
    }

    @Test fun negativeInfinityCannotBeMaskedByHigherScore() {
        val out = tensor()
        out[44][0] = Float.NEGATIVE_INFINITY
        assertTrue(IranianYolo.decode(out).isEmpty())
    }
}
