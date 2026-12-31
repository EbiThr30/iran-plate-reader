package com.example.iranplatereader.app.media

/** UI state only. It never grants recognition eligibility or touches frames. */
internal enum class CameraRecognitionStatus { IDLE, PREVIEW_ONLY, CHECKING_MODEL, PROCESSING, FAILED }

internal data class CameraPreviewStatus(
    val generation: Long = 0,
    val active: Boolean = false,
    val recognition: CameraRecognitionStatus = CameraRecognitionStatus.IDLE,
    val records: Int? = null,
    val timestampNs: Long? = null,
    val processingMetrics: CameraProcessingMetrics? = null,
    val cameraError: String? = null,
    val recognitionError: String? = null,
) {
    fun start(modelCandidatePresent: Boolean): CameraPreviewStatus = CameraPreviewStatus(
        generation = generation + 1,
        active = true,
        recognition = if (modelCandidatePresent) CameraRecognitionStatus.CHECKING_MODEL
        else CameraRecognitionStatus.PREVIEW_ONLY,
    )

    fun stop(): CameraPreviewStatus = CameraPreviewStatus(generation = generation + 1)

    fun accepts(callbackGeneration: Long): Boolean = active && generation == callbackGeneration

    fun frame(callbackGeneration: Long, timestamp: Long): CameraPreviewStatus =
        if (accepts(callbackGeneration)) copy(timestampNs = timestamp) else this

    fun camera(callbackGeneration: Long, error: String?): CameraPreviewStatus =
        if (accepts(callbackGeneration)) copy(cameraError = error) else this

    private fun canProcess(callbackGeneration: Long): Boolean =
        accepts(callbackGeneration) && (recognition == CameraRecognitionStatus.CHECKING_MODEL ||
            recognition == CameraRecognitionStatus.PROCESSING)

    /** A zero count is meaningful only after an actual processor result. */
    fun processed(callbackGeneration: Long, count: Int, metrics: CameraProcessingMetrics? = null): CameraPreviewStatus =
        if (canProcess(callbackGeneration)) copy(recognition = CameraRecognitionStatus.PROCESSING,
            records = count, processingMetrics = metrics) else this

    /** Camera OPEN cannot clear this failure. Start a fresh session to retry. */
    fun recognitionFailed(callbackGeneration: Long, error: String): CameraPreviewStatus =
        if (canProcess(callbackGeneration)) copy(recognition = CameraRecognitionStatus.FAILED,
            recognitionError = error, processingMetrics = null) else this
}
