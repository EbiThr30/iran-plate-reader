package com.example.iranplatereader.app.media

import java.io.IOException

data class DecodeCheckpoint(val frameIndex: Long, val presentationTimeUs: Long) {
    init {
        require(frameIndex >= 0)
    }
}

internal class FrameResumeTracker(private val resumeAfter: DecodeCheckpoint?) {
    private var frameIndex = 0L
    private var checkpointVerified = resumeAfter == null
    private var previousTimeUs: Long? = null

    fun next(presentationTimeUs: Long): DecodeCheckpoint? {
        if (previousTimeUs?.let { presentationTimeUs < it } == true) {
            throw IOException("Video frames are not in presentation order")
        }
        previousTimeUs = presentationTimeUs
        val current = DecodeCheckpoint(frameIndex++, presentationTimeUs)
        if (resumeAfter != null && current.frameIndex == resumeAfter.frameIndex) {
            if (current.presentationTimeUs != resumeAfter.presentationTimeUs) {
                throw IOException("Checkpoint does not match the video")
            }
            checkpointVerified = true
        }
        return if (resumeAfter == null || current.frameIndex > resumeAfter.frameIndex) current else null
    }

    fun finish() {
        if (!checkpointVerified) throw IOException("Checkpoint is beyond the end of the video")
    }
}
