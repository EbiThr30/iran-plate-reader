package com.example.iranplatereader.app.media

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class VideoMotionAidTest {
    private val a = Hit(0, .9f, 200f, 205f, 28f, 10f)
    private val b = a.copy(x = 320f)
    private fun shift(box: Hit, dx: Float, dy: Float = 0f) = box.copy(x = box.x + dx, y = box.y + dy)
    // Synthetic textures, not plate images or a recognition fixture. Stable seed and
    // offsets model local appearance translated with an object across sampled frames.
    private fun image(vararg patches: Pair<Hit, Int>): MotionFrame {
        val pixels = IntArray(320 * 180) { 40 }
        for ((box, seed) in patches) {
            val cx = (box.x / 2).toInt(); val cy = (box.y / 2).toInt() - 10
            val rng = Random(seed)
            for (dy in -28..28) for (dx in -30..30) {
                val value = rng.nextInt(32, 224)
                if (cx + dx in 0..319 && cy + dy in 0..179)
                    pixels[(cy + dy) * 320 + cx + dx] = value
            }
        }
        return MotionFrame(320, 180, 640, 360, pixels)
    }

    private fun start(aid: VideoMotionAid, frame: MotionFrame, boxes: Map<String, Hit> = mapOf("a" to a)) {
        assertTrue(aid.advance(frame, 0, emptySet()).isEmpty())
        aid.observed(frame, 0, boxes.keys, boxes)
    }

    @Test fun continuousTexturedMotionCrossesMissingDetectionWithoutInventingAReading() {
        val aid = VideoMotionAid()
        start(aid, image(a to 1))
        val middle = image(shift(a, 20f, 2f) to 1)
        assertTrue(aid.advance(middle, 200_000, setOf("a")).getValue("a").overlaps(shift(a, 20f, 2f)))
        aid.observed(middle, 200_000, setOf("a"), emptyMap())
        val end = shift(a, 40f, 4f)
        assertFalse(a.overlaps(end))
        val prediction = aid.advance(image(end to 1), 400_000, setOf("a")).getValue("a")
        assertTrue(prediction.overlaps(end))
        assertEquals(a.w, prediction.w, .001f)
        assertEquals(a.h, prediction.h, .001f)
    }

    @Test fun repeatedTextureAndUnrelatedPhysicalAppearanceAreNotIdentity() {
        val aid = VideoMotionAid()
        val pixels = IntArray(320 * 180) { i ->
            // Exact repeated high-contrast checker: many equally plausible offsets.
            if ((i % 320 / 3 + i / 320 / 3) % 2 == 0) 220 else 40
        }
        val repeated = MotionFrame(320, 180, 640, 360, pixels)
        start(aid, repeated)
        assertTrue(aid.advance(repeated, 200_000, setOf("a")).isEmpty())
        val other = VideoMotionAid()
        start(other, image(a to 1))
        assertTrue(other.advance(image(shift(a, 20f) to 2), 200_000, setOf("a")).isEmpty())
    }

    @Test fun blankAndReversedOrLongGapCannotCarryMotionAcrossSamples() {
        val aid = VideoMotionAid()
        start(aid, image(a to 1))
        assertTrue(aid.advance(image(), 200_000, setOf("a")).isEmpty())
        assertTrue(aid.advance(image(shift(a, 20f) to 1), 400_000, setOf("a")).isEmpty())
        val reversed = VideoMotionAid()
        start(reversed, image(a to 1))
        assertTrue(reversed.advance(image(shift(a, 20f) to 1), -1, setOf("a")).isEmpty())
        val gap = VideoMotionAid()
        start(gap, image(a to 1))
        assertTrue(gap.advance(image(shift(a, 20f) to 1), 500_001, setOf("a")).isEmpty())
        val resumed = VideoMotionAid() // no ephemeral prior frame after process restoration
        assertTrue(resumed.advance(image(shift(a, 20f) to 1), 200_000, setOf("a")).isEmpty())
    }

    @Test fun twoIndependentObjectsTrackButLossOrCrossingSuppressesUncertainMotion() {
        val aid = VideoMotionAid()
        start(aid, image(a to 1, b to 2), mapOf("a" to a, "b" to b))
        val movedA = shift(a, -20f)
        val movedB = shift(b, 20f)
        val frame = image(movedA to 1, movedB to 2)
        val predicted = aid.advance(frame, 200_000, setOf("a", "b"))
        assertTrue(predicted.getValue("a").overlaps(movedA))
        assertTrue(predicted.getValue("b").overlaps(movedB))
        aid.observed(frame, 200_000, setOf("a", "b"), mapOf("a" to movedA, "b" to movedB))
        assertTrue(aid.advance(image(shift(movedA, -20f) to 1), 400_000, setOf("a", "b")).isEmpty())
        val crossing = VideoMotionAid()
        val nearB = b.copy(x = 260f)
        start(crossing, image(a to 1, nearB to 2), mapOf("a" to a, "b" to nearB))
        // Both move to the same region; one context obscures the other.
        val overlap = image(shift(a, 30f) to 1, shift(nearB, -30f) to 2)
        assertTrue(crossing.advance(overlap, 200_000, setOf("a", "b")).isEmpty())
    }
}
