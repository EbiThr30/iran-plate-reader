package com.example.iranplatereader.app.media

import org.junit.Assert.*
import org.junit.Test

class ScaleRetryTest {
    private val plate = Hit(0, .95f, 160f, 100f, 240f, 60f)
    private val glyphs = listOf(2, 3, 12, 4, 5, 6, 7, 8).mapIndexed { i, label ->
        Hit(label, .91f, 70f + 25 * i, 100f, 18f, 28f)
    }

    private fun RetryView.project(hit: Hit) = hit.copy(
        x = 320f + (hit.x - cx) * scale, y = 320f + (hit.y - cy) * scale,
        w = hit.w * scale, h = hit.h * scale,
    )

    @Test fun closeupNeedsAnActualBoxContainingEveryGlyphFromTheSameFrame() {
        var calls = 0
        val result = IranianYolo.readWithRetry(glyphs, false) { view ->
            calls++
            assertTrue(view.scale < 1f)
            listOf(view.project(plate.copy(score = .71f)))
        }.single()
        assertEquals(1, calls)
        assertEquals("12ب34567", result.text)
        assertTrue(result.valid)
        assertEquals(.71f, result.confidence, 0f)
        assertEquals(plate.x, result.box.x, .001f)
        assertEquals(plate.w, result.box.w, .001f)
        for (second in listOf(emptyList(), listOf(plate.copy(y = 300f)), listOf(plate, plate.copy(x = 500f)))) {
            assertTrue(IranianYolo.readWithRetry(glyphs, true) { view -> second.map { view.project(it) } }.isEmpty())
        }
    }

    @Test fun smallPlateUsesOneCompleteSecondReadingOrPreservesOriginalEvidence() {
        val small = plate.copy(w = 120f, h = 30f)
        val row = glyphs.map { it.copy(x = 160f + (it.x - 160f) / 2, w = 9f, h = 14f) }
        val first = row.take(2) + small
        var calls = 0
        val fixed = IranianYolo.readWithRetry(first, true) { view ->
            calls++
            assertTrue(view.scale > 1f)
            row.map { view.project(it) }
        }.single()
        assertEquals(1, calls)
        assertEquals("12ب34567", fixed.text)
        assertEquals(small, fixed.box)
        assertTrue(fixed.valid)
        val incomplete = IranianYolo.readWithRetry(first, true) { view -> row.drop(2).map { view.project(it) } }.single()
        assertEquals("12", incomplete.text)
        assertFalse(incomplete.valid)
        assertEquals("", IranianYolo.readWithRetry(listOf(small), true) { emptyList() }.single().text)
    }

    @Test fun noRetryOnBlankValidAmbiguousOrUnsupportedInput() {
        for (first in listOf(
            emptyList(), glyphs + plate, glyphs.dropLast(1),
            glyphs.dropLast(1) + glyphs.last().copy(y = 190f),
            listOf(plate, glyphs.first().copy(label = 35)),
        )) {
            IranianYolo.readWithRetry(first, true) { error("unexpected second pass") }
        }
    }

    @Test fun retryMapsOffCenterPortraitAndLandscapeCoordinatesBackToOriginal() {
        for (lb in listOf(letterboxFor(480, 640), letterboxFor(1280, 720))) {
            for (zoom in listOf(.3f, 3.4f)) {
                val view = RetryView(183f, 269f, zoom)
                val source = modelToImage(177f, 265f, lb)
                val framed = view.fromOriginal(lb)
                val box = view.toFirst(plate.copy(
                    x = source.first * framed.scale + framed.dx,
                    y = source.second * framed.scale + framed.dy,
                ))
                assertEquals(177f, box.x, .001f)
                assertEquals(265f, box.y, .001f)
            }
        }
    }

    @Test fun validNeighborDoesNotSuppressRetryAndSpecialGlyphIsLocal() {
        val other = plate.copy(x = 440f)
        val invalid = plate.copy(y = 310f)
        val first = listOf(plate, other, invalid) + glyphs +
            glyphs.first().copy(x = 360f) + glyphs.first().copy(y = 310f, label = 40)
        val calls = mutableListOf<Hit?>()
        val result = IranianYolo.readWithRetry(first, true) { view ->
            calls += view.target
            glyphs.map { view.project(it.copy(x = it.x + 280f)) }
        }
        assertEquals(listOf(other), calls)
        assertEquals(listOf(plate, other, invalid), result.map { it.box })
        assertEquals(listOf(true, true, false), result.map { it.valid })
        assertEquals("[protocol]", result.last().text)
    }

    @Test fun independentEmptyRegionsKeepOnlySuccessfulRetryWhenReviewDisabled() {
        val other = plate.copy(x = 490f)
        var calls = 0
        val result = IranianYolo.readWithRetry(listOf(plate, other), false) { view ->
            calls++
            if (view.target == plate) emptyList()
            else glyphs.map { view.project(it.copy(x = it.x + 330f)) }
        }
        assertEquals(2, calls)
        assertEquals(other, result.single().box)
        assertTrue(result.single().valid)
    }

    @Test fun overlappingNeighborCannotSupplyMissingDigitEvenIfOverlappingOnlyGlyphEdge() {
        val other = plate.copy(x = 370f) // starts at 250, last glyph center 245 and right edge 254
        val result = IranianYolo.readWithRetry(listOf(plate, other) + glyphs.dropLast(1), true) { view ->
            if (view.target == plate) {
                assertEquals(listOf(other), view.exclusions)
                glyphs.map { view.project(it) }
            } else emptyList()
        }
        assertEquals(2, result.size)
        assertTrue(result.none { it.valid })
        assertEquals("12ب3456", result.first().text)
        assertTrue(IranianYolo.read(listOf(plate, other) + glyphs, true).none { it.valid })
    }

    @Test fun excessiveCandidatesBoundZoomCostWithoutDroppingReviewEvidence() {
        val boxes = List(48) { i ->
            plate.copy(x = 40f + (i % 8) * 80f, y = 40f + (i / 8) * 80f, w = 64f, h = 16f)
        }
        var calls = 0
        val review = IranianYolo.readWithRetry(boxes, true) { calls++; emptyList() }
        assertEquals(8, calls)
        assertEquals(boxes, review.map { it.box })
        assertTrue(review.none { it.valid })
    }
}
