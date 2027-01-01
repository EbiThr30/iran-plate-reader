package com.example.iranplatereader.app.media

import org.junit.Assert.assertThrows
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

    @Test fun nonWinningNaNInvalidatesWholeFrameRegardlessOfRowOrder() {
        for (row in listOf(4, 44)) {
            val out = tensor()
            out[row][1] = Float.NaN
            assertThrows(IllegalStateException::class.java) { IranianYolo.decode(out) }
        }
    }

    @Test fun negativeInfinityCannotBeMaskedByHigherScore() {
        val out = tensor()
        out[44][0] = Float.NEGATIVE_INFINITY
        assertThrows(IllegalStateException::class.java) { IranianYolo.decode(out) }
    }

    @Test fun nonFiniteCoordinateCannotBeHiddenByLowScoreOrOtherValidDetections() {
        for (row in 0..3) for (value in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            val out = tensor()
            out[row][8399] = value // inactive anchor: score is zero
            assertThrows(IllegalStateException::class.java) { IranianYolo.decode(out) }
        }
    }
}
