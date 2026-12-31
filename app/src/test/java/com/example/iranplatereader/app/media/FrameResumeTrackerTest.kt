package com.example.iranplatereader.app.media

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class FrameResumeTrackerTest {
    @Test
    fun resumesByFrameIndexEvenWhenTimestampsAreEqual() {
        val tracker = FrameResumeTracker(DecodeCheckpoint(1, 200))
        assertNull(tracker.next(100))
        assertNull(tracker.next(200))
        assertEquals(DecodeCheckpoint(2, 200), tracker.next(200))
        assertEquals(DecodeCheckpoint(3, 500), tracker.next(500))
        tracker.finish()
    }

    @Test
    fun detectsCheckpointMismatchAndTruncation() {
        val mismatch = FrameResumeTracker(DecodeCheckpoint(0, 100))
        assertThrows(IOException::class.java) { mismatch.next(101) }
        val truncated = FrameResumeTracker(DecodeCheckpoint(2, 300))
        truncated.next(100)
        assertThrows(IOException::class.java) { truncated.finish() }
    }

    @Test
    fun rejectsOutOfOrderFramesEvenDuringReplay() {
        val tracker = FrameResumeTracker(DecodeCheckpoint(2, 200))
        tracker.next(100)
        assertThrows(IOException::class.java) { tracker.next(99) }
    }
}
