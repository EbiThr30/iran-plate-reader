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
        assertThrows(IllegalStateException::class.java) { IranianYolo.decode(tensor) }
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

    @Test(expected = IllegalStateException::class)
    fun refusesOtherModelShapes() { IranianYolo.decode(arrayOf(FloatArray(10))) }

    @Test fun letterboxRoundTripStaysWithinOnePixel() {
        for (d in listOf(
            listOf(480f, 640f, 240f, 320f, 120f, 50f),    // portrait
            listOf(640f, 480f, 320f, 240f, 120f, 50f),    // landscape
            listOf(1000f, 500f, 500f, 250f, 100f, 40f)    // wide landscape
        )) {
            val lb = letterboxFor(d[0].toInt(), d[1].toInt())
            val (mx, my) = modelToImage(d[2] * lb.scale + lb.dx, d[3] * lb.scale + lb.dy, lb)
            assertEquals(d[2], mx, 1f)
            assertEquals(d[3], my, 1f)
        }
    }

    @Test fun mappedBoxYieldsPositiveInBoundsCrop() {
        val lb = letterboxFor(480, 640)
        val (cx, cy) = modelToImage(320f, 320f, lb)
        val cw = 120f / lb.scale
        val ch = 50f / lb.scale
        val left = cx - cw / 2
        val right = cx + cw / 2
        val top = cy - ch / 2
        val bottom = cy + ch / 2
        assertTrue(left < right && top < bottom)
        assertTrue(left in 0f..480f && right in 0f..480f && top in 0f..640f && bottom in 0f..640f)
    }

    @Test fun paddingOnlyBoxMapsOutsideImageBounds() {
        val lb = letterboxFor(480, 640)   // dx = 80: left 80 px are padding
        val (x, y) = modelToImage(10f, 320f, lb)
        assertTrue(x < 0f || x > 480f || y < 0f || y > 640f)
    }

    private fun tensorOf(vararg hits: Hit): Array<FloatArray> {
        val tensor = Array(45) { FloatArray(8400) }
        hits.forEachIndexed { i, b ->
            tensor[0][i] = b.x
            tensor[1][i] = b.y
            tensor[2][i] = b.w
            tensor[3][i] = b.h
            tensor[4 + b.label][i] = b.score
        }
        return tensor
    }

    @Test fun twoAdjacentPlatesAreKeptIndependently() {
        val plate1 = Hit(0, .95f, 100f, 200f, 120f, 60f)   // covers x 40..160
        val plate2 = Hit(0, .90f, 300f, 200f, 120f, 60f)   // covers x 240..360, no overlap with plate1
        val g1 = listOf(2, 3, 12, 4, 5, 6, 7, 8).mapIndexed { i, l -> Hit(l, .91f, 50f + 15f * i, 200f, 18f, 28f) }
        val g2 = listOf(9, 10, 33, 2, 3, 4, 5, 6).mapIndexed { i, l -> Hit(l, .91f, 250f + 15f * i, 200f, 18f, 28f) }
        val result = IranianYolo.decode(tensorOf(plate1, plate2, *g1.toTypedArray(), *g2.toTypedArray()))
        assertEquals(2, result.size)
        assertTrue(result.any { it.text == "12ب34567" && it.valid })
        assertTrue(result.any { it.text == "89ی12345" && it.valid })
    }

    @Test fun overlappingDuplicatePlateIsSuppressed() {
        val plate = Hit(0, .95f, 160f, 200f, 240f, 60f)   // covers x 40..280
        val dup = plate.copy(score = .88f)                 // same box, lower score
        val glyphs = listOf(2, 3, 12, 4, 5, 6, 7, 8).mapIndexed { i, l -> Hit(l, .91f, 60f + 15f * i, 200f, 18f, 28f) }
        val result = IranianYolo.decode(tensorOf(plate, dup, *glyphs.toTypedArray()))
        assertEquals(1, result.size)
        assertEquals("12ب34567", result.single().text)
    }

    @Test fun videoRetainsUnreadableBoxesForManualReview() {
        val missing = IranianYolo.decode(tensorOf(plate), keepUnreadable = true).single()
        assertEquals(plate, missing.box)
        assertEquals("", missing.text)
        assertFalse(missing.valid)
        val unsupported = glyphs[2].copy(label = 41)
        val ambiguous = IranianYolo.read(glyphs.filterIndexed { index, _ -> index != 2 } +
            listOf(plate, unsupported), keepUnreadable = true).single()
        assertEquals("", ambiguous.text)
        assertFalse(ambiguous.valid)
        assertTrue(IranianYolo.read(glyphs, keepUnreadable = true).isEmpty())
    }

    @Test fun competingGlyphBoxesCannotAppearAsValidText() {
        // Same-class duplicates remain suppressible; a different digit over the
        // same slot is unresolved, even if its detector score is lower.
        val competing = glyphs.first().copy(label = 10, score = .80f)
        val tensor = tensorOf(plate, *glyphs.toTypedArray(), competing)
        assertTrue(IranianYolo.decode(tensor).none { it.valid })
        val review = IranianYolo.decode(tensor, keepUnreadable = true).single()
        assertEquals("", review.text)
        assertFalse(review.valid)
        assertEquals(plate, review.box)
    }

    @Test fun nestedCompetingGlyphsCannotFillASeparateMissingSlot() {
        val incomplete = glyphs.dropLast(1)
        // Small rival lies wholly within the penultimate slot: low IoU, same
        // visual position. Before this guard it supplied a fake eighth glyph.
        val rival = incomplete.last().copy(label = 10, score = .82f, w = 5f, h = 8f)
        assertFalse(incomplete.last().overlaps(rival))
        val reading = IranianYolo.decode(tensorOf(plate, *incomplete.toTypedArray(), rival),
            keepUnreadable = true).single()
        assertEquals("", reading.text)
        assertFalse(reading.valid)
    }

    @Test fun nestedSameClassCandidateDoesNotProduceASecondDigit() {
        val duplicate = glyphs.last().copy(score = .80f, w = 5f, h = 8f)
        assertFalse(glyphs.last().overlaps(duplicate))
        val reading = IranianYolo.decode(tensorOf(plate, *glyphs.toTypedArray(), duplicate)).single()
        assertEquals("12ب34567", reading.text)
        assertTrue(reading.valid)
    }

    @Test fun everyMetadataClassIsMappedWithoutInventingSpecialGlyphs() {
        val expected = listOf(
            "plate", "0", "1", "2", "3", "4", "5", "6", "7", "8", "9",
            "alef", "be", "pe", "te", "se", "jim", "dal", "sin", "shin", "sad",
            "ta", "za", "ein", "fe", "ghaf", "kaf", "gaf", "lam", "mim", "noon",
            "vav", "he", "ye", "ze", "taxi", "disabled", "police", "D", "S", "protocol",
        )
        assertEquals(expected, (0..40).map(IranianYolo::className))
        assertNull(IranianYolo.className(-1))
        assertNull(IranianYolo.className(41))
        assertNull(IranianYolo.rawTokenForClass(0))
        assertNull(IranianYolo.rawTokenForClass(41))
        assertEquals("0123456789ابپتثجدسشصطظعفقکگلمنوهیز", (1..34).joinToString("") {
            checkNotNull(IranianYolo.rawTokenForClass(it))
        })
        for (special in 35..40) {
            assertNull(IranianYolo.glyphForClass(special))
            val row = glyphs.toMutableList().also { it[2] = it[2].copy(label = special) }
            val reading = IranianYolo.decode(tensorOf(plate, *row.toTypedArray()), keepUnreadable = true).single()
            assertEquals("12[${expected[special]}]34567", reading.text)
            assertFalse(reading.valid)
            // A special class must not be reinterpreted as a passenger glyph on retry.
            assertEquals(reading.text, IranianYolo.readWithRetry(row + plate, true) {
                error("unexpected passenger retry")
            }.single().text)
        }
    }

    @Test fun competingClassesOnOneAnchorAreNotSilentlyResolvedByArgmax() {
        for (rival in listOf(10, 40)) { // supported digit and special class
            val tensor = tensorOf(plate, *glyphs.toTypedArray())
            tensor[4 + rival][1] = .45f // same anchor as the first digit
            val review = IranianYolo.decode(tensor, keepUnreadable = true).single()
            assertFalse(review.valid)
            assertEquals("", review.text)
            assertEquals(plate, review.box)
            assertTrue(IranianYolo.decode(tensor).isEmpty())
            // Scores below the existing detection threshold do not block a read.
            tensor[4 + rival][1] = .449f
            assertEquals("12ب34567", IranianYolo.decode(tensor).single().text)
        }
    }

    @Test fun aRivalPlateScoreOnAGlyphAnchorDoesNotInventASecondPlate() {
        val tensor = tensorOf(plate, *glyphs.toTypedArray())
        tensor[4][1] = .80f
        val reading = IranianYolo.decode(tensor, keepUnreadable = true).single()
        assertTrue(reading.valid)
        assertEquals(plate, reading.box)
        assertEquals("12ب34567", reading.text)
    }

    @Test fun supportedPersianCodepointsStayInVisualSlotOrder() {
        // Synthetic detector output: هیچ تصویر واقعی یا وزن مدل لازم نیست.
        for ((label, expected) in listOf(12 to 'ب', 13 to 'پ', 23 to 'ع',
            25 to 'ق', 26 to 'ک', 28 to 'ل', 33 to 'ی')) {
            val row = glyphs.toMutableList().also { it[2] = it[2].copy(label = label) }
            val reading = IranianYolo.decode(tensorOf(plate, *row.reversed().toTypedArray())).single()
            assertEquals("12${expected}34567", reading.text)
            assertTrue(reading.valid)
        }
    }

    @Test fun plateWithNoGlyphsProducesNoInventedText() {
        val plate = Hit(0, .95f, 160f, 200f, 240f, 60f)
        assertTrue(IranianYolo.decode(tensorOf(plate)).isEmpty())
    }
}
