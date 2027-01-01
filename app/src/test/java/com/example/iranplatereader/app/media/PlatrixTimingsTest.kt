package com.example.iranplatereader.app.media

import org.junit.Assert.*
import org.junit.Test

class PlatrixTimingsTest {
    @Test fun boundedNearestRankAndMissingReader() {
        val window = TimingWindow(20)
        assertNull(window.summary())
        window.add(999_000_000)
        for (i in 20 downTo 1) window.add(i * 1_000_000L)
        assertEquals(TimingWindow.Summary(20, 10.0, 19.0), window.summary())
        val timings = PlatrixTimings()
        assertEquals(7, timings.measure(timings.detector) { 7 })
        assertSame(timings, PlatrixTimings.latest)
        assertNull(timings.reader.summary())
        assertThrows(IllegalStateException::class.java) {
            timings.measure(timings.reader) { error("failed") }
        }
        assertNull(timings.reader.summary())
    }
}
