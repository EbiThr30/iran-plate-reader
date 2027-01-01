package com.example.iranplatereader.app.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelTensorContractTest {
    private val input = ModelTensorSpec(listOf(1, 3, 640, 640), true)
    private val output = ModelTensorSpec(listOf(1, 45, 8400), true)

    @Test fun acceptsExactStaticFloat32Contract() {
        validateModelTensorContract(listOf(input), listOf(output))
    }

    @Test fun rejectsWrongTensorCountAndNonTensorValues() {
        assertRejected(emptyList(), listOf(output))
        assertRejected(listOf(input, input), listOf(output))
        assertRejected(listOf(input), emptyList())
        assertRejected(listOf(input), listOf(output, output))
        assertRejected(listOf(null), listOf(output))
        assertRejected(listOf(input), listOf(null))
    }

    @Test fun rejectsWrongInputTypeOrDimensions() {
        assertRejected(listOf(input.copy(isFloat32 = false)), listOf(output))
        for (badShape in listOf(
            listOf(1L, 640L, 640L, 3L), // NHWC instead of NCHW
            listOf(1L, 3L, 320L, 320L),
            listOf(-1L, 3L, 640L, 640L), // unresolved dynamic shape
            listOf(3L, 640L, 640L),
        )) assertRejected(listOf(input.copy(shape = badShape)), listOf(output))
    }

    @Test fun rejectsWrongOutputTypeClassCountAndLayout() {
        assertRejected(listOf(input), listOf(output.copy(isFloat32 = false)))
        for (badShape in listOf(
            listOf(1L, 44L, 8400L),
            listOf(1L, 46L, 8400L),
            listOf(1L, 8400L, 45L), // transposed output
            listOf(1L, 45L, 2100L),
            listOf(1L, -1L, 8400L), // unresolved dynamic classes
            listOf(45L, 8400L),
        )) assertRejected(listOf(input), listOf(output.copy(shape = badShape)))
    }

    @Test fun runtimeOutputRequiresExactlyOneBatchOfFloatRowsAndAnchors() {
        val blank = Array(MODEL_OUTPUT_ROWS) { FloatArray(MODEL_OUTPUT_ANCHORS) }
        val rows = modelOutputRows(arrayOf(blank))
        assertEquals(MODEL_OUTPUT_ROWS, rows.size)
        assertSame(blank[0], rows[0]) // no copy of model values
        validateRawModelOutput(rows)
        for (bad in listOf(null, emptyArray<Any>(), arrayOf(blank, blank), arrayOf(arrayOf(FloatArray(8400))),
            arrayOf(Array(45) { DoubleArray(8400) }))) {
            assertThrows(IllegalStateException::class.java) { modelOutputRows(bad) }
        }
        val short = blank.copyOf()
        short[44] = FloatArray(8399)
        assertThrows(IllegalStateException::class.java) { validateRawModelOutput(short) }
        assertThrows(IllegalStateException::class.java) { verifyBlankModelOutput(short) }
    }

    @Test fun blankProbeAcceptsFiniteEmptyTensorButRejectsAnyNonFiniteCell() {
        val blank = Array(MODEL_OUTPUT_ROWS) { FloatArray(MODEL_OUTPUT_ANCHORS) }
        blank[0][31] = 100f // finite box prediction, no active class score
        blank[4][8399] = .449f
        verifyBlankModelOutput(blank)
        assertTrue(IranianYolo.decode(blank, keepUnreadable = true).isEmpty())
        for (row in listOf(0, 1, 2, 3, 4, 17, 44)) {
            for (bad in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
                val malformed = blank.copyOf()
                malformed[row] = blank[row].clone().also { it[8398] = bad }
                assertThrows(IllegalStateException::class.java) { verifyBlankModelOutput(malformed) }
                assertThrows(IllegalStateException::class.java) { IranianYolo.decode(malformed, keepUnreadable = true) }
            }
        }
    }

    @Test fun blankProbeRejectsPlateOrGlyphScoreEvenWhenDecoderWouldIgnoreGeometry() {
        for (row in listOf(4, 5, 44)) {
            val blank = Array(MODEL_OUTPUT_ROWS) { FloatArray(MODEL_OUTPUT_ANCHORS) }
            // No positive box width/height. Decoder drops it, but a blank probe
            // must not certify this threshold-level raw model output.
            blank[row][42] = MODEL_DETECTION_THRESHOLD
            assertTrue(IranianYolo.decode(blank, keepUnreadable = true).isEmpty())
            assertThrows(IllegalStateException::class.java) { verifyBlankModelOutput(blank) }
        }
    }

    private fun assertRejected(inputs: List<ModelTensorSpec?>, outputs: List<ModelTensorSpec?>) {
        assertThrows(IllegalArgumentException::class.java) {
            validateModelTensorContract(inputs, outputs)
        }
    }
}
