package com.example.iranplatereader.app.media

import org.junit.Assert.*
import org.junit.Test

class CameraPreviewStatusTest {
    @Test fun noModelIsPreviewOnlyAndNeverClaimsZeroRecognitions() {
        val preview = CameraPreviewStatus().start(modelCandidatePresent = false)
        val generation = preview.generation
        val opened = preview.camera(generation, null).frame(generation, 123L)
        assertTrue(opened.active)
        assertEquals(CameraRecognitionStatus.PREVIEW_ONLY, opened.recognition)
        assertEquals(123L, opened.timestampNs)
        assertNull(opened.records)
        // Even a stray processing callback cannot fabricate a count in preview-only.
        assertEquals(opened, opened.processed(generation, 0))
    }

    @Test fun cameraOpenDoesNotClearRecognitionFailureOrPermitFurtherCounts() {
        val start = CameraPreviewStatus().start(modelCandidatePresent = true)
        val generation = start.generation
        assertEquals(CameraRecognitionStatus.CHECKING_MODEL, start.recognition)
        assertNull(start.records)
        val processed = start.processed(generation, 2)
        assertEquals(CameraRecognitionStatus.PROCESSING, processed.recognition)
        val failed = processed.recognitionFailed(generation, "synthetic recognition error")
            .camera(generation, "synthetic camera error")
        val reopened = failed.camera(generation, null)
        assertNull(reopened.cameraError)
        assertEquals("synthetic recognition error", reopened.recognitionError)
        assertEquals(CameraRecognitionStatus.FAILED, reopened.recognition)
        assertEquals(2, reopened.records)
        assertEquals(reopened, reopened.processed(generation, 3))
    }

    @Test fun stopAndRestartClearCountErrorsTimestampAndIgnoreOldCallbacks() {
        val started = CameraPreviewStatus().start(modelCandidatePresent = true)
        val generation = started.generation
        val previous = started.processed(generation, 4)
            .frame(generation, 777L)
            .camera(generation, "synthetic camera error")
            .recognitionFailed(generation, "synthetic recognition error")
        val stopped = previous.stop()
        assertFalse(stopped.active)
        assertEquals(CameraRecognitionStatus.IDLE, stopped.recognition)
        assertNull(stopped.records)
        assertNull(stopped.timestampNs)
        assertNull(stopped.cameraError)
        assertNull(stopped.recognitionError)
        assertEquals(stopped, stopped.processed(generation, 9))
        val next = stopped.start(modelCandidatePresent = true)
        assertNull(next.records)
        assertEquals(next, next.processed(generation, 9).frame(generation, 88L)
            .camera(generation, "old error").recognitionFailed(generation, "old error"))
        assertEquals(0, next.processed(next.generation, 0).records)
    }

    @Test fun failedFirstProcessingHasNoCountAndExplicitRetryRechecksCandidate() {
        val started = CameraPreviewStatus().start(modelCandidatePresent = true)
        val failed = started.recognitionFailed(started.generation, "synthetic missing model")
        assertNull(failed.records)
        assertEquals(CameraRecognitionStatus.FAILED, failed.recognition)
        val retry = failed.stop().start(modelCandidatePresent = false)
        assertEquals(CameraRecognitionStatus.PREVIEW_ONLY, retry.recognition)
        assertNull(retry.recognitionError)
        assertNull(retry.records)
    }

    @Test fun previewFailureAndStaleGenerationCannotClaimMeasuredThroughput() {
        val metrics = CameraProcessingMetrics(50_000_000L, 5.0)
        val preview = CameraPreviewStatus().start(false)
        assertEquals(preview, preview.processed(preview.generation, 1, metrics))
        assertNull(preview.processingMetrics)
        val started = preview.stop().start(true)
        assertNull(started.processingMetrics)
        assertEquals(started, started.processed(preview.generation, 1, metrics))
        val processing = started.processed(started.generation, 0, metrics)
        assertEquals(metrics, processing.processingMetrics)
        val failed = processing.recognitionFailed(processing.generation, "synthetic failure")
        assertNull(failed.processingMetrics)
        assertEquals(failed, failed.processed(failed.generation, 2, metrics))
        assertNull(processing.stop().processingMetrics)
    }

}
