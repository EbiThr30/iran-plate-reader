package com.example.iranplatereader.app.media

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer

class FrameDetailTest {
    private val plate = Hit(0, .95f, 160f, 100f, 240f, 60f)
    private val row = listOf(2, 3, 12, 4, 5, 6, 7, 8).mapIndexed { i, label ->
        Hit(label, .91f, 70f + 25 * i, 100f, 18f, 28f)
    }

    @Test fun validOrEmptyFirstPassDoesNotRenderDetailAndCloseUpUsesFirstRaster() {
        val first = Any()
        FrameDetail(first, 2f, { error("No eligible zoom") }) { error("Nothing owned") }.use { detail ->
            for (hits in listOf(emptyList(), row + plate)) {
                IranianYolo.readWithRetry(hits, true, detail.scale) { view ->
                    detail.forRetry(view)
                    error("No retry needed")
                }
            }
            IranianYolo.readWithRetry(row, true, detail.scale) { view ->
                assertNull(view.target)
                assertSame(first, detail.forRetry(view))
                emptyList()
            }
            assertSame(first, detail.forEvidence(false))
        }
    }

    @Test fun multipleRetriesAndSelectedDetailEvidenceShareOneRenderAndReleaseOnce() {
        val first = Any()
        val high = Any()
        var renders = 0
        val released = mutableListOf<Any>()
        val source = FrameDetail(first, 2f, { renders++; high }, released::add)
        source.use { detail ->
            assertEquals(0, renders)
            assertSame(first, detail.forEvidence(false))
            val tiny = plate.copy(w = 24f, h = 6f)
            val boxes = listOf(tiny, tiny.copy(x = 400f))
            var retries = 0
            IranianYolo.readWithRetry(boxes, true, detail.scale) { view ->
                retries++
                assertSame(high, detail.forRetry(view))
                emptyList()
            }
            assertEquals(2, retries)
            assertSame(first, detail.forEvidence(false)) // STANDARD evidence stays standard after OCR.
            assertSame(high, detail.forEvidence(true))
            assertEquals(1, renders)
            assertTrue(released.isEmpty())
        }
        source.close()
        assertEquals(listOf(high), released)
    }

    @Test fun detailEvidenceWithoutRetryStillRendersOnceAndNeverReleasesFirstRaster() {
        val first = Any()
        var calls = 0
        FrameDetail(first, 2f, { calls++; first }) { error("First is borrowed") }.use { detail ->
            assertSame(first, detail.forEvidence(true))
            assertSame(first, detail.forEvidence(true))
        }
        assertEquals(1, calls)
    }

    @Test fun legacyRetryKeepsOriginalRasterEvenWhenDetailEvidenceIsAvailable() {
        val first = Any()
        val high = Any()
        var renders = 0
        val released = mutableListOf<Any>()
        FrameDetail(first, 1f, { renders++; high }, released::add).use { detail ->
            val view = RetryView(plate.x, plate.y, 2f, plate)
            assertSame(first, detail.forRetry(view))
            assertEquals(0, renders)
            assertSame(high, detail.forEvidence(true))
            assertSame(first, detail.forRetry(view))
        }
        assertEquals(1, renders)
        assertEquals(listOf(high), released)
    }

    @Test fun realYuvDetailRetainsPixelsMissingFromTheFirstPass() {
        // Every odd original column has a bright stripe. At 640 pixels the renderer samples
        // only even columns; a retry of that bitmap cannot recover the missing stripes.
        val width = 1280
        val height = 16
        val y = ByteArray(width * height) { if (it % 2 == 0) 16 else 235.toByte() }
        val uv = ByteArray(width * height / 4) { 128.toByte() }
        fun render(maxSide: Int): PreviewPixels = previewPixels(0, 0, width, height,
            PreviewPlane(ByteBuffer.wrap(y), width, 1),
            PreviewPlane(ByteBuffer.wrap(uv), width / 2, 1),
            PreviewPlane(ByteBuffer.wrap(uv), width / 2, 1), maxSide)
        val first = render(MODEL_PREVIEW_SIDE)
        assertEquals(640, first.width)
        assertTrue(first.argb.all { it == 0xff000000.toInt() })
        val detail = render(MAX_EVIDENCE_PREVIEW_SIDE)
        assertEquals(1280, detail.width)
        assertEquals(0xff000000.toInt(), detail.argb[0])
        assertEquals(0xffffffff.toInt(), detail.argb[1])
        assertEquals(2f, videoRetryDetailScale(width, height), .001f)
        assertEquals(1f, videoRetryDetailScale(640, 360), .001f)
        val odd = videoRetryDetailScale(1001, 557)
        assertTrue(odd in 1.5f..1.6f)
        assertEquals(odd, videoRetryDetailScale(557, 1001), .001f)
        assertEquals(2f, videoRetryDetailScale(3840, 2160), .001f) // Still bounded to 1280.
    }
}
