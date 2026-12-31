package com.example.iranplatereader.app.media

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Geometry-only, silent test assets; validates Android media decoding, not plate recognition. */
@RunWith(AndroidJUnit4::class)
class AbstractVideoFixtureTest {
    @Test
    fun decodesAllAbstractFixturesWithoutInference() {
        val fixtures = mapOf(
            "moving-markers" to 80L,
            "dim-markers" to 80L,
            "occluded-markers" to 80L,
            "multiple-markers" to 80L,
            "negative-empty" to 80L,
            "long-markers" to 600L,
        )
        for ((name, count) in fixtures) {
            withSyntheticVideo("synthetic-abstract-$name.mp4") { context, uri ->
                var previous = Long.MIN_VALUE
                var observed = 0L
                val result = runBlocking {
                    VideoFrameDecoder(context).decode(uri) { image, checkpoint ->
                        assertEquals(320, image.width)
                        assertEquals(180, image.height)
                        assertTrue("$name nonmonotonic timestamps", checkpoint.presentationTimeUs > previous)
                        previous = checkpoint.presentationTimeUs
                        observed++
                    }
                }
                assertEquals("$name callback count", count, observed)
                assertEquals("$name decoded count", count, result.frameCount)
            }
        }
    }
}
