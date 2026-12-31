package com.example.iranplatereader.app.media

/** Saved decoder checkpoints contain no recognition session or model/options provenance. */
internal enum class VideoStartPolicy { FRESH, RESUME_DECODE_ONLY, RESUME_IN_PROCESS_MODEL, RESELECT_REQUIRED }

internal fun videoStartPolicy(
    paused: Boolean,
    checkpoint: DecodeCheckpoint?,
    inProcessMode: VideoRecognitionMode,
    hasInProcessSession: Boolean,
    sameOptions: Boolean,
): VideoStartPolicy {
    if (!paused) return VideoStartPolicy.FRESH
    return when (inProcessMode) {
        VideoRecognitionMode.DECODE_ONLY -> VideoStartPolicy.RESUME_DECODE_ONLY
        VideoRecognitionMode.LOCAL_MODEL -> if (hasInProcessSession && sameOptions)
            VideoStartPolicy.RESUME_IN_PROCESS_MODEL else VideoStartPolicy.RESELECT_REQUIRED
        VideoRecognitionMode.NOT_STARTED -> if (checkpoint == null)
            VideoStartPolicy.FRESH else VideoStartPolicy.RESUME_DECODE_ONLY
    }
}

/** Candidate presence is not model validation; LocalModel.open retains its existing digest/gate. */
internal fun shouldOpenVideoModel(policy: VideoStartPolicy, modelCandidatePresent: Boolean): Boolean =
    when (policy) {
        VideoStartPolicy.FRESH -> modelCandidatePresent
        VideoStartPolicy.RESUME_DECODE_ONLY -> false
        VideoStartPolicy.RESUME_IN_PROCESS_MODEL -> {
            check(modelCandidatePresent) { "Previously used model unavailable; reselect the video" }
            true
        }
        VideoStartPolicy.RESELECT_REQUIRED -> error("Video must be reselected")
    }
