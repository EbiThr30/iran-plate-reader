package com.example.iranplatereader.app.media

import org.junit.Assert.assertEquals
import org.junit.Test

class CameraBitmapTest {
    @Test fun rotationFailureReleasesOriginal() {
        val original = Any()
        val released = mutableListOf<Any>()
        val failure = runCatching {
            withCameraBitmap(original, { error("rotate") }, { released.add(it) }) { error("unexpected") }
        }
        assertEquals("rotate", failure.exceptionOrNull()?.message)
        assertEquals(listOf(original), released)
    }

    @Test fun unchangedBitmapReleasedOnce() {
        val original = Any()
        val released = mutableListOf<Any>()
        withCameraBitmap(original, { it }, { released.add(it) }) { assertEquals(original, it) }
        assertEquals(listOf(original), released)
    }

    @Test fun processingFailureReleasesBoth() {
        val original = Any()
        val rotated = Any()
        val released = mutableListOf<Any>()
        val failure = runCatching {
            withCameraBitmap(original, { rotated }, { released.add(it) }) { error("process") }
        }
        assertEquals("process", failure.exceptionOrNull()?.message)
        assertEquals(listOf(rotated, original), released)
    }

    @Test fun resultIsReturnedOnlyAfterBothBitmapOwnersAreReleased() {
        val original = Any()
        val rotated = Any()
        val released = mutableListOf<Any>()
        val count = withCameraBitmap(original, { rotated }, { released.add(it) }) { 17 }
        assertEquals(17, count)
        assertEquals(listOf(rotated, original), released)
    }

}
