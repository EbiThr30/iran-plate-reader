package com.example.iranplatereader.app.media

import org.junit.Assert.*
import org.junit.Test

class VideoProcessingOptionsTest {
    @Test fun optionsUseSupportedSamplingAndBoundedEvidence() {
        val defaults = VideoProcessingOptions()
        assertEquals(200_000L, defaults.sampling.intervalUs)
        assertEquals(1280, defaults.evidenceResolution.maxSide)
        assertEquals(listOf(100_000L, 200_000L, 500_000L), VideoSampling.entries.map { it.intervalUs })
        EvidenceResolution.entries.forEach { assertTrue(it.maxSide in 1..MAX_EVIDENCE_PREVIEW_SIDE) }
    }

    @Test fun samplingUsesPresentationTimeAndDoesNotTriggerEarly() {
        for (rate in VideoSampling.entries) {
            val t = rate.intervalUs
            assertTrue(videoSampleDue(null, 0, t))
            assertFalse(videoSampleDue(123L, 122L + t, t))
            assertTrue(videoSampleDue(123L, 123L + t, t))
            assertTrue(videoSampleDue(123L, 124L + t, t))
            assertFalse(videoSampleDue(123L, 122L, t))
        }
    }
}
