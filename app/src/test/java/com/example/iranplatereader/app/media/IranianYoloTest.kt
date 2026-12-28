package com.example.iranplatereader.app.media

import org.junit.Assert.*
import org.junit.Test

class IranianYoloTest {
    private val plate = Hit(0,.95f,160f,100f,240f,60f)
    private val glyphs = listOf(2,3,12,4,5,6,7,8).mapIndexed { i, label ->
        Hit(label,.91f,70f + 25*i,100f,18f,28f)
    }

    @Test fun handlesRawOutputAndSuppression() {
        val tensor = Array(45) { FloatArray(8400) }
        (glyphs.reversed() + plate + plate.copy(x=161f) + glyphs.first()).forEachIndexed { i, b ->
            tensor[0][i] = b.x
            tensor[1][i] = b.y
            tensor[2][i] = b.w
            tensor[3][i] = b.h
            tensor[4+b.label][i] = b.score
        }
        val result = IranianYolo.decode(tensor).single()
        assertEquals("12ب34567", result.text)
        assertEquals(.91f, result.confidence, 0f)
        tensor[4][8] = .1f
        tensor[4][9] = Float.NaN
        assertTrue(IranianYolo.decode(tensor).isEmpty())
    }

    @Test fun rejectsIncompleteUnsupportedAndMisplacedGlyphs() {
        assertTrue(IranianYolo.read(glyphs).isEmpty())
        assertFalse(IranianYolo.read(glyphs.dropLast(1) + plate).single().valid)
        for (invalid in listOf(1,35,40)) {
            val changed = glyphs.toMutableList()
            changed[2] = changed[2].copy(label=invalid)
            assertTrue(IranianYolo.read(changed + plate).none { it.valid })
        }
        assertTrue(IranianYolo.read(glyphs + plate.copy(y=300f)).isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun refusesOtherModelShapes() { IranianYolo.decode(arrayOf(FloatArray(10))) }
}
