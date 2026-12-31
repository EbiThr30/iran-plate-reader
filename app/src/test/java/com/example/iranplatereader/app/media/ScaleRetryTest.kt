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
            emptyList(), glyphs + plate, listOf(plate, plate.copy(x = 490f)), glyphs.dropLast(1),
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
}
