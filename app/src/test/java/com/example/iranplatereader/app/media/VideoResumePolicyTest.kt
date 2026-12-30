package com.example.iranplatereader.app.media

import org.junit.Assert.*
import org.junit.Test

class VideoResumePolicyTest {
    private val savedCheckpoint = DecodeCheckpoint(3, 300_000)

    @Test fun restoredPositionCannotEnableModelEvenIfCandidateHasAppeared() {
        val restored = videoStartPolicy(true, savedCheckpoint, VideoRecognitionMode.NOT_STARTED,
            hasInProcessSession = false, sameOptions = false)
        assertEquals(VideoStartPolicy.RESUME_DECODE_ONLY, restored)
        assertFalse(shouldOpenVideoModel(restored, modelCandidatePresent = true))
        assertFalse(shouldOpenVideoModel(restored, modelCandidatePresent = false))
    }

    @Test fun pausedDecodeOnlyCannotSwitchModeMidSourceIncludingBeforeFirstFrame() {
        for (checkpoint in listOf(null, savedCheckpoint)) {
            val plan = videoStartPolicy(true, checkpoint, VideoRecognitionMode.DECODE_ONLY,
                hasInProcessSession = true, sameOptions = true)
            assertEquals(VideoStartPolicy.RESUME_DECODE_ONLY, plan)
            assertFalse(shouldOpenVideoModel(plan, modelCandidatePresent = true))
        }
    }

    @Test fun modelContinuationRequiresSameInProcessSessionAndOptionsAndExistingGate() {
        val eligible = videoStartPolicy(true, savedCheckpoint, VideoRecognitionMode.LOCAL_MODEL,
            hasInProcessSession = true, sameOptions = true)
        assertEquals(VideoStartPolicy.RESUME_IN_PROCESS_MODEL, eligible)
        assertTrue(shouldOpenVideoModel(eligible, modelCandidatePresent = true))
        assertThrows(IllegalStateException::class.java) {
            shouldOpenVideoModel(eligible, modelCandidatePresent = false)
        }
        for ((session, options) in listOf(false to true, true to false, false to false)) {
            val blocked = videoStartPolicy(true, savedCheckpoint, VideoRecognitionMode.LOCAL_MODEL,
                hasInProcessSession = session, sameOptions = options)
            assertEquals(VideoStartPolicy.RESELECT_REQUIRED, blocked)
            assertThrows(IllegalStateException::class.java) {
                shouldOpenVideoModel(blocked, modelCandidatePresent = true)
            }
        }
    }

    @Test fun explicitNewSelectionOrPauseBeforeStartingCanBeginAtZero() {
        val fresh = videoStartPolicy(false, null, VideoRecognitionMode.NOT_STARTED,
            hasInProcessSession = false, sameOptions = false)
        val beforeFirstFrame = videoStartPolicy(true, null, VideoRecognitionMode.NOT_STARTED,
            hasInProcessSession = false, sameOptions = false)
        for (plan in listOf(fresh, beforeFirstFrame)) {
            assertEquals(VideoStartPolicy.FRESH, plan)
            assertTrue(shouldOpenVideoModel(plan, modelCandidatePresent = true))
            assertFalse(shouldOpenVideoModel(plan, modelCandidatePresent = false))
        }
    }
}
